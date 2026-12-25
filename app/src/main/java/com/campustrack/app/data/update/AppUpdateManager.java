package com.campustrack.app.data.update;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;

import com.campustrack.app.data.preferences.UpdatePreferences;
import com.campustrack.app.domain.model.UpdateInfo;
import com.campustrack.app.domain.usecase.UpdateValidator;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Secure, optional in-app APK update checker, downloader, SHA-256 verifier,
 * and Android Package Installer launcher.
 *
 * <p>All network and file I/O runs strictly on a single background executor.
 * Uses only {@code cacheDir/updates} (no broad storage permissions), enforces
 * HTTPS-only connections and redirects, and refuses to install any APK whose
 * SHA-256 checksum fails verification.</p>
 */
public final class AppUpdateManager {

    private static final String TAG = "CampusTrackUpdate";
    public static final String VERSION_JSON_URL = "https://campustrack-new.vercel.app/version.json";

    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS = 15_000;
    private static final int MAX_REDIRECTS = 3;
    private static final int MAX_JSON_BYTES = 128 * 1024; // 128 KB safety cap
    private static final long MIN_FREE_SPACE_BUFFER_BYTES = 16L * 1024L * 1024L; // 16 MB
    private static final String UPDATES_SUBDIR = "updates";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    public interface UpdateCheckCallback {
        void onUpdateAvailable(@NonNull UpdateInfo info, long installedCode, @NonNull String installedName);
        void onUpToDate(long installedCode, @NonNull String installedName);
        void onError(@NonNull String message);
    }

    public interface DownloadCallback {
        void onProgress(int percent, long downloadedBytes, long totalBytes);
        void onSuccess(@NonNull File verifiedApkFile);
        void onError(@NonNull String message);
        void onCancelled();
    }

    public static final class DownloadHandle {
        private final AtomicBoolean cancelled = new AtomicBoolean(false);

        public void cancel() {
            cancelled.set(true);
        }

        public boolean isCancelled() {
            return cancelled.get();
        }
    }

    private AppUpdateManager() {
    }

