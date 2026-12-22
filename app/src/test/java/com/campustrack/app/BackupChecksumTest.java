package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.data.backup.BackupManager;

import org.junit.Test;

/**
 * Unit tests for BackupManager checksum and filename helpers.
 */
public class BackupChecksumTest {

    @Test
    public void sha256_isDeterministicAndDetectsTampering() {
        String original = "{\"subjects\":[{\"id\":1,\"name\":\"Math\"}]}";
        String modified = "{\"subjects\":[{\"id\":1,\"name\":\"Physics\"}]}";

        String hash1 = BackupManager.computeSha256(original);
        String hash2 = BackupManager.computeSha256(original);
        String hashMod = BackupManager.computeSha256(modified);

        assertEquals(64, hash1.length());
        assertEquals(hash1, hash2);
        assertNotEquals(hash1, hashMod);
    }

    @Test
    public void suggestedBackupFileName_matchesExpectedPattern() {
        String name = BackupManager.suggestedBackupFileName();
        assertTrue(name.startsWith("CampusTrack_Backup_"));
        assertTrue(name.endsWith(".json"));
        assertTrue(name.matches("CampusTrack_Backup_\\d{4}-\\d{2}-\\d{2}\\.json"));
    }
}
