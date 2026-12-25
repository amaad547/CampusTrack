package com.campustrack.app.domain.model;

import androidx.annotation.NonNull;

/**
 * Immutable metadata describing a remote APK release from {@code version.json}.
 */
public final class UpdateInfo {

    public final long versionCode;
    @NonNull
    public final String versionName;
    @NonNull
    public final String releaseNotes;
    @NonNull
    public final String apkUrl;
    @NonNull
    public final String sha256;

    public UpdateInfo(
            long versionCode,
            @NonNull String versionName,
            @NonNull String releaseNotes,
            @NonNull String apkUrl,
            @NonNull String sha256
    ) {
        this.versionCode = versionCode;
        this.versionName = versionName;
        this.releaseNotes = releaseNotes;
        this.apkUrl = apkUrl;
        this.sha256 = sha256;
    }
}
