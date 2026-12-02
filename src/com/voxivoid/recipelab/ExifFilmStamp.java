package com.voxivoid.recipelab;

import java.io.File;
import java.io.RandomAccessFile;
import java.io.UnsupportedEncodingException;
import java.util.HashSet;
import java.util.Set;

/**
 * Stamps captured JPEGs (IFD0:ImageDescription and ExifIFD:UserComment) and ARWs with which film stock
 * Recipe Lab was simulating — strictly preserving file size and all existing MakerNote / thumbnail offsets.
 * Pure Java, no android.* imports (tools/test.sh).
 */
final class ExifFilmStamp {
    private ExifFilmStamp() {}

    /** covers the entire possible 64 KB JPEG APP1 EXIF segment */
    static final int HEAD = 68 * 1024;

    static final int TAG_IMAGE_DESC = 0x010E, TAG_EXIF_IFD = 0x8769, TAG_GPS_IFD = 0x8825,
            TAG_USER_COMMENT = 0x9286, TAG_INTEROP_IFD = 0xA005,
            TAG_STRIP_OFFSETS = 0x0111, TAG_STRIP_COUNTS = 0x0117,
            TAG_JPEG_OFFSET = 0x0201, TAG_JPEG_LENGTH = 0x0202;
    private static final int TYPE_ASCII = 2, TYPE_UNDEFINED = 7;

    /** Pure-ASCII ImageDescription (tag 0x010E) fitted within {@code maxChars} characters (excluding NUL). */
    static String asciiDescription(Recipes.Recipe r, boolean dxSync, boolean edited, int maxChars) {
        if (r == null || maxChars <= 0) return "";
        String iso = (dxSync ? "DX ISO " : "ISO ") + FilmRoll.nominalIso(r);
        String ed = edited ? ", edited" : "";
        String cleanName = sanitizeAscii(r.name);
        String shortName = sanitizeAscii(Recipes.stripMakerPrefix(r.name, r));
        String lead = r.group == 2
                ? "Simulating " + cleanName + " film simulation (" + iso + ed + ")"
                : r.isCustom()
                ? "Simulating custom film: " + cleanName + " (" + iso + ed + ")"
                : "Simulating " + cleanName + " film (" + iso + ed + ")";
        String[] candidates = {
            lead,
            "Simulating " + cleanName + " film",
            "Simulating " + cleanName,
            "Simulating " + shortName,
            "Film: " + shortName
        };
        for (int i = 0; i < candidates.length; i++) {
            if (candidates[i].length() <= maxChars) return candidates[i];
        }
        return candidates[candidates.length - 1].substring(0, maxChars);
    }

