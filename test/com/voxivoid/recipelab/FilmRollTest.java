package com.voxivoid.recipelab;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;

class FilmRollTest {
    @Test void startsOffAndCyclesLimits() {
        FilmRoll r = new FilmRoll();
        assertFalse(r.enabled());
        assertEquals("--", r.sevenSegText());
        assertNull(r.statusBadge());

        r.stepMode(+1);
        assertEquals(FilmRoll.EXP_12, r.mode());
        assertEquals(12, r.limit());
        assertEquals(" S", r.sevenSegText());
        assertEquals("ROLL S/12", r.statusBadge());

        r.stepMode(+1);
        assertEquals(FilmRoll.EXP_24, r.mode());
        r.stepMode(+1);
        assertEquals(FilmRoll.EXP_36, r.mode());
        r.stepMode(+1);
        assertEquals(FilmRoll.OFF, r.mode());
    }

    @Test void advanceLocksStockAndDetectsRollEnd() {
        FilmRoll r = new FilmRoll();
        r.setMode(FilmRoll.EXP_12);
        assertFalse(r.blocksRecipeChange());

        assertFalse(r.advance("Kodak Portra 400"));
        assertEquals(1, r.shot());
        assertEquals("01", r.sevenSegText());
        assertEquals("ROLL 01/12", r.statusBadge());
        assertEquals("Kodak Portra 400", r.lockedKey());
        assertTrue(r.blocksRecipeChange());

        r.setLockStock(false);
        assertFalse(r.blocksRecipeChange());
        r.setLockStock(true);
        assertTrue(r.blocksRecipeChange());

        for (int i = 1; i < 11; i++) assertFalse(r.advance("Kodak Portra 400"));
        assertTrue(r.advance("Kodak Portra 400"));
        assertTrue(r.finished());
        assertEquals("En", r.sevenSegText());
        assertEquals("ROLL END 12/12", r.statusBadge());
        assertFalse(r.advance("Kodak Portra 400"));

        r.rewind();
        assertFalse(r.finished());
        assertEquals(0, r.shot());
        assertNull(r.lockedKey());
        assertFalse(r.blocksRecipeChange());
    }

    @Test void encodeDecodeRoundTripsAndHandlesGarbage() {
        FilmRoll r = new FilmRoll();
        r.setMode(FilmRoll.EXP_24);
        r.advance("Velvia");
        r.advance("Velvia");
        FilmRoll back = FilmRoll.decode(r.encode());
        assertEquals(FilmRoll.EXP_24, back.mode());
        assertEquals(2, back.shot());
        assertTrue(back.lockStock());
        assertEquals("Velvia", back.lockedKey());

        FilmRoll empty = FilmRoll.decode(null);
        assertFalse(empty.enabled());
        FilmRoll bad = FilmRoll.decode("bad;data");
        assertFalse(bad.enabled());
    }

    @Test void everyBuiltInRecipeMapsToExistingFilmArtworkPng() throws Exception {
        File dir = new File("assets/ml/films");
        assumeTrue(dir.isDirectory(), "run from repository root");
        for (Recipes.Recipe recipe : Recipes.ALL) {
            String key = FilmRoll.filmArtKey(recipe);
            assertNotNull(key);
            File png = new File(dir, key + ".png");
            assertTrue(png.isFile(), "missing film artwork " + png + " for " + recipe.name);
            byte[] bytes = Files.readAllBytes(png.toPath());
            assertTrue(bytes.length > 1000, "unexpectedly small png " + png);
            assertEquals(6, bytes[25] & 0xff, png + " should be RGBA PNG");
            String[] cands = FilmRoll.sdFilmCandidates(recipe);
            assertTrue(cands.length >= 2);
            for (String c : cands) {
                int dot = c.indexOf('.');
                assertTrue(dot >= 1 && dot <= 8, "SD filename must satisfy DOS 8.3: " + c);
            }
        }
    }
}
