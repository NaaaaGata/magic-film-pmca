package com.voxivoid.recipelab;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java decoder for Magic Lantern 8-bit uncompressed (BI_RGB) and RLE8 (BI_RLE8)
 * cropmark .BMP overlays using Canon/Magic Lantern VRAM palette semantics.
 *
 * No android.* imports may appear here (tools/test.sh).
 */
final class MlBmp {
    static final String SD_SUBDIR = "CROPMKS";
    static final int MAX_SD_BYTES = 1024 * 1024;
    private static final int MAX_DIM = 1920;

    private MlBmp() {}

    static final class Decoded {
        final int width;
        final int height;
        final int[] argb;

        Decoded(int width, int height, int[] argb) {
            this.width = width;
            this.height = height;
            this.argb = argb;
        }
    }

    /** Folder on the SD card where users can place custom Magic Lantern .BMP cropmarks. */
    static File cropDir(File cardRoot) {
        return cardRoot == null ? null : new File(new File(cardRoot, CardLog.DIR), SD_SUBDIR);
    }

    /** Sorted list of valid custom .BMP filenames under RECIPLAB/CROPMKS. */
    static String[] listSdCropmarks(File cardRoot) {
        File dir = cropDir(cardRoot);
        if (dir == null || !dir.isDirectory()) return new String[0];
        File[] files = dir.listFiles();
        if (files == null || files.length == 0) return new String[0];
        List<String> names = new ArrayList<String>();
        for (File f : files) {
            if (!f.isFile()) continue;
            long len = f.length();
            if (len <= 54 || len > MAX_SD_BYTES) continue;
            String n = f.getName();
            if (n.toLowerCase(Locale.US).endsWith(".bmp")) names.add(n);
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names.toArray(new String[names.size()]);
    }

    static byte[] readFile(File f) throws IOException {
        if (f == null || !f.isFile()) return null;
        long len = f.length();
        if (len <= 54 || len > MAX_SD_BYTES) return null;
        byte[] buf = new byte[(int) len];
        FileInputStream in = new FileInputStream(f);
        try {
            int off = 0;
            while (off < buf.length) {
                int r = in.read(buf, off, buf.length - off);
                if (r < 0) break;
                off += r;
            }
            return off == buf.length ? buf : null;
        } finally {
            in.close();
        }
    }

    static Decoded decode(byte[] bmp, boolean dimMatte, int maxWidth) {
        if (bmp == null || bmp.length < 54) return null;
        if (bmp[0] != 'B' || bmp[1] != 'M') return null;

        int offBits = u32(bmp, 10);
        int biSize = u32(bmp, 14);
        if (biSize < 40 || 14 + biSize > bmp.length) return null;

        int w = s32(bmp, 18);
        int rawH = s32(bmp, 22);
        int planes = u16(bmp, 26);
        int bpp = u16(bmp, 28);
        int comp = u32(bmp, 30);
        int clrUsed = u32(bmp, 46);

        int h = rawH < 0 ? -rawH : rawH;
        boolean bottomUp = rawH > 0;
        if (planes != 1 || bpp != 8 || (comp != 0 && comp != 1)) return null;
        if (w <= 0 || w > MAX_DIM || h <= 0 || h > MAX_DIM) return null;
        if ((long) w * h > (long) MAX_DIM * MAX_DIM) return null;
        if (offBits < 14 + biSize || offBits >= bmp.length) return null;

        int[] palRgb = readPalette(bmp, 14 + biSize, clrUsed);
        byte[] indices = comp == 0
                ? decodeRgb8(bmp, offBits, w, h, bottomUp)
                : decodeRle8(bmp, offBits, w, h, bottomUp);
        if (indices == null) return null;

        int total = w * h;
        int count2 = 0;
        for (int i = 0; i < total; i++) {
            if ((indices[i] & 0xff) == 2) count2++;
        }
        boolean isMatte = count2 > total / 10;

        int[] argb = new int[total];
        for (int y = 0; y < h; y++) {
            int rowOff = y * w;
            for (int x = 0; x < w; x++) {
                int idx = indices[rowOff + x] & 0xff;
                argb[rowOff + x] = mapPixel(indices, w, h, x, y, idx, isMatte, dimMatte, count2, palRgb);
            }
        }

        if (maxWidth > 0 && w > maxWidth) {
            return downsample(argb, w, h, maxWidth);
        }
        return new Decoded(w, h, argb);
    }

    private static int[] readPalette(byte[] bmp, int start, int clrUsed) {
        int[] rgb = new int[256];
        int count = clrUsed > 0 && clrUsed <= 256 ? clrUsed : 256;
        for (int i = 0; i < count; i++) {
            int p = start + i * 4;
            if (p + 3 >= bmp.length) break;
            int b = bmp[p] & 0xff;
            int g = bmp[p + 1] & 0xff;
            int r = bmp[p + 2] & 0xff;
            rgb[i] = (r << 16) | (g << 8) | b;
        }
        return rgb;
    }

    private static byte[] decodeRgb8(byte[] bmp, int offBits, int w, int h, boolean bottomUp) {
        byte[] out = new byte[w * h];
        int stride = ((w + 3) / 4) * 4;
        for (int fy = 0; fy < h; fy++) {
            int srcOff = offBits + fy * stride;
            if (srcOff >= bmp.length) break;
            int sy = bottomUp ? (h - 1 - fy) : fy;
            int dstOff = sy * w;
            int avail = Math.min(w, bmp.length - srcOff);
            System.arraycopy(bmp, srcOff, out, dstOff, avail);
        }
        return out;
    }

    private static byte[] decodeRle8(byte[] bmp, int offBits, int w, int h, boolean bottomUp) {
        byte[] out = new byte[w * h];
        int pos = offBits;
        int x = 0;
        int fy = 0;
        while (pos < bmp.length) {
            int b0 = bmp[pos++] & 0xff;
            if (pos >= bmp.length) break;
            int b1 = bmp[pos++] & 0xff;
            if (b0 > 0) {
                int sy = bottomUp ? (h - 1 - fy) : fy;
                if (sy >= 0 && sy < h) {
                    int rowOff = sy * w;
                    for (int k = 0; k < b0; k++) {
                        int px = x + k;
                        if (px >= 0 && px < w) out[rowOff + px] = (byte) b1;
                    }
                }
                x += b0;
            } else {
                if (b1 == 0) {
                    x = 0;
                    fy++;
                } else if (b1 == 1) {
                    break;
                } else if (b1 == 2) {
                    if (pos + 1 >= bmp.length) break;
                    int dx = bmp[pos++] & 0xff;
                    int dy = bmp[pos++] & 0xff;
                    x += dx;
                    fy += dy;
                } else {
                    int count = b1;
                    int sy = bottomUp ? (h - 1 - fy) : fy;
                    int rowOff = sy * w;
                    for (int k = 0; k < count && pos < bmp.length; k++) {
                        int val = bmp[pos++] & 0xff;
                        int px = x + k;
                        if (sy >= 0 && sy < h && px >= 0 && px < w) {
                            out[rowOff + px] = (byte) val;
                        }
                    }
                    x += count;
                    if ((count & 1) != 0 && pos < bmp.length) pos++;
                }
            }
        }
        return out;
    }

    private static int mapPixel(byte[] indices, int w, int h, int x, int y, int idx,
                                boolean isMatte, boolean dimMatte, int count2, int[] palRgb) {
        if (idx == 0) {
            if (!isMatte && count2 > 0 && hasOrthogonalIndex(indices, w, h, x, y, 2)) {
                return 0x88000000;
            }
            return 0x00000000;
        }
        if (idx == 2) {
            if (!isMatte) return 0xEEFFFFFF;
            if (dimMatte) return 0xB8000000;
            return nearNonIndex(indices, w, h, x, y, 2, 2) ? 0xDD38BDF8 : 0x00000000;
        }
        switch (idx) {
            case 1: return 0xEEFFFFFF;
            case 3: return 0x88000000;
            case 4: return 0xCC10141C;
            case 5: case 9: return 0xEE38BDF8;
            case 6: case 7: return 0xEE22C55E;
            case 8: return 0xEEEF4444;
            case 11: return 0xEE3B82F6;
            case 12: return 0xCCDC2626;
            case 14: return 0xEEE879F9;
            case 15: return 0xFFFACC15;
            case 19: return 0xFFF97316;
            case 20: return 0x66181818;
            case 21: case 22: return 0xCC22C55E;
            case 23: return 0xCCF97316;
            case 24: case 25: return 0xCC38BDF8;
            default:
                if (idx >= 38 && idx <= 79) {
                    int g = ((idx - 38) * 255) / 41;
                    return 0xCC000000 | (g << 16) | (g << 8) | g;
                }
                return 0xDD000000 | (palRgb[idx] & 0x00FFFFFF);
        }
    }

    private static boolean hasOrthogonalIndex(byte[] indices, int w, int h, int x, int y, int target) {
        if (x > 0 && (indices[y * w + (x - 1)] & 0xff) == target) return true;
        if (x + 1 < w && (indices[y * w + (x + 1)] & 0xff) == target) return true;
        if (y > 0 && (indices[(y - 1) * w + x] & 0xff) == target) return true;
        return y + 1 < h && (indices[(y + 1) * w + x] & 0xff) == target;
    }

    private static boolean nearNonIndex(byte[] indices, int w, int h, int x, int y, int idxVal, int radius) {
        int y0 = Math.max(0, y - radius), y1 = Math.min(h - 1, y + radius);
        int x0 = Math.max(0, x - radius), x1 = Math.min(w - 1, x + radius);
        for (int yy = y0; yy <= y1; yy++) {
            int row = yy * w;
            for (int xx = x0; xx <= x1; xx++) {
                if ((indices[row + xx] & 0xff) != idxVal) return true;
            }
        }
        return false;
    }

    private static Decoded downsample(int[] src, int sw, int sh, int dstW) {
        int dstH = Math.max(1, (int) Math.round(sh * (dstW / (double) sw)));
        int[] out = new int[dstW * dstH];
        for (int dy = 0; dy < dstH; dy++) {
            int sy0 = (dy * sh) / dstH;
            int sy1 = Math.max(sy0 + 1, ((dy + 1) * sh) / dstH);
            if (sy1 > sh) sy1 = sh;
            for (int dx = 0; dx < dstW; dx++) {
                int sx0 = (dx * sw) / dstW;
                int sx1 = Math.max(sx0 + 1, ((dx + 1) * sw) / dstW);
                if (sx1 > sw) sx1 = sw;
                int best = 0;
                int bestRank = -1;
                for (int sy = sy0; sy < sy1; sy++) {
                    int row = sy * sw;
                    for (int sx = sx0; sx < sx1; sx++) {
                        int c = src[row + sx];
                        int rank = pixelPriority(c);
                        if (rank > bestRank) {
                            bestRank = rank;
                            best = c;
                        }
                    }
                }
                out[dy * dstW + dx] = best;
            }
        }
        return new Decoded(dstW, dstH, out);
    }

    private static int pixelPriority(int c) {
        int a = (c >>> 24) & 0xff;
        if (a == 0) return 0;
        int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, b = c & 0xff;
        // Dark matte / halo has low priority relative to bright lines and colored reticles
        if (r < 24 && g < 24 && b < 24) return 1;
        // Colored lines (red/blue/cyan/yellow/green/orange) beat plain white
        int maxC = Math.max(r, Math.max(g, b));
        int minC = Math.min(r, Math.min(g, b));
        return (maxC - minC) > 32 ? 3 : 2;
    }

    private static int u16(byte[] b, int o) {
        return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8);
    }

    private static int u32(byte[] b, int o) {
        return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8)
                | ((b[o + 2] & 0xff) << 16) | ((b[o + 3] & 0xff) << 24);
    }

    private static int s32(byte[] b, int o) {
        return u32(b, o);
    }
}