    /** Expressive UserComment (tag 0x9286 UNICODE) fitted within {@code maxChars} UTF-16 code units. */
    static String unicodeComment(Recipes.Recipe r, boolean dxSync, boolean edited, int lang, int maxChars) {
        if (r == null || maxChars <= 0) return "";
        String iso = (dxSync ? "DX ISO " : "ISO ") + FilmRoll.nominalIso(r);
        String[] candidates;
        if (lang == Lang.ZH_HANS) {
            String local = r.isCustom() ? r.name : Lang.labelIn(Lang.ZH_HANS, "recipe_" + Lang.slug(r.name), r.name);
            String shortLocal = Recipes.stripMakerPrefix(local, r);
            candidates = new String[] {
                "正在模拟 " + local + " 胶片 (" + r.name + " · " + iso + (edited ? " · 自定义微调" : "") + ")",
                "正在模拟 " + local + " 胶片 (" + iso + ")",
                "正在模拟 " + local + " 胶片",
                "模拟 " + shortLocal + " 胶片",
                shortLocal
            };
        } else if (lang == Lang.ZH_HANT) {
            String local = r.isCustom() ? r.name : Lang.labelIn(Lang.ZH_HANT, "recipe_" + Lang.slug(r.name), r.name);
            String shortLocal = Recipes.stripMakerPrefix(local, r);
            candidates = new String[] {
                "正在模擬 " + local + " 底片 (" + r.name + " · " + iso + (edited ? " · 自訂微調" : "") + ")",
                "正在模擬 " + local + " 底片 (" + iso + ")",
                "正在模擬 " + local + " 底片",
                "模擬 " + shortLocal + " 底片",
                shortLocal
            };
        } else if (lang == Lang.KO) {
            String local = r.isCustom() ? r.name : Lang.labelIn(Lang.KO, "recipe_" + Lang.slug(r.name), r.name);
            String shortLocal = Recipes.stripMakerPrefix(local, r);
            candidates = new String[] {
                local + " 필름 시뮬레이션 (" + r.name + " · " + iso + (edited ? " · 사용자 조정" : "") + ")",
                local + " 필름 시뮬레이션 (" + iso + ")",
                local + " 필름 시뮬레이션",
                shortLocal + " 필름",
                shortLocal
            };
        } else if (lang == Lang.VI) {
            String local = r.isCustom() ? r.name : Lang.labelIn(Lang.VI, "recipe_" + Lang.slug(r.name), r.name);
            String shortLocal = Recipes.stripMakerPrefix(local, r);
            candidates = new String[] {
                "Mô phỏng phim " + local + " (" + iso + (edited ? " · Tùy chỉnh" : "") + ")",
                "Mô phỏng phim " + local,
                "Phim " + shortLocal,
                shortLocal
            };
        } else {
            String ja = r.isCustom() ? r.name : Lang.labelIn(Lang.JA, "recipe_" + Lang.slug(r.name), r.name);
            String shortJa = Recipes.stripMakerPrefix(ja, r);
            candidates = new String[] {
                (r.group == 2 ? ja + " フィルムシミュレーションで撮影" : ja + " フィルムをシミュレート中")
                        + " (" + r.name + " · " + iso + (edited ? " · カスタム調整" : "") + ")",
                ja + " フィルムをシミュレート中 (" + iso + ")",
                ja + " フィルムをシミュレート中",
                ja + " をシミュレート中",
                shortJa + " フィルムをシミュレート",
                shortJa + " をシミュレート",
                shortJa
            };
        }
        for (int i = 0; i < candidates.length; i++) {
            if (candidates[i].length() <= maxChars) return candidates[i];
        }
        return candidates[candidates.length - 1].substring(0, maxChars);
    }

