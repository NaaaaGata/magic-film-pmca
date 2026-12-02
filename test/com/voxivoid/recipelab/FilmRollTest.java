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
        assertFalse(empty.dxIsoSync());
        FilmRoll bad = FilmRoll.decode("bad;data");
        assertFalse(bad.enabled());

        FilmRoll legacy = FilmRoll.decode("1;3;1;Velvia");
        assertEquals(FilmRoll.EXP_12, legacy.mode());
        assertEquals(3, legacy.shot());
        assertFalse(legacy.dxIsoSync());

        r.setDxIsoSync(true);
        r.setMode(FilmRoll.OFF);
        FilmRoll syncOffRoll = FilmRoll.decode(r.encode());
        assertFalse(syncOffRoll.enabled());
        assertTrue(syncOffRoll.dxIsoSync());
    }

    @Test void nominalDxIsoAndCameraSnapping() {
        assertEquals(400, FilmRoll.nominalIso(Fixtures.recipe("Kodak Portra 400")));
        assertEquals(800, FilmRoll.nominalIso(Fixtures.recipe("Kodak Portra 800")));
        assertEquals(100, FilmRoll.nominalIso(Fixtures.recipe("Kodak Pro Image 100")));
        assertEquals(100, FilmRoll.nominalIso(Fixtures.recipe("Fujicolor 100")));
        assertEquals(400, FilmRoll.nominalIso(Fixtures.recipe("Fuji Simple Ace 400")));
        assertEquals(50, FilmRoll.nominalIso(Fixtures.recipe("Velvia")));
        assertEquals(64, FilmRoll.nominalIso(Fixtures.recipe("Kodachrome 64")));
        assertEquals(800, FilmRoll.nominalIso(Fixtures.recipe("Cinestill 800T")));
        assertEquals(3200, FilmRoll.nominalIso(Fixtures.recipe("Ilford Delta 3200")));
        assertEquals(1600, FilmRoll.nominalIso(CustomRecipes.renamed(Recipes.FACTORY_LOOK, "Night 1600")));
        assertEquals(400, FilmRoll.nominalIso(CustomRecipes.renamed(Recipes.FACTORY_LOOK, "Custom Look")));

        java.util.List<Integer> a7Isos = java.util.Arrays.asList(0, 50, 64, 80, 100, 125, 160, 200, 250, 320, 400, 640, 800, 1600, 3200);
        assertEquals(0, FilmRoll.resolveCameraIso(0, a7Isos));
        assertEquals(64, FilmRoll.resolveCameraIso(64, a7Isos));
        assertEquals(160, FilmRoll.resolveCameraIso(160, a7Isos));
        assertEquals(400, FilmRoll.resolveCameraIso(400, a7Isos));
        java.util.List<Integer> min100 = java.util.Arrays.asList(0, 100, 200, 400, 800);
        assertEquals(100, FilmRoll.resolveCameraIso(50, min100));
        assertEquals(200, FilmRoll.resolveCameraIso(160, min100));
    }

    @Test void everyBuiltInRecipeMapsToExistingFilmArtworkPng() throws Exception {
        assertEquals("fujicolor_100", FilmRoll.filmArtKey(Fixtures.recipe("Fujicolor 100")));
        assertEquals("fuji_simpleace", FilmRoll.filmArtKey(Fixtures.recipe("Fuji Simple Ace 400")));
        assertEquals("kodak_portra800", FilmRoll.filmArtKey(Fixtures.recipe("Kodak Portra 800")));
        assertEquals("kodak_proimage", FilmRoll.filmArtKey(Fixtures.recipe("Kodak Pro Image 100")));
        File dir = new File("assets/ml/films");
        assumeTrue(dir.isDirectory(), "run from repository root");
        java.util.Set<String> keys = new java.util.HashSet<String>();
        for (Recipes.Recipe recipe : Recipes.ALL) {
            String key = FilmRoll.filmArtKey(recipe);
            assertNotNull(key);
            assertTrue(keys.add(key), "duplicate artwork key " + key + " for " + recipe.name);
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
        assertEquals(Recipes.ALL.length, keys.size());
    }
}
