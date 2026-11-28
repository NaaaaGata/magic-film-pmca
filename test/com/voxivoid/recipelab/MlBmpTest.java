package com.voxivoid.recipelab;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MlBmpTest {
    private static final String[] BUNDLED_CROPS = {
        "CineSco2.bmp", "2_1.bmp", "16x9_blk.bmp", "hd_ta.bmp",
        "PhiPhoto.bmp", "PhiVideo.bmp", "CrssMtr2.bmp", "Passport.bmp",
    };

    private static final String[] BUNDLED_ICONS = {
        "audio.png", "expo.png", "overlay.png", "movie.png", "shoot.png",
        "focus.png", "display.png", "prefs.png", "debug.png", "info.png",
        "mymenu.png", "script.png", "Q-forward.png", "Q-back.png",
        "forward.png", "modules.png", "modified.png",
    };

    @Test void decodesAllBundledMagicLanternCropmarks() throws Exception {
        File dir = new File("assets/ml/cropmks");
        assumeTrue(dir.isDirectory(), "run from repository root");
        for (String name : BUNDLED_CROPS) {
            byte[] raw = Files.readAllBytes(new File(dir, name).toPath());
            MlBmp.Decoded d = MlBmp.decode(raw, true, 0);
            assertNotNull(d, name + " should decode cleanly");
            assertTrue(d.width == 720 || d.width == 360, name + " width=" + d.width);
            assertTrue(d.height == 480 || d.height == 240, name + " height=" + d.height);
            assertEquals(d.width * d.height, d.argb.length, name);

            // Open framing quadrant (w/4, h/4) should remain transparent on all framing overlays
            int openPx = d.argb[(d.height / 4) * d.width + (d.width / 4)];
            assertEquals(0x00000000, openPx, name + " quadrant pixel should be transparent");

            int opaque = 0;
            for (int px : d.argb) if ((px >>> 24) != 0) opaque++;
            assertTrue(opaque > 100, name + " should contain visible overlay pixels");
        }
    }

    @Test void cineScopeMatteAndLineModesDiffer() throws Exception {
        File f = new File("assets/ml/cropmks/CineSco2.bmp");
        assumeTrue(f.isFile(), "run from repository root");
        byte[] raw = Files.readAllBytes(f.toPath());

        MlBmp.Decoded dim = MlBmp.decode(raw, true, 0);
        MlBmp.Decoded line = MlBmp.decode(raw, false, 0);
        assertNotNull(dim);
        assertNotNull(line);
        // Top letterbox row (y=4, x=10) is matte black in dim mode and transparent inside matte in line mode
        assertEquals(0xB8000000, dim.argb[4 * dim.width + 10]);
        assertEquals(0x00000000, line.argb[4 * line.width + 10]);

        // Both contain bright red/cyan framing lines somewhere
        boolean hasRed = false;
        for (int px : dim.argb) {
            if (px == 0xEEEF4444) { hasRed = true; break; }
        }
        assertTrue(hasRed, "CineSco2 should preserve Canon VRAM red crop lines");
    }

    @Test void phiPhotoLineArtGetsWhiteSpiralAndHalo() throws Exception {
        File f = new File("assets/ml/cropmks/PhiPhoto.bmp");
        assumeTrue(f.isFile(), "run from repository root");
        byte[] raw = Files.readAllBytes(f.toPath());
        MlBmp.Decoded d = MlBmp.decode(raw, true, 720);
        assertNotNull(d);

        int white = 0, halo = 0;
        for (int px : d.argb) {
            if (px == 0xEEFFFFFF) white++;
            else if (px == 0x88000000) halo++;
        }
        assertTrue(white > 2000, "PhiPhoto spiral should map to crisp white");
        assertTrue(halo > 1000, "PhiPhoto spiral should carry 1px contrast halo");
    }

    @Test void twoToOneMatteAndSyntheticRle8DeltaDecodeCleanly() throws Exception {
        File f = new File("assets/ml/cropmks/2_1.bmp");
        assumeTrue(f.isFile(), "run from repository root");
        byte[] raw = Files.readAllBytes(f.toPath());
        MlBmp.Decoded dim = MlBmp.decode(raw, true, 0);
        assertNotNull(dim);
        assertEquals(720, dim.width);
        assertEquals(480, dim.height);
        // 2_1.bmp from jip_hop carries a 144px bottom letterbox matte (rows 336..479)
        assertEquals(0x00000000, dim.argb[240 * 720 + 360]);
        assertEquals(0xB8000000, dim.argb[469 * 720 + 360]);

        // Synthetic 8x8 RLE8 BMP testing (0,2,dx,dy) delta + absolute run
        byte[] syn = new byte[1078 + 16];
        syn[0] = 'B'; syn[1] = 'M';
        syn[10] = (byte) (1078 & 0xff); syn[11] = (byte) (1078 >> 8);
        syn[14] = 40;
        syn[18] = 8; // width = 8
        syn[22] = 8; // height = 8 (bottom-up)
        syn[26] = 1; // planes
        syn[28] = 8; // bpp
        syn[30] = 1; // BI_RLE8
        int p = 1078;
        // fy=0 -> sy=7: delta dx=2, dy=1 -> moves to (2, fy=1 -> sy=6), write index 8 (red) at x=2, then EOF
        syn[p++] = 0; syn[p++] = 2; syn[p++] = 2; syn[p++] = 1;
        syn[p++] = 1; syn[p++] = 8;
        syn[p++] = 0; syn[p++] = 1;
        MlBmp.Decoded sd = MlBmp.decode(syn, true, 0);
        assertNotNull(sd);
        assertEquals(0x00000000, sd.argb[7 * 8 + 0]);
        assertEquals(0xEEEF4444, sd.argb[6 * 8 + 2]);
    }

    @Test void downsamplePreservesOverlayLines() throws Exception {
        File f = new File("assets/ml/cropmks/CineSco2.bmp");
        assumeTrue(f.isFile(), "run from repository root");
        byte[] raw = Files.readAllBytes(f.toPath());
        MlBmp.Decoded small = MlBmp.decode(raw, true, 360);
        assertNotNull(small);
        assertEquals(360, small.width);
        assertEquals(240, small.height);
        boolean hasRed = false;
        for (int px : small.argb) if (px == 0xEEEF4444) { hasRed = true; break; }
        assertTrue(hasRed, "downsampling should prioritize red reticle lines over transparent background");
    }

    @Test void listsSortedSdCropmarksAndRejectsOversizedOrWrongExt(@TempDir File cardRoot) throws Exception {
        File dir = MlBmp.cropDir(cardRoot);
        assertNotNull(dir);
        assertTrue(dir.mkdirs());
        byte[] valid = new byte[128];
        valid[0] = 'B'; valid[1] = 'M';
        Files.write(new File(dir, "ZETA.BMP").toPath(), valid);
        Files.write(new File(dir, "alpha.bmp").toPath(), valid);
        Files.write(new File(dir, "notes.txt").toPath(), valid);
        Files.write(new File(dir, "tiny.bmp").toPath(), new byte[10]);

        String[] listed = MlBmp.listSdCropmarks(cardRoot);
        assertArrayEquals(new String[] { "alpha.bmp", "ZETA.BMP" }, listed);
        assertEquals(0, MlBmp.listSdCropmarks(null).length);
    }

    @Test void rejectsInvalidOrCorruptBmpData() {
        assertNull(MlBmp.decode(null, true, 0));
        assertNull(MlBmp.decode(new byte[10], true, 0));
        byte[] badSig = new byte[64];
        badSig[0] = 'P'; badSig[1] = 'N';
        assertNull(MlBmp.decode(badSig, true, 0));
    }

    @Test void bundledLogoIconsAndStaticFontsExistAndAreValid() throws Exception {
        File logo = new File("assets/ml/logo.png");
        assumeTrue(logo.isFile(), "run from repository root");
        byte[] logoBytes = Files.readAllBytes(logo.toPath());
        assertTrue(logoBytes.length > 500);
        assertEquals((byte) 0x89, logoBytes[0]);
        assertEquals((byte) 'P', logoBytes[1]);

        for (String name : BUNDLED_ICONS) {
            File icon = new File("assets/ml/icons", name);
            assertTrue(icon.isFile(), "missing " + icon);
            byte[] png = Files.readAllBytes(icon.toPath());
            assertTrue(png.length > 50, "empty " + icon);
            // IHDR color type at offset 25 == 6 (RGBA)
            assertEquals(6, png[25] & 0xff, name + " must be RGBA PNG");
        }

        for (String fn : new String[] { "assets/fonts/MagicLanternOSD.ttf", "assets/fonts/MlBarlowCondensed-Bold.ttf" }) {
            byte[] ttf = Files.readAllBytes(new File(fn).toPath());
            assertEquals(0x00010000, ByteBuffer.wrap(ttf).getInt(0), fn + " must be static TrueType sfnt 0x00010000");
            Set<Integer> cmap = LangTest.cmap(ttf);
            for (int c = 0x20; c < 0x7f; c++) {
                assertTrue(cmap.contains(c), fn + " missing ASCII U+" + Integer.toHexString(c));
            }
            assertTrue(cmap.contains(0x00B7), fn + " missing U+00B7 middle dot");
        }
    }
}