    /**
     * Stamps blank IFD0:ImageDescription and ExifIFD:UserComment inside JPEG APP1 EXIF or raw TIFF/ARW bytes.
     * Never changes array length or moves existing MakerNotes/thumbnails. Returns status text starting with
     * {@code "exif: stamped "} when bytes were modified.
     */
    static String stamp(byte[] b, Recipes.Recipe r, boolean dxSync, boolean edited, int lang) {
        if (b == null || r == null) return "exif: invalid args";
        int[] container = locateTiff(b);
        if (container == null) return "exif: no EXIF";
        int tiff = container[0];
        int tiffEnd = container[1];
        boolean fullApp1 = container[2] != 0;
        int tiffLen = tiffEnd - tiff;
        if (tiffLen < 12) return "exif: no EXIF";

        boolean le = b[tiff] == 'I';
        int ifd0 = u32(b, tiff + 4, le);
        if (ifd0 < 8 || ifd0 + 2 > tiffLen) return "exif: no EXIF";

        int eDesc = entry(b, tiff, tiffEnd, ifd0, TAG_IMAGE_DESC, le);
        int descCount = 0, descOff = -1;
        boolean descWritable = false;
        if (eDesc >= 0 && u16(b, eDesc + 2, le) == TYPE_ASCII) {
            descCount = u32(b, eDesc + 4, le);
            descOff = u32(b, eDesc + 8, le);
            if (descCount >= 16 && descOff >= 8 && (long) descOff + descCount <= tiffLen
                    && isBlank(b, tiff + descOff, descCount)) {
                descWritable = true;
            }
        }

        int eExif = entry(b, tiff, tiffEnd, ifd0, TAG_EXIF_IFD, le);
        int exifIfd = eExif >= 0 ? u32(b, eExif + 8, le) : -1;
        int eComm = exifIfd >= 8 && exifIfd + 2 <= tiffLen
                ? entry(b, tiff, tiffEnd, exifIfd, TAG_USER_COMMENT, le) : -1;
        int commCount = 0, commOff = -1;
        boolean commWritable = false;
        if (eComm >= 0 && u16(b, eComm + 2, le) == TYPE_UNDEFINED) {
            commCount = u32(b, eComm + 4, le);
            commOff = u32(b, eComm + 8, le);
            if (commCount >= 16 && commOff >= 8 && (long) commOff + commCount <= tiffLen
                    && isBlankUserComment(b, tiff + commOff, commCount)) {
                commWritable = true;
            }
        }

        if (!descWritable && !commWritable) return "exif: no blank slot";

        int slack = fullApp1 ? findApp1Slack(b, tiff, tiffLen, le, ifd0, exifIfd) : -1;
        StringBuilder done = new StringBuilder();

        if (descWritable) {
            String fullDesc = asciiDescription(r, dxSync, edited, 120);
            byte[] fullBytes = asciiBytes(fullDesc);
            if (slack > 0 && tiffLen - 4 - slack >= fullBytes.length + 1) {
                zeroFill(b, tiff + descOff, descCount);
                System.arraycopy(fullBytes, 0, b, tiff + slack, fullBytes.length);
                b[tiff + slack + fullBytes.length] = 0;
                putU32(b, eDesc + 4, fullBytes.length + 1, le);
                putU32(b, eDesc + 8, slack, le);
                slack = (slack + fullBytes.length + 2) & ~1;
                done.append("desc=\"").append(fullDesc).append('"');
            } else {
                String fitDesc = asciiDescription(r, dxSync, edited, descCount - 1);
                byte[] fitBytes = asciiBytes(fitDesc);
                zeroFill(b, tiff + descOff, descCount);
                System.arraycopy(fitBytes, 0, b, tiff + descOff, fitBytes.length);
                putU32(b, eDesc + 4, fitBytes.length + 1, le);
                done.append("desc=\"").append(fitDesc).append('"');
            }
        }

        if (commWritable) {
            String fullComm = unicodeComment(r, dxSync, edited, lang, 96);
            byte[] fullUtf16 = utf16Bytes(fullComm, le);
            int fullNeed = 8 + fullUtf16.length;
            if (slack > 0 && tiffLen - 4 - slack >= fullNeed) {
                zeroFill(b, tiff + commOff, commCount);
                writeUnicodeHeader(b, tiff + slack);
                System.arraycopy(fullUtf16, 0, b, tiff + slack + 8, fullUtf16.length);
                putU32(b, eComm + 4, fullNeed, le);
                putU32(b, eComm + 8, slack, le);
                if (done.length() > 0) done.append(' ');
                done.append("comment=\"").append(fullComm).append('"');
            } else {
                int maxChars = (commCount - 8) / 2;
                if (maxChars > 0) {
                    String fitComm = unicodeComment(r, dxSync, edited, lang, maxChars);
                    byte[] fitUtf16 = utf16Bytes(fitComm, le);
                    zeroFill(b, tiff + commOff, commCount);
                    writeUnicodeHeader(b, tiff + commOff);
                    System.arraycopy(fitUtf16, 0, b, tiff + commOff + 8, fitUtf16.length);
                    putU32(b, eComm + 4, 8 + fitUtf16.length, le);
                    if (done.length() > 0) done.append(' ');
                    done.append("comment=\"").append(fitComm).append('"');
                }
            }
        }

        return done.length() > 0 ? "exif: stamped " + done : "exif: no blank slot";
    }

    /** Stamps the first {@link #HEAD} bytes of {@code f} on disk only if blank slots were written. */
    static String stamp(File f, Recipes.Recipe r, boolean dxSync, boolean edited, int lang) {
        if (f == null || !f.isFile()) return "exif: no file";
        RandomAccessFile io = null;
        try {
            io = new RandomAccessFile(f, "rw");
            long fileLen = io.length();
            if (fileLen < 16) return "exif: no EXIF";
            byte[] head = new byte[(int) Math.min(HEAD, fileLen)];
            io.readFully(head);
            String res = stamp(head, r, dxSync, edited, lang);
            if (res.startsWith("exif: stamped ")) {
                io.seek(0);
                io.write(head);
            }
            return res;
        } catch (Exception e) {
            return "exif: " + e;
        } finally {
            if (io != null) try { io.close(); } catch (Exception ignored) {}
        }
    }

