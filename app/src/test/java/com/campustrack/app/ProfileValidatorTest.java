package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.domain.usecase.ProfileValidator;

import org.junit.Test;

/**
 * Unit tests for {@link ProfileValidator}.
 */
public class ProfileValidatorTest {

    @Test
    public void requiredField_rejectsNullAndBlank() {
        assertTrue(ProfileValidator.isRequiredValid("Amaad Hussain"));
        assertFalse(ProfileValidator.isRequiredValid(""));
        assertFalse(ProfileValidator.isRequiredValid("   "));
        assertFalse(ProfileValidator.isRequiredValid(null));
    }

    @Test
    public void optionalEmail_allowsEmptyAndValidatesNonEmpty() {
        assertTrue(ProfileValidator.isOptionalEmailValid(null));
        assertTrue(ProfileValidator.isOptionalEmailValid(""));
        assertTrue(ProfileValidator.isOptionalEmailValid("   "));
        assertTrue(ProfileValidator.isOptionalEmailValid("student@college.edu"));
        assertFalse(ProfileValidator.isOptionalEmailValid("not-an-email"));
        assertFalse(ProfileValidator.isOptionalEmailValid("missing@domain"));
    }

    @Test
    public void extractFirstName_handlesFullAndSingleNames() {
        assertEquals("Amaad", ProfileValidator.extractFirstName("Amaad Hussain"));
        assertEquals("Amaad", ProfileValidator.extractFirstName("  Amaad  "));
        assertEquals("", ProfileValidator.extractFirstName("   "));
        assertEquals("", ProfileValidator.extractFirstName(null));
    }
}