    public static long getInstalledVersionCode(@NonNull Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? info.getLongVersionCode()
                    : info.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 1L;
        }
    }

    @NonNull
    public static String getInstalledVersionName(@NonNull Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.versionName != null ? info.versionName : "1.0";
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }

    /**
     * Checks {@link #VERSION_JSON_URL} on a background thread.
     * Automatic checks respect the 24-hour cooldown and dismissed version code.
     * Manual checks always run regardless of cooldown or previous dismissal.
     */
    public static void checkForUpdate(
            @NonNull Context context,
            boolean manual,
            @NonNull UpdateCheckCallback callback
    ) {
        final Context appContext = context.getApplicationContext();
        final long now = System.currentTimeMillis();

        if (!manual) {
            long lastCheck = UpdatePreferences.getLastCheckMillis(appContext);
            if (!UpdateValidator.isCooldownExpired(lastCheck, now)) {
                return;
            }
        }

        EXECUTOR.execute(() -> {
            long installedCode = getInstalledVersionCode(appContext);
            String installedName = getInstalledVersionName(appContext);
            HttpURLConnection conn = null;

            try {
                conn = openSafeHttpsConnection(VERSION_JSON_URL);
                int status = conn.getResponseCode();
                if (status != HttpURLConnection.HTTP_OK) {
                    Log.w(TAG, "Update check failed with HTTP " + status);
                    if (manual) {
                        post(() -> callback.onError("Could not reach update server (HTTP " + status + ")."));
                    }
                    return;
                }

                String rawJson = readLimitedUtf8(conn.getInputStream(), MAX_JSON_BYTES);
                UpdatePreferences.setLastCheckMillis(appContext, System.currentTimeMillis());

                UpdateInfo info = parseVersionJson(rawJson);
                if (info == null) {
                    Log.w(TAG, "Update metadata invalid or missing required fields/SHA-256");
                    if (manual) {
                        post(() -> callback.onError("Invalid update information received from server."));
                    }
                    return;
                }

                if (UpdateValidator.isUpdateAvailable(installedCode, info.versionCode)) {
                    long dismissed = UpdatePreferences.getDismissedVersionCode(appContext);
                    if (!manual && !UpdateValidator.shouldShowAutoPrompt(info, installedCode, dismissed)) {
                        return;
                    }
                    post(() -> callback.onUpdateAvailable(info, installedCode, installedName));
                } else {
                    post(() -> callback.onUpToDate(installedCode, installedName));
                }
            } catch (UnknownHostException e) {
                Log.w(TAG, "Update check skipped: no internet connection");
                if (manual) {
                    post(() -> callback.onError("No internet connection. Please try again later."));
                }
            } catch (SocketTimeoutException e) {
                Log.w(TAG, "Update check timed out");
                if (manual) {
                    post(() -> callback.onError("Update check timed out. Please try again."));
                }
            } catch (IOException | JSONException e) {
                Log.w(TAG, "Update check failed: " + e.getClass().getSimpleName());
                if (manual) {
                    post(() -> callback.onError("Could not check for updates. Please try again later."));
                }
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    /**
     * Downloads the APK to app-specific cache storage ({@code cacheDir/updates}),
     * streams SHA-256 verification during download, and deletes the file immediately
     * if verification fails, download errors occur, or the user cancels.
     */
    @NonNull
    public static DownloadHandle downloadApk(
            @NonNull Context context,
            @NonNull UpdateInfo info,
            @NonNull DownloadCallback callback
    ) {
        final Context appContext = context.getApplicationContext();
        final DownloadHandle handle = new DownloadHandle();

        if (!UpdateValidator.isSafeHttpsUrl(info.apkUrl) || !UpdateValidator.isValidSha256Hex(info.sha256)) {
            post(() -> callback.onError("Invalid or insecure update package details."));
            return handle;
        }

        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            File tmpFile = null;

            try {
                File updatesDir = new File(appContext.getCacheDir(), UPDATES_SUBDIR);
                if (!updatesDir.exists() && !updatesDir.mkdirs()) {
                    post(() -> callback.onError("Unable to prepare app storage for download."));
                    return;
                }
                cleanupOldFiles(updatesDir);

                conn = openSafeHttpsConnection(info.apkUrl);
                int status = conn.getResponseCode();
                if (status != HttpURLConnection.HTTP_OK) {
                    Log.w(TAG, "APK download failed with HTTP " + status);
                    post(() -> callback.onError("Download failed (HTTP " + status + ")."));
                    return;
                }

                long totalBytes = conn.getContentLengthLong();
                long requiredBytes = (totalBytes > 0 ? totalBytes : 0L) + MIN_FREE_SPACE_BUFFER_BYTES;
                if (!hasEnoughSpace(updatesDir, requiredBytes)) {
                    post(() -> callback.onError("Not enough free storage space to download this update."));
                    return;
                }

                tmpFile = new File(updatesDir, "campustrack-update-" + info.versionCode + ".tmp");
                File finalFile = new File(updatesDir, "campustrack-update-" + info.versionCode + ".apk");

                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                long downloaded = 0L;
                int lastReportedPercent = -1;

                try (InputStream in = new BufferedInputStream(conn.getInputStream());
                     BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(tmpFile))) {

                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        if (handle.isCancelled()) {
                            safeDelete(tmpFile);
                            post(callback::onCancelled);
                            return;
                        }
                        digest.update(buffer, 0, read);
                        out.write(buffer, 0, read);
                        downloaded += read;

                        if (totalBytes > 0L) {
                            int percent = (int) Math.min(100L, (downloaded * 100L) / totalBytes);
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent;
                                final long d = downloaded;
                                final int p = percent;
                                post(() -> callback.onProgress(p, d, totalBytes));
                            }
                        }
                    }
                    out.flush();
                }

                String actualSha256 = UpdateValidator.bytesToHex(digest.digest());
                if (!UpdateValidator.verifySha256(actualSha256, info.sha256)) {
                    Log.w(TAG, "SHA-256 verification failed; deleting downloaded APK");
                    safeDelete(tmpFile);
                    post(() -> callback.onError("Security check failed: downloaded file checksum does not match."));
                    return;
                }

                if (finalFile.exists()) {
                    safeDelete(finalFile);
                }
                if (!tmpFile.renameTo(finalFile)) {
                    safeDelete(tmpFile);
                    post(() -> callback.onError("Failed to finalize downloaded update file."));
                    return;
                }

                post(() -> callback.onSuccess(finalFile));
            } catch (UnknownHostException e) {
                safeDelete(tmpFile);
                post(() -> callback.onError("Internet connection lost during download."));
            } catch (SocketTimeoutException e) {
                safeDelete(tmpFile);
                post(() -> callback.onError("Download timed out. Please try again."));
            } catch (IOException | NoSuchAlgorithmException e) {
                Log.w(TAG, "APK download failed: " + e.getClass().getSimpleName());
                safeDelete(tmpFile);
                post(() -> callback.onError("Could not download update. Please try again."));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });

        return handle;
    }

    public static boolean canInstallPackages(@NonNull Context context) {
        return context.getPackageManager().canRequestPackageInstalls();
    }

    @NonNull
    public static Intent createUnknownSourcesSettingsIntent(@NonNull Context context) {
        return new Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + context.getPackageName())
        );
    }

    /**
     * Opens Android's standard Package Installer confirmation screen via FileProvider.
     * Never attempts silent installation.
     */
    public static boolean launchPackageInstaller(@NonNull Context context, @NonNull File apkFile) {
        if (!apkFile.exists()) {
            return false;
        }
        try {
            String authority = context.getPackageName() + ".fileprovider";
            Uri contentUri = FileProvider.getUriForFile(context, authority, apkFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(contentUri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Failed to open package installer: " + e.getClass().getSimpleName());
            return false;
        }
    }

    @Nullable
    static UpdateInfo parseVersionJson(@NonNull String rawJson) throws JSONException {
        JSONObject obj = new JSONObject(rawJson);
        long versionCode = obj.optLong("versionCode", -1L);
        String versionName = obj.optString("versionName", "");
        String apkUrl = obj.optString("apkUrl", "");
        String sha256 = obj.optString("sha256", "");

        String releaseNotes = "";
        Object notesObj = obj.opt("releaseNotes");
        if (notesObj instanceof JSONArray) {
            JSONArray arr = (JSONArray) notesObj;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                String line = arr.optString(i, "").trim();
                if (!line.isEmpty()) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append("• ").append(line);
                }
            }
            releaseNotes = sb.toString();
        } else if (notesObj != null && !JSONObject.NULL.equals(notesObj)) {
            releaseNotes = UpdateValidator.normalizeReleaseNotes(String.valueOf(notesObj));
        }

        return UpdateValidator.buildValidatedUpdateInfo(versionCode, versionName, releaseNotes, apkUrl, sha256);
    }

    private static HttpURLConnection openSafeHttpsConnection(String urlString) throws IOException {
        String current = urlString;
        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            if (!UpdateValidator.isSafeHttpsUrl(current)) {
                throw new IOException("Blocked non-HTTPS update URL");
            }
            HttpURLConnection conn = (HttpURLConnection) new URL(current).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json, application/vnd.android.package-archive, */*");

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.trim().isEmpty()) {
                    throw new IOException("Redirect without Location header");
                }
                current = new URL(new URL(current), location.trim()).toString();
                continue;
            }
            return conn;
        }
        throw new IOException("Too many redirects");
    }

    private static String readLimitedUtf8(InputStream in, int maxBytes) throws IOException {
        try (InputStream bis = new BufferedInputStream(in);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int total = 0;
            int read;
            while ((read = bis.read(buf)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new IOException("Update metadata exceeded size limit");
                }
                out.write(buf, 0, read);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private static boolean hasEnoughSpace(File dir, long requiredBytes) {
        try {
            StatFs statFs = new StatFs(dir.getAbsolutePath());
            return statFs.getAvailableBytes() >= requiredBytes;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private static void cleanupOldFiles(File dir) {
        File[] files = dir.listFiles();
        if (files == null) {
            return;
        }
        for (File f : files) {
            if (f.isFile()) {
                safeDelete(f);
            }
        }
    }

    private static void safeDelete(@Nullable File file) {
        if (file != null && file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private static void post(Runnable r) {
        MAIN_HANDLER.post(r);
    }
}
