package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.location.LocationValidator;

import org.junit.Test;

/**
 * Unit tests for {@link LocationValidator}.
 */
public class LocationValidatorTest {

    @Test
    public void latitude_validAndInvalidBounds() {
        assertTrue(LocationValidator.isValidLatitude(0.0));
        assertTrue(LocationValidator.isValidLatitude(90.0));
        assertTrue(LocationValidator.isValidLatitude(-90.0));
        assertFalse(LocationValidator.isValidLatitude(90.01));
        assertFalse(LocationValidator.isValidLatitude(-90.01));
        assertFalse(LocationValidator.isValidLatitude(Double.NaN));
        assertFalse(LocationValidator.isValidLatitude(Double.POSITIVE_INFINITY));
    }

    @Test
    public void longitude_validAndInvalidBounds() {
        assertTrue(LocationValidator.isValidLongitude(0.0));
        assertTrue(LocationValidator.isValidLongitude(180.0));
        assertTrue(LocationValidator.isValidLongitude(-180.0));
        assertFalse(LocationValidator.isValidLongitude(180.01));
        assertFalse(LocationValidator.isValidLongitude(-180.01));
        assertFalse(LocationValidator.isValidLongitude(Double.NaN));
    }

    @Test
    public void radius_validAndClamp() {
        assertTrue(LocationValidator.isValidRadius(150f));
        assertTrue(LocationValidator.isValidRadius(50f));
        assertTrue(LocationValidator.isValidRadius(2000f));
        assertFalse(LocationValidator.isValidRadius(49f));
        assertFalse(LocationValidator.isValidRadius(2001f));
        assertFalse(LocationValidator.isValidRadius(Float.NaN));

        assertEquals(50f, LocationValidator.clampRadius(10f), 0.01f);
        assertEquals(2000f, LocationValidator.clampRadius(5000f), 0.01f);
        assertEquals(LocationValidator.DEFAULT_RADIUS_METERS, LocationValidator.clampRadius(Float.NaN), 0.01f);
    }

    @Test
    public void name_rejectsBlank() {
        assertTrue(LocationValidator.isValidName("Main Campus"));
        assertFalse(LocationValidator.isValidName("   "));
        assertFalse(LocationValidator.isValidName(null));
    }
}
