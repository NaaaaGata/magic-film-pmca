package com.voxivoid.recipelab;

import static org.junit.jupiter.api.Assertions.*;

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
}
