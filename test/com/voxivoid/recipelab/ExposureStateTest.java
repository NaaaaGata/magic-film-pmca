package com.voxivoid.recipelab;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExposureStateTest {
    @Test void formatsShutterSpeedsCleanly() {
        assertEquals("1/4000", ExposureState.formatShutter(1, 4000));
        assertEquals("1/250", ExposureState.formatShutter(1, 250));
        assertEquals("0.5\"", ExposureState.formatShutter(1, 2));
        assertEquals("0.4\"", ExposureState.formatShutter(10, 25));
        assertEquals("1.3\"", ExposureState.formatShutter(13, 10));
        assertEquals("1\"", ExposureState.formatShutter(1, 1));
        assertEquals("30\"", ExposureState.formatShutter(30, 1));
        assertEquals("BULB", ExposureState.formatShutter(65535, 1));
        assertEquals("--", ExposureState.formatShutter(0, 0));
    }

    @Test void formatsApertureAndManualLens() {
        assertEquals("F1.4", ExposureState.formatAperture(140));
        assertEquals("F2.8", ExposureState.formatAperture(280));
        assertEquals("F4.0", ExposureState.formatAperture(400));
        assertEquals("F11", ExposureState.formatAperture(1100));
        assertEquals("F--", ExposureState.formatAperture(0));
        assertEquals("F--", ExposureState.formatAperture(65535));
    }

    @Test void formatsIsoWithAndWithoutDxSync() {
        assertEquals("ISO AUTO", ExposureState.formatIso(0, false, 400));
        assertEquals("ISO 400", ExposureState.formatIso(400, false, 400));
        assertEquals("ISO --", ExposureState.formatIso(-1, false, 400));
        assertEquals("DX 400", ExposureState.formatIso(400, true, 400));
        assertEquals("DX 800", ExposureState.formatIso(0, true, 800));
    }

    @Test void stepsThroughSupportedIsoStopsAndWraps() {
        List<Integer> isos = Arrays.asList(0, 100, 200, 400, 800);
        assertEquals(100, ExposureState.stepIso(0, +1, isos));
        assertEquals(800, ExposureState.stepIso(0, -1, isos));
        assertEquals(0, ExposureState.stepIso(800, +1, isos));
        assertEquals(200, ExposureState.stepIso(400, -1, isos));
        assertEquals(800, ExposureState.stepIso(320, +1, isos));
        assertEquals(400, ExposureState.stepIso(250, +1, isos));
    }

    @Test void cyclesPasmSceneModes() {
        List<String> supported = Arrays.asList(
                ExposureState.MODE_AUTO, ExposureState.MODE_P, ExposureState.MODE_A,
                ExposureState.MODE_S, ExposureState.MODE_M);
        assertEquals(ExposureState.MODE_A, ExposureState.nextSceneMode(ExposureState.MODE_P, +1, supported));
        assertEquals(ExposureState.MODE_P, ExposureState.nextSceneMode(ExposureState.MODE_M, +1, supported));
        assertEquals(ExposureState.MODE_M, ExposureState.nextSceneMode(ExposureState.MODE_P, -1, supported));
        assertEquals(ExposureState.MODE_P, ExposureState.nextSceneMode(null, +1, Collections.<String>emptyList()));
    }

    @Test void detectsMultiDialModelsAndRoutesUpperDials() {
        assertTrue(ExposureState.isMultiDialModel("ILCE-7"));
        assertTrue(ExposureState.isMultiDialModel("ILCE-6000"));
        assertFalse(ExposureState.isMultiDialModel("ILCE-5100"));

        ExposureState m = new ExposureState(ExposureState.MODE_M, 1, 250, 280, 400);
        assertEquals(ExposureState.ACT_APERTURE, ExposureState.dialAction(Keys.K_DIAL_CW, true, MlConfig.DIAL_EXPO_AUTO, m));
        assertEquals(ExposureState.ACT_SHUTTER, ExposureState.dialAction(Keys.K_DIAL2_CCW, true, MlConfig.DIAL_EXPO_AUTO, m));
        assertEquals(ExposureState.ACT_NONE, ExposureState.dialAction(Keys.K_WHEEL_CW, true, MlConfig.DIAL_EXPO_AUTO, m));

        // Single-wheel camera (e.g. A5100) keeps DIAL_1 for film scrolling when mode is AUTO, unless ON is explicit
        assertEquals(ExposureState.ACT_NONE, ExposureState.dialAction(Keys.K_DIAL_CW, false, MlConfig.DIAL_EXPO_AUTO, m));
        assertEquals(ExposureState.ACT_APERTURE, ExposureState.dialAction(Keys.K_DIAL_CW, false, MlConfig.DIAL_EXPO_ON, m));
        assertEquals(ExposureState.ACT_NONE, ExposureState.dialAction(Keys.K_DIAL_CW, true, MlConfig.DIAL_EXPO_OFF, m));

        // Manual lens without electronic aperture falls back to shutter speed on front dial in M mode, NONE in A mode
        ExposureState manualLensM = new ExposureState(ExposureState.MODE_M, 1, 125, 0, 400);
        ExposureState manualLensA = new ExposureState(ExposureState.MODE_A, 1, 125, 0, 400);
        assertEquals(ExposureState.ACT_SHUTTER, ExposureState.dialAction(Keys.K_DIAL_CW, true, MlConfig.DIAL_EXPO_AUTO, manualLensM));
        assertEquals(ExposureState.ACT_NONE, ExposureState.dialAction(Keys.K_DIAL_CW, true, MlConfig.DIAL_EXPO_AUTO, manualLensA));

        ExposureState modeS = new ExposureState(ExposureState.MODE_S, 1, 500, 400, 400);
        ExposureState modeP = new ExposureState(ExposureState.MODE_P, 1, 125, 560, 0);
        assertEquals(ExposureState.ACT_SHUTTER, ExposureState.dialAction(Keys.K_DIAL_CW, true, MlConfig.DIAL_EXPO_AUTO, modeS));
        assertEquals(ExposureState.ACT_PROGRAM_SHIFT, ExposureState.dialAction(Keys.K_DIAL2_CW, true, MlConfig.DIAL_EXPO_AUTO, modeP));
    }

    @Test void formatsMenuValuesAndSummaries() {
        ExposureState a = new ExposureState(ExposureState.MODE_A, 1, 125, 280, 0);
        assertEquals("1/125 (AUTO)", a.shutterMenuValue());
        assertEquals("F2.8", a.apertureMenuValue());
        assertEquals("A · 1/125 · F2.8 · ISO AUTO", a.panelSummary(false, 400));
        assertEquals("A  1/125  F2.8  DX 400", a.osdSummary(true, 400));
    }
}
