package com.voxivoid.recipelab;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MlConfigTest {
    @Test void defaultsAndRoundTrip() {
        MlConfig c = new MlConfig();
        assertEquals(MlConfig.VF_ML_OSD, c.vfStyle);
        assertFalse(c.filmCurtain(false));
        c.stepVf(+1);
        c.stepVf(+1);
        assertEquals(MlConfig.VF_FILM_PEEK, c.vfStyle);
        assertTrue(c.filmCurtain(false));
        assertFalse(c.filmCurtain(true));
        c.stepVf(+1);
        assertEquals(MlConfig.VF_FILM_PURE, c.vfStyle);
        assertTrue(c.filmCurtain(true));

        c.stepCrop(+1);
        c.stepMask(+1);
        c.stepGrid(+1);
        c.stepSafe(+1);
        c.stepIntvSec(+1);
        c.stepIntvFrames(-1);
        c.stepAeb(+2);

        MlConfig back = MlConfig.decode(c.encode());
        assertEquals(c.vfStyle, back.vfStyle);
        assertEquals(c.crop, back.crop);
        assertEquals(c.cropMask, back.cropMask);
        assertEquals(c.grid, back.grid);
        assertEquals(c.safe, back.safe);
        assertEquals(c.intvSecIdx, back.intvSecIdx);
        assertEquals(c.intvFramesIdx, back.intvFramesIdx);
        assertEquals(c.aeb, back.aeb);
    }

    @Test void aebOffsetsClampInsideCameraRange() {
        assertArrayEquals(new int[] { -3, 0, 3 }, MlConfig.aebOffsets(MlConfig.AEB_10, 0));
        assertArrayEquals(new int[] { 7, 13, 15 }, MlConfig.aebOffsets(MlConfig.AEB_20, 13));
        assertArrayEquals(new int[] { -15, -14, -12 }, MlConfig.aebOffsets(MlConfig.AEB_07, -14));
        assertArrayEquals(new int[] { 2 }, MlConfig.aebOffsets(MlConfig.AEB_OFF, 2));
    }

    @Test void cropAspectsAndSafeFractions() {
        assertEquals(2.39f, MlConfig.cropAspect(MlConfig.CROP_239), 0.001f);
        assertEquals(0.8f, MlConfig.cropAspect(MlConfig.CROP_45), 0.001f);
        assertEquals(0.90f, MlConfig.safeFraction(MlConfig.SAFE_90), 0.001f);
        assertEquals(0.80f, MlConfig.safeFraction(MlConfig.SAFE_80), 0.001f);
    }
}
