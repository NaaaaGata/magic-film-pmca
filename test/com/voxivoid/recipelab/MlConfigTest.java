package com.voxivoid.recipelab;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MlConfigTest {
    @Test void defaultsAndRoundTrip() {
        MlConfig c = new MlConfig();
        assertEquals(MlConfig.VF_ML_OSD, c.vfStyle);
        assertEquals(MlConfig.EVF_CLEAN, c.evfMode);
        assertTrue(c.hidesPanelInEvf(true));
        assertFalse(c.hidesPanelInEvf(false));
        assertFalse(c.filmCurtain(false));
        c.stepVf(+1);
        c.stepVf(+1);
        assertEquals(MlConfig.VF_FILM_PEEK, c.vfStyle);
        assertTrue(c.filmCurtain(false));
        assertFalse(c.filmCurtain(false, true)); // looking into EVF opens M-Film door
        assertFalse(c.filmCurtain(true));
        c.stepVf(+1);
        assertEquals(MlConfig.VF_FILM_PURE, c.vfStyle);
        assertTrue(c.filmCurtain(true));
        assertFalse(c.filmCurtain(true, true));

        c.stepEvf(+1);
        assertEquals(MlConfig.EVF_PURE, c.evfMode);
        assertTrue(c.hidesHudInEvf(true));

        c.stepCrop(+1);
        c.stepMask(+1);
        c.stepGrid(+1);
        c.stepSafe(+1);
        c.stepIntvSec(+1);
        c.stepIntvFrames(-1);
        c.stepAeb(+2);
        c.stepDialExpo(+1);

        MlConfig back = MlConfig.decode(c.encode());
        assertEquals(c.vfStyle, back.vfStyle);
        assertEquals(c.evfMode, back.evfMode);
        assertEquals(c.crop, back.crop);
        assertEquals(c.cropMask, back.cropMask);
        assertEquals(c.grid, back.grid);
        assertEquals(c.safe, back.safe);
        assertEquals(c.intvSecIdx, back.intvSecIdx);
        assertEquals(c.intvFramesIdx, back.intvFramesIdx);
        assertEquals(c.aeb, back.aeb);
        assertEquals(c.dialExpo, back.dialExpo);
    }

    @Test void aebOffsetsClampInsideCameraRange() {
        assertArrayEquals(new int[] { -3, 0, 3 }, MlConfig.aebOffsets(MlConfig.AEB_10, 0));
        assertArrayEquals(new int[] { 7, 13, 15 }, MlConfig.aebOffsets(MlConfig.AEB_20, 13));
        assertArrayEquals(new int[] { -15, -14, -12 }, MlConfig.aebOffsets(MlConfig.AEB_07, -14));
        assertArrayEquals(new int[] { 2 }, MlConfig.aebOffsets(MlConfig.AEB_OFF, 2));
    }

    @Test void cropAspectsAndSafeFractions() {
        assertEquals(2.39f, MlConfig.cropAspect(MlConfig.CROP_239), 0.001f);
        assertEquals(2.0f, MlConfig.cropAspect(MlConfig.CROP_200), 0.001f);
        assertEquals(0.8f, MlConfig.cropAspect(MlConfig.CROP_45), 0.001f);
        assertEquals(0.90f, MlConfig.safeFraction(MlConfig.SAFE_90), 0.001f);
        assertEquals(0.80f, MlConfig.safeFraction(MlConfig.SAFE_80), 0.001f);
        assertEquals("ml/cropmks/CineSco2.bmp", MlConfig.cropAsset(MlConfig.CROP_239));
        assertEquals("ml/cropmks/PhiPhoto.bmp", MlConfig.cropAsset(MlConfig.CROP_PHI_PHOTO));
        assertNull(MlConfig.cropAsset(MlConfig.CROP_OFF));
        assertNull(MlConfig.cropAsset(MlConfig.CROP_11));
    }

    @Test void sdCropmarksCycleAndPersist() {
        MlConfig c = new MlConfig();
        c.setSdCrops(new String[] { "ANAMORPH.BMP", "custom2.bmp" });
        // Step backwards from OFF lands on last SD cropmark
        c.stepCrop(-1);
        assertEquals("custom2.bmp", c.sdCropFile());
        assertEquals("custom2", c.currentCropLabel());

        MlConfig restored = MlConfig.decode(c.encode());
        restored.setSdCrops(new String[] { "ANAMORPH.BMP", "custom2.bmp" });
        assertEquals("custom2.bmp", restored.sdCropFile());

        // Missing file falls back cleanly to OFF
        restored.setSdCrops(new String[] { "ANAMORPH.BMP" });
        assertEquals(MlConfig.CROP_OFF, restored.crop);
        assertNull(restored.sdCropFile());
    }
}
