package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.domain.model.UpdateInfo;
import com.campustrack.app.domain.usecase.UpdateValidator;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Unit tests for {@link UpdateValidator}.
 */
public class UpdateValidatorTest {

    private static final String VALID_SHA256 =
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
    private static final String VALID_URL =
            "https://campustrack-new.vercel.app/assets/campus-track.apk";

    @Test
    public void versionComparison_onlyTrueWhenRemoteIsGreater() {
        assertTrue(UpdateValidator.isUpdateAvailable(1, 2));
        assertFalse(UpdateValidator.isUpdateAvailable(2, 2));
        assertFalse(UpdateValidator.isUpdateAvailable(3, 2));
        assertFalse(UpdateValidator.isUpdateAvailable(1, 0));
        assertFalse(UpdateValidator.isUpdateAvailable(1, -5));
    }

    @Test
    public void cooldown_respects24HoursAndClockSkew() {
        long now = 1_700_000_000_000L;
        assertTrue(UpdateValidator.isCooldownExpired(0L, now));
        assertFalse(UpdateValidator.isCooldownExpired(now - 60_000L, now));
        assertFalse(UpdateValidator.isCooldownExpired(now - UpdateValidator.AUTO_CHECK_COOLDOWN_MILLIS + 1L, now));
        assertTrue(UpdateValidator.isCooldownExpired(now - UpdateValidator.AUTO_CHECK_COOLDOWN_MILLIS, now));
        assertTrue(UpdateValidator.isCooldownExpired(now + 10_000L, now)); // clock moved backwards
    }

    @Test
    public void autoPrompt_suppressedWhenDismissedOrNotNewer() {
        UpdateInfo info = new UpdateInfo(5, "1.5", "Notes", VALID_URL, VALID_SHA256);
        assertTrue(UpdateValidator.shouldShowAutoPrompt(info, 4, -1));
        assertFalse(UpdateValidator.shouldShowAutoPrompt(info, 4, 5));
        assertTrue(UpdateValidator.shouldShowAutoPrompt(info, 4, 3)); // new version after older dismissal
        assertFalse(UpdateValidator.shouldShowAutoPrompt(info, 5, -1));
        assertFalse(UpdateValidator.shouldShowAutoPrompt(null, 1, -1));
    }

    @Test
    public void urlValidation_enforcesHttpsOnly() {
        assertTrue(UpdateValidator.isSafeHttpsUrl(VALID_URL));
        assertFalse(UpdateValidator.isSafeHttpsUrl("http://campustrack-new.vercel.app/assets/campus-track.apk"));
        assertFalse(UpdateValidator.isSafeHttpsUrl("file:///sdcard/update.apk"));
        assertFalse(UpdateValidator.isSafeHttpsUrl(""));
        assertFalse(UpdateValidator.isSafeHttpsUrl(null));
    }

    @Test
    public void sha256Validation_andConstantTimeVerify() throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        String emptyHash = UpdateValidator.bytesToHex(md.digest("".getBytes(StandardCharsets.UTF_8)));
        assertEquals(VALID_SHA256, emptyHash);

        assertTrue(UpdateValidator.verifySha256(VALID_SHA256, VALID_SHA256.toUpperCase()));
        assertFalse(UpdateValidator.verifySha256(VALID_SHA256, "0".repeat(64)));
        assertFalse(UpdateValidator.verifySha256("not-a-hash", VALID_SHA256));
        assertFalse(UpdateValidator.verifySha256(null, VALID_SHA256));
    }

    @Test
    public void buildValidatedUpdateInfo_rejectsMissingOrInsecureFields() {
        assertNotNull(UpdateValidator.buildValidatedUpdateInfo(2, "1.1", "Fixes", VALID_URL, VALID_SHA256));
        assertNull(UpdateValidator.buildValidatedUpdateInfo(0, "1.1", "Fixes", VALID_URL, VALID_SHA256));
        assertNull(UpdateValidator.buildValidatedUpdateInfo(2, "", "Fixes", VALID_URL, VALID_SHA256));
        assertNull(UpdateValidator.buildValidatedUpdateInfo(2, "1.1", "Fixes", "http://example.com/a.apk", VALID_SHA256));
        assertNull(UpdateValidator.buildValidatedUpdateInfo(2, "1.1", "Fixes", VALID_URL, "fake-checksum"));
        assertNull(UpdateValidator.buildValidatedUpdateInfo(2, "1.1", "Fixes", VALID_URL, ""));
    }
}
