package com.campustrack.app.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.campustrack.app.domain.model.UpdateInfo;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure-Java validation helpers for in-app update metadata, cooldown checks,
 * HTTPS enforcement, and SHA-256 checksum verification.
 *
 * <p>Avoids Android-framework {@code org.json} stubs in JVM unit tests by offering
 * both strict structural validation and helper methods used by {@code AppUpdateManager}.</p>
 */
public final class UpdateValidator {

    public static final long AUTO_CHECK_COOLDOWN_MILLIS = 24L * 60L * 60L * 1000L; // 24 hours
    private static final Pattern SHA256_HEX_PATTERN = Pattern.compile("^[0-9a-fA-F]{64}$");

    private UpdateValidator() {
    }

    public static boolean isUpdateAvailable(long installedVersionCode, long remoteVersionCode) {
        return remoteVersionCode > 0L && remoteVersionCode > installedVersionCode;
    }

    public static boolean isCooldownExpired(long lastCheckMillis, long nowMillis) {
        if (lastCheckMillis <= 0L) {
            return true;
        }
        // Guard against clock jumping backwards so checks never stall permanently.
        if (nowMillis < lastCheckMillis) {
            return true;
        }
        return (nowMillis - lastCheckMillis) >= AUTO_CHECK_COOLDOWN_MILLIS;
    }

    public static boolean shouldShowAutoPrompt(
            @Nullable UpdateInfo info,
            long installedVersionCode,
            long dismissedVersionCode
    ) {
        if (info == null) {
            return false;
        }
        if (!isUpdateAvailable(installedVersionCode, info.versionCode)) {
            return false;
        }
        return info.versionCode != dismissedVersionCode;
    }

    public static boolean isSafeHttpsUrl(@Nullable String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            return false;
        }
        try {
            URI uri = new URI(rawUrl.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            return "https".equalsIgnoreCase(scheme) && host != null && !host.trim().isEmpty();
        } catch (URISyntaxException e) {
            return false;
        }
    }

    public static boolean isValidSha256Hex(@Nullable String hex) {
        if (hex == null) {
            return false;
        }
        return SHA256_HEX_PATTERN.matcher(hex.trim()).matches();
    }

    public static boolean verifySha256(@Nullable String actualHex, @Nullable String expectedHex) {
        if (!isValidSha256Hex(actualHex) || !isValidSha256Hex(expectedHex)) {
            return false;
        }
        String a = actualHex.trim().toLowerCase(Locale.US);
        String e = expectedHex.trim().toLowerCase(Locale.US);
        // Constant-time comparison
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ e.charAt(i);
        }
        return diff == 0;
    }

    @NonNull
    public static String bytesToHex(@NonNull byte[] bytes) {
        char[] hexChars = "0123456789abcdef".toCharArray();
        char[] out = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int v = bytes[i] & 0xFF;
            out[i * 2] = hexChars[v >>> 4];
            out[i * 2 + 1] = hexChars[v & 0x0F];
        }
        return new String(out);
    }

    /**
     * Validates parsed fields and constructs an {@link UpdateInfo}, returning {@code null}
     * if any required field is invalid or insecure (e.g., non-HTTPS URL or missing SHA-256).
     */
    @Nullable
    public static UpdateInfo buildValidatedUpdateInfo(
            long versionCode,
            @Nullable String versionName,
            @Nullable String releaseNotes,
            @Nullable String apkUrl,
            @Nullable String sha256
    ) {
        if (versionCode <= 0L) {
            return null;
        }
        if (versionName == null || versionName.trim().isEmpty()) {
            return null;
        }
        if (!isSafeHttpsUrl(apkUrl)) {
            return null;
        }
        if (!isValidSha256Hex(sha256)) {
            return null;
        }
        String notes = (releaseNotes != null && !releaseNotes.trim().isEmpty())
                ? releaseNotes.trim()
                : "";
        return new UpdateInfo(
                versionCode,
                versionName.trim(),
                notes,
                apkUrl.trim(),
                sha256.trim().toLowerCase(Locale.US)
        );
    }

    @NonNull
    public static String normalizeReleaseNotes(@Nullable String rawNotes) {
        if (rawNotes == null) {
            return "";
        }
        return rawNotes.trim();
    }
}
