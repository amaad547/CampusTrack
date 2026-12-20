package com.campustrack.app.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.dao.UserProfileDao;
import com.campustrack.app.data.local.entity.UserProfileEntity;

/**
 * Local-only repository for the singleton student profile stored in Room.
 */
public class UserProfileRepository {

    public interface SaveCallback {
        void onComplete(boolean success, @Nullable String error);
    }

    private final UserProfileDao userProfileDao;

    public UserProfileRepository(Context context) {
        this.userProfileDao = AppDatabase.getInstance(context).userProfileDao();
    }

    public LiveData<UserProfileEntity> observeProfile() {
        return userProfileDao.observeProfile();
    }

    public void saveProfile(
            @NonNull String fullName,
            @NonNull String collegeName,
            @NonNull String courseBranch,
            @NonNull String currentSemester,
            @Nullable String studentId,
            @Nullable String email,
            @Nullable SaveCallback callback
    ) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                String cleanId = (studentId == null || studentId.trim().isEmpty()) ? null : studentId.trim();
                String cleanEmail = (email == null || email.trim().isEmpty()) ? null : email.trim();
                UserProfileEntity entity = new UserProfileEntity(
                        fullName.trim(),
                        collegeName.trim(),
                        courseBranch.trim(),
                        currentSemester.trim(),
                        cleanId,
                        cleanEmail,
                        System.currentTimeMillis()
                );
                userProfileDao.upsert(entity);
                if (callback != null) {
                    callback.onComplete(true, null);
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onComplete(false, e.getMessage());
                }
            }
        });
    }
}
