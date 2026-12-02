package com.voxivoid.recipelab;

import static com.voxivoid.recipelab.Fixtures.recipe;
import static org.junit.jupiter.api.Assertions.*;

import com.voxivoid.recipelab.transfer.ArwPreview;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExifFilmStampTest {
    private static byte[] sonyJpeg(boolean le, boolean fillSpaces, int slackBytes, String existingDesc) {
        ByteBuffer t = ByteBuffer.allocate(4096).order(le ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        t.put(le ? (byte) 'I' : (byte) 'M').put(le ? (byte) 'I' : (byte) 'M').putShort((short) 42).putInt(8);
        int ifd0 = 8;
        int exif = ifd0 + 2 + 2 * 12 + 4;
        int ifd1 = exif + 2 + 2 * 12 + 4;
        int data = ifd1 + 2 + 3 * 12 + 4;
        int descOff = data;
        int commOff = descOff + 32;
        int makerOff = commOff + 64;
        byte[] maker = "SONY DSC  \0\0MN".getBytes();
        int thumbOff = (makerOff + maker.length + 1) & ~1;
        byte[] thumb = fakeThumb(160, 120);

        // IFD0: 0x010E ImageDescription (ASCII 32), 0x8769 ExifIFD
        t.position(ifd0);
        t.putShort((short) 2);
        entry(t, ExifFilmStamp.TAG_IMAGE_DESC, 2, 32, descOff);
        entry(t, ExifFilmStamp.TAG_EXIF_IFD, 4, 1, exif);
        t.putInt(ifd1);

        // ExifIFD: 0x927C MakerNote, 0x9286 UserComment (UNDEFINED 64)
        t.position(exif);
        t.putShort((short) 2);
        entry(t, 0x927C, 7, maker.length, makerOff);
        entry(t, ExifFilmStamp.TAG_USER_COMMENT, 7, 64, commOff);
        t.putInt(0);

        // IFD1: Orientation + JPEG thumbnail
        t.position(ifd1);
        t.putShort((short) 3);
        entry(t, 0x0103, 3, 1, 6);
        entry(t, ExifFilmStamp.TAG_JPEG_OFFSET, 4, 1, thumbOff);
        entry(t, ExifFilmStamp.TAG_JPEG_LENGTH, 4, 1, thumb.length);
        t.putInt(0);

        byte[] descBytes = new byte[32];
        Arrays.fill(descBytes, fillSpaces ? (byte) ' ' : (byte) 0);
        if (existingDesc != null) System.arraycopy(existingDesc.getBytes(), 0, descBytes, 0, existingDesc.length());
        else if (fillSpaces) descBytes[31] = 0;
        t.position(descOff);
        t.put(descBytes);

        byte[] commBytes = new byte[64];
        Arrays.fill(commBytes, fillSpaces ? (byte) ' ' : (byte) 0);
        if (fillSpaces) System.arraycopy("ASCII\0\0\0".getBytes(), 0, commBytes, 0, 8);
        t.position(commOff);
        t.put(commBytes);

        t.position(makerOff);
        t.put(maker);
        t.position(thumbOff);
        t.put(thumb);

        int tiffLen = thumbOff + thumb.length + slackBytes;
        byte[] tiff = Arrays.copyOf(t.array(), tiffLen);

        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(0xFF); o.write(0xD8);
        int segLen = 2 + 6 + tiff.length;
        o.write(0xFF); o.write(0xE1); o.write(segLen >> 8); o.write(segLen & 0xFF);
        o.write('E'); o.write('x'); o.write('i'); o.write('f'); o.write(0); o.write(0);
        o.write(tiff, 0, tiff.length);
        o.write(0xFF); o.write(0xDA); o.write(0); o.write(2);
        o.write(0xAA); o.write(0xBB);
        o.write(0xFF); o.write(0xD9);
        return o.toByteArray();
    }

    private static byte[] fakeThumb(int w, int h) {
        return new byte[] {
            (byte) 0xFF, (byte) 0xD8,
            (byte) 0xFF, (byte) 0xC0, 0x00, 0x0B, 0x08,
            (byte) (h >> 8), (byte) h, (byte) (w >> 8), (byte) w,
            0x01, 0x01, 0x11, 0x00,
            (byte) 0xFF, (byte) 0xDA, 0x00, 0x02,
            0x11, 0x22, 0x33, 0x44,
            (byte) 0xFF, (byte) 0xD9
        };
    }

    private static void entry(ByteBuffer t, int tag, int type, int count, int val) {
        t.putShort((short) tag).putShort((short) type).putInt(count).putInt(val);
    }

    private static int u16(byte[] b, int p, boolean le) {
        int x = b[p] & 0xFF, y = b[p + 1] & 0xFF;
        return le ? x | (y << 8) : (x << 8) | y;
    }

    private static int u32(byte[] b, int p, boolean le) {
        return le ? u16(b, p, true) | (u16(b, p + 2, true) << 16) : (u16(b, p, false) << 16) | u16(b, p + 2, false);
    }

    private static String readDesc(byte[] b, int tiff, boolean le) {
        int ifd0 = tiff + u32(b, tiff + 4, le);
        int n = u16(b, ifd0, le);
        for (int i = 0; i < n; i++) {
            int e = ifd0 + 2 + i * 12;
            if (u16(b, e, le) == ExifFilmStamp.TAG_IMAGE_DESC) {
                int c = u32(b, e + 4, le);
                int off = u32(b, e + 8, le);
                int len = c > 0 && b[tiff + off + c - 1] == 0 ? c - 1 : c;
                return new String(b, tiff + off, len, java.nio.charset.StandardCharsets.ISO_8859_1);
            }
        }
        return null;
    }

    private static String readComment(byte[] b, int tiff, boolean le) {
        int ifd0 = tiff + u32(b, tiff + 4, le);
        int n0 = u16(b, ifd0, le);
        int exif = -1;
        for (int i = 0; i < n0; i++) {
            int e = ifd0 + 2 + i * 12;
            if (u16(b, e, le) == ExifFilmStamp.TAG_EXIF_IFD) exif = tiff + u32(b, e + 8, le);
        }
        int n1 = u16(b, exif, le);
        for (int i = 0; i < n1; i++) {
            int e = exif + 2 + i * 12;
            if (u16(b, e, le) == ExifFilmStamp.TAG_USER_COMMENT) {
                int c = u32(b, e + 4, le);
                int off = u32(b, e + 8, le);
                assertEquals("UNICODE\0", new String(b, tiff + off, 8, java.nio.charset.StandardCharsets.US_ASCII));
                return new String(b, tiff + off + 8, c - 8, le ? java.nio.charset.StandardCharsets.UTF_16LE : java.nio.charset.StandardCharsets.UTF_16BE);
            }
        }
        return null;
    }

    @Test void stampsCompactJpegWithoutSlackAndPreservesSizeAndThumbnail(@TempDir File dir) throws Exception {
        for (boolean le : new boolean[] { true, false }) {
            byte[] jpeg = sonyJpeg(le, true, 0, null);
            int origLen = jpeg.length;
            File f = new File(dir, "DSC00001_" + le + ".JPG");
            Files.write(f.toPath(), jpeg);

            String res = ExifFilmStamp.stamp(f, recipe("Fujicolor 100"), true, false, Lang.JA);
            assertTrue(res.startsWith("exif: stamped "), res);

            byte[] after = Files.readAllBytes(f.toPath());
            assertEquals(origLen, after.length, "file size must never change");
            int tiff = ExifFilmStamp.locateTiff(after)[0];
            assertEquals("Simulating Fujicolor 100 film", readDesc(after, tiff, le));
            assertEquals("フジカラー 100 フィルムをシミュレート中", readComment(after, tiff, le));

            ArwPreview.Previews p = ArwPreview.locateExif(f);
            assertNotNull(p.small);
            assertEquals(160, p.small.width);
            assertEquals(120, p.small.height);

            // Second stamp does not overwrite already-stamped data
            assertEquals("exif: no blank slot", ExifFilmStamp.stamp(f, recipe("Velvia"), true, false, Lang.JA));
        }
    }

    @Test void usesApp1TrailingSlackForFullSimulationDetailsWithoutTouchingMakerNote(@TempDir File dir) throws Exception {
        byte[] jpeg = sonyJpeg(true, true, 360, null);
        File f = new File(dir, "DSC00002.JPG");
        Files.write(f.toPath(), jpeg);

        String res = ExifFilmStamp.stamp(f, recipe("Fujicolor 100"), true, false, Lang.EN);
        assertTrue(res.startsWith("exif: stamped "), res);
        byte[] after = Files.readAllBytes(f.toPath());
        assertEquals(jpeg.length, after.length);
        assertTrue(new String(after, java.nio.charset.StandardCharsets.ISO_8859_1).contains("SONY DSC  \0\0MN"));

        int tiff = ExifFilmStamp.locateTiff(after)[0];
        assertEquals("Simulating Fujicolor 100 film (DX ISO 100)", readDesc(after, tiff, true));
        assertEquals("フジカラー 100 フィルムをシミュレート中 (Fujicolor 100 · DX ISO 100)", readComment(after, tiff, true));
    }

    @Test void stampsRawTiffInPlaceAndPreservesArwPreviews(@TempDir File dir) throws Exception {
        byte[] arw = sonyJpeg(true, false, 0, null);
        int[] loc = ExifFilmStamp.locateTiff(arw);
        byte[] tiffOnly = Arrays.copyOfRange(arw, loc[0], loc[1]);
        File f = new File(dir, "DSC00003.ARW");
        Files.write(f.toPath(), tiffOnly);

        String res = ExifFilmStamp.stamp(f, recipe("Kodak Portra 400"), true, true, Lang.JA);
        assertTrue(res.startsWith("exif: stamped "), res);
        byte[] after = Files.readAllBytes(f.toPath());
        assertEquals(tiffOnly.length, after.length);
        assertEquals("Simulating Kodak Portra 400", readDesc(after, 0, true));
        assertEquals("コダック Portra 400 フィルムをシミュレート中", readComment(after, 0, true));

        ArwPreview.Previews p = ArwPreview.locate(f);
        assertNotNull(p.small);
        assertEquals(160, p.small.width);
    }

    @Test void neverOverwritesNonBlankExistingDescriptionOrUserComment() {
        byte[] b = sonyJpeg(true, true, 256, "User Holiday Photo");
        // ImageDescription is skipped, UserComment (which is blank) still stamps
        String res = ExifFilmStamp.stamp(b, recipe("Velvia"), false, false, Lang.JA);
        assertTrue(res.startsWith("exif: stamped "), res);
        int tiff = ExifFilmStamp.locateTiff(b)[0];
        assertTrue(readDesc(b, tiff, true).startsWith("User Holiday Photo"));
        assertTrue(readComment(b, tiff, true).contains("Velvia"));
    }

    @Test void stampsEveryBuiltInAndCustomRecipeCleanlyAcrossLanguages() {
        for (Recipes.Recipe r : Recipes.ALL) {
            byte[] jpeg = sonyJpeg(true, true, 320, null);
            String res = ExifFilmStamp.stamp(jpeg, r, true, false, Lang.JA);
            assertTrue(res.startsWith("exif: stamped "), r.name + " -> " + res);
        }
        byte[] custom = sonyJpeg(true, true, 320, null);
        assertTrue(ExifFilmStamp.stamp(custom, CustomRecipes.renamed(Recipes.FACTORY_LOOK, "夕焼けカスタム"), false, true, Lang.JA).startsWith("exif: stamped "));
    }

    @Test void truncatedAndCorruptedHeadersNeverThrow() {
        byte[] full = sonyJpeg(true, true, 128, null);
        for (int n = 0; n <= full.length; n += 17) {
            byte[] cut = Arrays.copyOf(full, n);
            assertNotNull(assertDoesNotThrow(() -> ExifFilmStamp.stamp(cut, recipe("Velvia"), false, false, Lang.JA)));
        }
    }

    @Test void dcfFilesAfterReturnsStrictlyNewerFilesInOrder(@TempDir File dir) throws Exception {
        File dcim = new File(dir, "DCIM");
        File f100 = new File(dcim, "100MSDCF");
        File f101 = new File(dcim, "101MSDCF");
        f100.mkdirs(); f101.mkdirs();
        Files.write(new File(f100, "DSC00001.JPG").toPath(), new byte[] { 1 });
        Files.write(new File(f100, "DSC00002.JPG").toPath(), new byte[] { 1 });
        Files.write(new File(f100, "DSC00002.ARW").toPath(), new byte[] { 1 });
        Files.write(new File(f101, "DSC00003.JPG").toPath(), new byte[] { 1 });

        List<File> next = Dcf.filesAfter(dcim, new int[] { 100, 1 }, 8);
        assertEquals(3, next.size());
        assertEquals("DSC00002.ARW", next.get(0).getName());
        assertEquals("DSC00002.JPG", next.get(1).getName());
        assertEquals("DSC00003.JPG", next.get(2).getName());
    }
}