    /** Returns { tiffStart, tiffEnd, fullApp1 (1 or 0) }, or null when neither JPEG EXIF nor TIFF. */
    static int[] locateTiff(byte[] b) {
        if (b.length >= 8 && ((b[0] == 'I' && b[1] == 'I') || (b[0] == 'M' && b[1] == 'M'))) {
            boolean le = b[0] == 'I';
            if (u16(b, 2, le) == 42) return new int[] { 0, b.length, 0 };
        }
        if (b.length < 4 || (b[0] & 0xFF) != 0xFF || (b[1] & 0xFF) != 0xD8) return null;
        int p = 2;
        while (p + 4 <= b.length) {
            if ((b[p] & 0xFF) != 0xFF) return null;
            int marker = b[p + 1] & 0xFF;
            if (marker == 0xFF) { p++; continue; }
            if (marker == 0xD8 || (marker >= 0xD0 && marker <= 0xD7) || marker == 0x01) { p += 2; continue; }
            if (marker == 0xDA || marker == 0xD9) return null;
            int segLen = u16(b, p + 2, false);
            if (segLen < 2) return null;
            int fullEnd = p + 2 + segLen;
            int tiff = p + 10;
            if (marker == 0xE1 && segLen >= 2 + 6 + 8 && tiff + 8 <= b.length
                    && b[p + 4] == 'E' && b[p + 5] == 'x' && b[p + 6] == 'i'
                    && b[p + 7] == 'f' && b[p + 8] == 0 && b[p + 9] == 0) {
                boolean ii = b[tiff] == 'I' && b[tiff + 1] == 'I';
                boolean mm = b[tiff] == 'M' && b[tiff + 1] == 'M';
                if ((ii || mm) && u16(b, tiff + 2, ii) == 42) {
                    return new int[] { tiff, Math.min(b.length, fullEnd), fullEnd <= b.length ? 1 : 0 };
                }
                return null;
            }
            p = fullEnd;
        }
        return null;
    }

    /** Finds safe zero-padded slack at the tail of an APP1 segment after every IFD/value/thumbnail reference. */
    private static int findApp1Slack(byte[] b, int tiff, int tiffLen, boolean le, int ifd0, int exifIfd) {
        int[] maxRefEnd = new int[] { 8 };
        Set<Integer> visited = new HashSet<Integer>();
        if (!scanIfdChain(b, tiff, tiffLen, le, ifd0, visited, maxRefEnd)) return -1;
        if (exifIfd >= 8 && !scanIfdChain(b, tiff, tiffLen, le, exifIfd, visited, maxRefEnd)) return -1;

        int zeroStart = tiffLen;
        while (zeroStart > 0 && b[tiff + zeroStart - 1] == 0) zeroStart--;
        int slack = (Math.max(maxRefEnd[0] + 16, zeroStart + 8) + 1) & ~1;
        if (slack <= 0 || tiffLen - slack < 32) return -1;
        for (int i = slack; i < tiffLen; i++) {
            if (b[tiff + i] != 0) return -1;
        }
        return slack;
    }

    private static boolean scanIfdChain(byte[] b, int tiff, int tiffLen, boolean le, int startIfd,
                                        Set<Integer> visited, int[] maxRefEnd) {
        int ifd = startIfd;
        for (int hop = 0; hop < 8 && ifd != 0; hop++) {
            if (ifd < 8 || ifd + 2 > tiffLen || !visited.add(ifd)) return true;
            int n = u16(b, tiff + ifd, le);
            if (n > 1024 || ifd + 2 + n * 12 + 4 > tiffLen) return false;
            maxRefEnd[0] = Math.max(maxRefEnd[0], ifd + 2 + n * 12 + 4);

            int jpegOff = -1, jpegLen = -1, stripOff = -1, stripLen = -1;
            for (int i = 0; i < n; i++) {
                int e = tiff + ifd + 2 + i * 12;
                int tag = u16(b, e, le);
                int type = u16(b, e + 2, le);
                int count = u32(b, e + 4, le);
                int w = typeWidth(type);
                if (w == 0 || count < 0 || (long) count * w > tiffLen) return false;
                int valBytes = count * w;
                int valOrOff = u32(b, e + 8, le);
                if (valBytes > 4) {
                    if (valOrOff < 8 || (long) valOrOff + valBytes > tiffLen) return false;
                    maxRefEnd[0] = Math.max(maxRefEnd[0], valOrOff + valBytes);
                }
                if (tag == TAG_EXIF_IFD || tag == TAG_GPS_IFD || tag == TAG_INTEROP_IFD) {
                    if (count == 1 && valOrOff >= 8 && valOrOff + 2 <= tiffLen) {
                        if (!scanIfdChain(b, tiff, tiffLen, le, valOrOff, visited, maxRefEnd)) return false;
                    }
                } else if (tag == TAG_JPEG_OFFSET && count == 1) {
                    jpegOff = valOrOff;
                } else if (tag == TAG_JPEG_LENGTH && count == 1) {
                    jpegLen = valOrOff;
                } else if (tag == TAG_STRIP_OFFSETS) {
                    if (count != 1) return false;
                    stripOff = valOrOff;
                } else if (tag == TAG_STRIP_COUNTS) {
                    if (count != 1) return false;
                    stripLen = valOrOff;
                }
            }
            if (jpegOff > 0 && jpegLen > 0) {
                if ((long) jpegOff + jpegLen > tiffLen) return false;
                maxRefEnd[0] = Math.max(maxRefEnd[0], jpegOff + jpegLen);
            }
            if (stripOff > 0 && stripLen > 0) {
                if ((long) stripOff + stripLen > tiffLen) return false;
                maxRefEnd[0] = Math.max(maxRefEnd[0], stripOff + stripLen);
            }
            ifd = u32(b, tiff + ifd + 2 + n * 12, le);
        }
        return true;
    }

    private static int typeWidth(int type) {
        switch (type) {
            case 1: case 2: case 6: case 7: return 1;
            case 3: case 8: return 2;
            case 4: case 9: case 11: case 13: return 4;
            case 5: case 10: case 12: return 8;
            default: return 0;
        }
    }

    private static int entry(byte[] b, int tiff, int tiffEnd, int ifdRel, int tag, boolean le) {
        int ifd = tiff + ifdRel;
        if (ifdRel < 0 || ifd + 2 > tiffEnd) return -1;
        int n = u16(b, ifd, le);
        if (n > 1024) return -1;
        for (int k = 0; k < n; k++) {
            int e = ifd + 2 + 12 * k;
            if (e + 12 > tiffEnd) return -1;
            if (u16(b, e, le) == tag) return e;
        }
        return -1;
    }

    private static boolean isBlank(byte[] b, int start, int len) {
        for (int i = 0; i < len; i++) {
            int c = b[start + i] & 0xFF;
            if (c != 0x00 && c != 0x20) return false;
        }
        return true;
    }

    private static boolean isBlankUserComment(byte[] b, int start, int len) {
        if (len < 16) return false;
        boolean hdrBlank = isBlank(b, start, 8);
        boolean hdrAscii = matchesAscii(b, start, "ASCII\0\0\0");
        boolean hdrUni = matchesAscii(b, start, "UNICODE\0");
        if (!hdrBlank && !hdrAscii && !hdrUni) return false;
        return isBlank(b, start + 8, len - 8);
    }

    private static boolean matchesAscii(byte[] b, int start, String s) {
        for (int i = 0; i < s.length(); i++) {
            if ((b[start + i] & 0xFF) != (s.charAt(i) & 0xFF)) return false;
        }
        return true;
    }

    private static void zeroFill(byte[] b, int start, int len) {
        for (int i = 0; i < len; i++) b[start + i] = 0;
    }

    private static void writeUnicodeHeader(byte[] b, int at) {
        byte[] h = asciiBytes("UNICODE\0");
        System.arraycopy(h, 0, b, at, 8);
    }

    private static String sanitizeAscii(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            sb.append(ch >= 0x20 && ch <= 0x7E ? ch : '?');
        }
        return sb.toString();
    }

    private static byte[] asciiBytes(String s) {
        try { return s.getBytes("ISO-8859-1"); }
        catch (UnsupportedEncodingException e) { return new byte[0]; }
    }

    private static byte[] utf16Bytes(String s, boolean le) {
        try { return s.getBytes(le ? "UTF-16LE" : "UTF-16BE"); }
        catch (UnsupportedEncodingException e) { return new byte[0]; }
    }

    private static int u16(byte[] b, int p, boolean le) {
        int x = b[p] & 0xFF, y = b[p + 1] & 0xFF;
        return le ? x | (y << 8) : (x << 8) | y;
    }

    private static int u32(byte[] b, int p, boolean le) {
        return le
                ? (u16(b, p, true) | (u16(b, p + 2, true) << 16))
                : ((u16(b, p, false) << 16) | u16(b, p + 2, false));
    }

    private static void putU32(byte[] b, int p, int v, boolean le) {
        if (le) {
            b[p] = (byte) v;
            b[p + 1] = (byte) (v >> 8);
            b[p + 2] = (byte) (v >> 16);
            b[p + 3] = (byte) (v >> 24);
        } else {
            b[p] = (byte) (v >> 24);
            b[p + 1] = (byte) (v >> 16);
            b[p + 2] = (byte) (v >> 8);
            b[p + 3] = (byte) v;
        }
    }
}
