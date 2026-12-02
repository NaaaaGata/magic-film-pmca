package com.voxivoid.recipelab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.io.File;

/**
 * Magic Lantern + M-Film live-view overlay:
 * - Aspect-ratio cropmarks (letterbox dim or line) + framing grids + safe-area guides
 * - Magic Lantern top telemetry bar ([ML], PASM, quality, pipeline, AEB/INTV/ROLL, clock)
 * - SLR viewfinder EV meter needle bar + glowing red 7-segment LED counter
 * - M-Film analog rear film door (film box reminder tab, DX barcode, red 7-seg counter)
 *
 * Strictly Android API 10 compatible (no 7-arg drawRoundRect, no View.setAlpha).
 */
public class MlOsdView extends View {
    private static final int CYAN = 0xFF38BDF8, INK = 0xFF061018, GREEN = 0xFF22C55E, AMBER = 0xFFF59E0B,
            RED = 0xFFFF3B30, RED_DIM = 0x22FF3B30, BG_BAR = 0xDC080B10, BG_BACK = 0xFF08090C;

    private final float d;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG),
            dim = new Paint(), mono = new Paint(Paint.ANTI_ALIAS_FLAG), monoBold = new Paint(Paint.ANTI_ALIAS_FLAG),
            ui = new Paint(Paint.ANTI_ALIAS_FLAG), uiBold = new Paint(Paint.ANTI_ALIAS_FLAG),
            filmTitle = new Paint(Paint.ANTI_ALIAS_FLAG),
            bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG),
            seg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final String[] titleLines = new String[2];
    private Paint activeMeasurePaint;
    private final TextFit.Width paintWidth = new TextFit.Width() {
        public float of(String s, int a, int b) { return activeMeasurePaint.measureText(s, a, b); }
    };

    private int overlay = Params.OV_FULL;
    private boolean browserOpen = false;
    private boolean s1Held = false;
    private boolean inEvf = false;
    private MlConfig cfg = new MlConfig();
    private FilmRoll roll = new FilmRoll();
    private File cardRoot;
    private String sceneMode;
    private ExposureState exposure = ExposureState.UNKNOWN;
    private Recipes.Recipe recipe;
    private int[] edit;
    private boolean dirty = false, edited = false;
    private boolean intvRunning = false, aebRunning = false;
    private int intvShot = 0;
    private String clock = "";

    public MlOsdView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        stroke.setStyle(Paint.Style.STROKE);
        Typeface osdTf = MlAssets.osdFont(c);
        mono.setTypeface(osdTf);
        monoBold.setTypeface(osdTf);
        monoBold.setFakeBoldText(true);
        uiBold.setFakeBoldText(true);
        filmTitle.setTypeface(MlAssets.filmFont(c));
        filmTitle.setFakeBoldText(true);
    }

    public void setTypeface(Typeface tf) {
        ui.setTypeface(tf);
        uiBold.setTypeface(tf);
        invalidate();
    }

    public void setS1Held(boolean held) {
        if (s1Held != held) {
            s1Held = held;
            invalidate();
        }
    }

    public void setExposure(ExposureState exposure, String sceneMode, String clock) {
        this.exposure = exposure != null ? exposure : ExposureState.UNKNOWN;
        this.sceneMode = sceneMode;
        this.clock = clock != null ? clock : "";
        if (!browserOpen && (overlay != Params.OV_HIDDEN || cfg.filmCurtain(s1Held, inEvf))) {
            invalidate();
        }
    }

    public void setState(int overlay, boolean browserOpen, boolean s1Held, boolean inEvf, MlConfig cfg, FilmRoll roll,
                         File cardRoot, String sceneMode, ExposureState exposure, Recipes.Recipe recipe, int[] edit,
                         boolean dirty, boolean edited, boolean intvRunning, int intvShot, boolean aebRunning, String clock) {
        this.overlay = overlay;
        this.browserOpen = browserOpen;
        this.s1Held = s1Held;
        this.inEvf = inEvf;
        this.cfg = cfg != null ? cfg : new MlConfig();
        this.roll = roll != null ? roll : new FilmRoll();
        this.cardRoot = cardRoot;
        this.sceneMode = sceneMode;
        this.exposure = exposure != null ? exposure : ExposureState.UNKNOWN;
        this.recipe = recipe;
        this.edit = edit;
        this.dirty = dirty;
        this.edited = edited;
        this.intvRunning = intvRunning;
        this.intvShot = intvShot;
        this.aebRunning = aebRunning;
        this.clock = clock != null ? clock : "";
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (browserOpen) return;
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (cfg.filmCurtain(s1Held, inEvf)) {
            drawFilmBack(c, w, h);
            return;
        }

        // 1. Cropmarks (genuine ML .BMP overlay or vector aspect bars) & framing guides
        float cl = 0, ct = 0, cr = w, cb = h;
        Bitmap bmpCrop = MlAssets.cropmark(getContext(), cfg, cardRoot);
        if (bmpCrop != null) {
            r.set(0, 0, w, h);
            c.drawBitmap(bmpCrop, null, r, bmpPaint);
        } else {
            float aspect = MlConfig.cropAspect(cfg.crop);
            if (aspect > 0f) {
                float screenAspect = w / h;
                float cw = w, ch = h;
                if (aspect > screenAspect) ch = w / aspect;
                else cw = h * aspect;
                cl = (w - cw) / 2f;
                ct = (h - ch) / 2f;
                cr = cl + cw;
                cb = ct + ch;
                if (cfg.cropMask == MlConfig.MASK_DIM) {
                    dim.setColor(0xA6000000);
                    if (ct > 0) { c.drawRect(0, 0, w, ct, dim); c.drawRect(0, cb, w, h, dim); }
                    if (cl > 0) { c.drawRect(0, ct, cl, cb, dim); c.drawRect(cr, ct, w, cb, dim); }
                }
                stroke.setColor(cfg.cropMask == MlConfig.MASK_LINE ? 0xBB38BDF8 : 0x5538BDF8);
                stroke.setStrokeWidth(d);
                c.drawRect(cl, ct, cr, cb, stroke);
                drawCornerBrackets(c, cl, ct, cr, cb, 10 * d, CYAN, 2 * d);
            }
        }

        if (cfg.grid != MlConfig.GRID_OFF) drawGrid(c, cl, ct, cr, cb, cfg.grid);
        float safeFrac = MlConfig.safeFraction(cfg.safe);
        if (safeFrac > 0f) {
            float sw = (cr - cl) * safeFrac, sh = (cb - ct) * safeFrac;
            float sl = (cl + cr - sw) / 2f, st = (ct + cb - sh) / 2f;
            stroke.setColor(0x6638BDF8);
            stroke.setStrokeWidth(d);
            c.drawRect(sl, st, sl + sw, st + sh, stroke);
        }

        // 2. HUD per viewfinder mode (EVF Pure hides HUD; EVF Clean on Film Back uses SLR meter)
        if (cfg.hidesHudInEvf(inEvf)) return;
        boolean evfFilmSlr = inEvf && cfg.evfMode == MlConfig.EVF_CLEAN
                && (cfg.vfStyle == MlConfig.VF_FILM_PEEK || cfg.vfStyle == MlConfig.VF_FILM_PURE);
        if (cfg.vfStyle == MlConfig.VF_SLR || evfFilmSlr) {
            drawSlrFinder(c, w, h);
        } else if (cfg.vfStyle == MlConfig.VF_ML_OSD && overlay != Params.OV_HIDDEN) {
            drawMlTopBar(c, w);
        }
    }

    private void drawGrid(Canvas c, float l, float t, float rgt, float b, int grid) {
        float gw = rgt - l, gh = b - t;
        stroke.setColor(0x55FFFFFF);
        stroke.setStrokeWidth(d);
        if (grid == MlConfig.GRID_THIRDS || grid == MlConfig.GRID_THIRDS_CROSS) {
            c.drawLine(l + gw / 3f, t, l + gw / 3f, b, stroke);
            c.drawLine(l + 2f * gw / 3f, t, l + 2f * gw / 3f, b, stroke);
            c.drawLine(l, t + gh / 3f, rgt, t + gh / 3f, stroke);
            c.drawLine(l, t + 2f * gh / 3f, rgt, t + 2f * gh / 3f, stroke);
        } else if (grid == MlConfig.GRID_PHI) {
            float p1 = 0.382f, p2 = 0.618f;
            c.drawLine(l + gw * p1, t, l + gw * p1, b, stroke);
            c.drawLine(l + gw * p2, t, l + gw * p2, b, stroke);
            c.drawLine(l, t + gh * p1, rgt, t + gh * p1, stroke);
            c.drawLine(l, t + gh * p2, rgt, t + gh * p2, stroke);
        }
        if (grid == MlConfig.GRID_CROSS || grid == MlConfig.GRID_THIRDS_CROSS) {
            float cx = (l + rgt) / 2f, cy = (t + b) / 2f, arm = 10 * d;
            stroke.setColor(0xAA38BDF8);
            c.drawLine(cx - arm, cy, cx + arm, cy, stroke);
            c.drawLine(cx, cy - arm, cx, cy + arm, stroke);
            c.drawCircle(cx, cy, 4 * d, stroke);
        }
    }

    private void drawCornerBrackets(Canvas c, float l, float t, float rgt, float b, float len, int col, float sw) {
        stroke.setColor(col);
        stroke.setStrokeWidth(sw);
        c.drawLine(l, t, l + len, t, stroke); c.drawLine(l, t, l, t + len, stroke);
        c.drawLine(rgt, t, rgt - len, t, stroke); c.drawLine(rgt, t, rgt, t + len, stroke);
        c.drawLine(l, b, l + len, b, stroke); c.drawLine(l, b, l, b - len, stroke);
        c.drawLine(rgt, b, rgt - len, b, stroke); c.drawLine(rgt, b, rgt, b - len, stroke);
    }

    private void drawMlTopBar(Canvas c, float w) {
        float barH = 22 * d, pad = 8 * d;
        fill.setColor(BG_BAR);
        c.drawRect(0, 0, w, barH, fill);
        stroke.setColor(0x6638BDF8);
        stroke.setStrokeWidth(d);
        c.drawLine(0, barH, w, barH, stroke);

        // Magic Lantern logo + [ML] chip
        float lx = pad;
        Bitmap logo = MlAssets.logo(getContext());
        if (logo != null && logo.getHeight() > 0) {
            float lh = 14 * d, lw = lh * logo.getWidth() / (float) logo.getHeight();
            r.set(lx, (barH - lh) / 2f, lx + lw, (barH + lh) / 2f);
            c.drawBitmap(logo, null, r, bmpPaint);
            lx += lw + 4 * d;
        }
        monoBold.setTextSize(9.5f * d);
        float mlW = monoBold.measureText("ML") + 8 * d;
        r.set(lx, 3.5f * d, lx + mlW, barH - 3.5f * d);
        fill.setColor(CYAN);
        c.drawRoundRect(r, 2 * d, 2 * d, fill);
        monoBold.setColor(INK);
        float base = barH / 2f - (monoBold.ascent() + monoBold.descent()) / 2f;
        c.drawText("ML", lx + 4 * d, base, monoBold);

        // Left readout: PASM · SHUTTER · APERTURE · ISO · QUALITY · PIPELINE
        ExposureState exp = exposure != null ? exposure : ExposureState.UNKNOWN;
        if (exp.sceneMode == null && sceneMode != null) {
            exp = new ExposureState(sceneMode, exp.shutterN, exp.shutterD, exp.aperture, exp.iso);
        }
        String qual = edit != null && edit.length > Params.R_QUAL ? Params.Q_LABEL[edit[Params.R_QUAL]] : "JPG";
        String leftInfo = exp.osdSummary(roll.dxIsoSync(), FilmRoll.nominalIso(recipe))
                + "  " + qual + "  " + MlConfig.pipelineCode(edit);
        mono.setTextSize(9.5f * d);
        mono.setColor(0xDDFFFFFF);
        lx += mlW + 7 * d;

        // Right-aligned badges & clock
        float rx = w - pad;
        if (!clock.isEmpty()) {
            mono.setColor(0x99FFFFFF);
            float cw = mono.measureText(clock);
            c.drawText(clock, rx - cw, base, mono);
            rx -= cw + 6 * d;
        }
        String rollBadge = roll.statusBadge();
        if (rollBadge != null) {
            int col = roll.finished() ? RED : (roll.shot() > 0 ? GREEN : AMBER);
            rx = drawBadge(c, rollBadge, rx, barH, col, 0xFFFFFFFF) - 5 * d;
        }
        if (intvRunning) {
            int lim = cfg.intvFrames();
            String ib = "INTV " + intvShot + (lim > 0 ? "/" + lim : "");
            rx = drawBadge(c, ib, rx, barH, RED, 0xFFFFFFFF) - 5 * d;
        }
        if (aebRunning || cfg.aeb != MlConfig.AEB_OFF) {
            String ab = aebRunning ? "AEB RUN" : MlConfig.aebBadge(cfg.aeb);
            if (ab != null) rx = drawBadge(c, ab, rx, barH, AMBER, INK) - 5 * d;
        }

        // Draw left readout clipped cleanly before right badges
        float avail = rx - lx - 4 * d;
        if (avail > 20 * d) {
            String shown = ellipsizeMono(leftInfo, avail);
            mono.setColor(0xEEFFFFFF);
            c.drawText(shown, lx, base, mono);
        }
    }

    private float drawBadge(Canvas c, String text, float right, float barH, int bgCol, int fgCol) {
        monoBold.setTextSize(8.5f * d);
        float tw = monoBold.measureText(text) + 8 * d, left = right - tw;
        r.set(left, 3.5f * d, right, barH - 3.5f * d);
        fill.setColor(bgCol);
        c.drawRoundRect(r, 2 * d, 2 * d, fill);
        monoBold.setColor(fgCol);
        float base = barH / 2f - (monoBold.ascent() + monoBold.descent()) / 2f;
        c.drawText(text, left + 4 * d, base, monoBold);
        return left;
    }

    private void drawSlrFinder(Canvas c, float w, float h) {
        // Optical viewfinder framing ticks + center AF reticle
        float insetX = 16 * d, insetY = 28 * d;
        drawCornerBrackets(c, insetX, insetY, w - insetX, h - insetY, 14 * d, 0x66FFFFFF, 1.2f * d);
        float cx = w / 2f, cy = h / 2f;
        stroke.setColor(0x55FFFFFF);
        stroke.setStrokeWidth(d);
        r.set(cx - 14 * d, cy - 10 * d, cx + 14 * d, cy + 10 * d);
        c.drawRect(r, stroke);

        if (overlay == Params.OV_HIDDEN) return;
        // Dock SLR meter bar at top when bottom panel is up (and not hidden in EVF), else at bottom
        boolean topDock = Params.panelUp(overlay) && !cfg.hidesPanelInEvf(inEvf);
        float barH = 26 * d;
        float top = topDock ? 0 : h - barH;
        fill.setColor(0xDE040609);
        c.drawRect(0, top, w, top + barH, fill);
        stroke.setColor(0x4438BDF8);
        stroke.setStrokeWidth(d);
        c.drawLine(0, topDock ? barH : top, w, topDock ? barH : top, stroke);

        // Left: mode + shutter + aperture + ISO
        ExposureState exp = exposure != null ? exposure : ExposureState.UNKNOWN;
        if (exp.sceneMode == null && sceneMode != null) {
            exp = new ExposureState(sceneMode, exp.shutterN, exp.shutterD, exp.aperture, exp.iso);
        }
        monoBold.setTextSize(9.5f * d);
        monoBold.setColor(GREEN);
        float base = top + barH / 2f - (monoBold.ascent() + monoBold.descent()) / 2f;
        String left = exp.osdSummary(roll.dxIsoSync(), FilmRoll.nominalIso(recipe));
        float leftW = monoBold.measureText(left);
        c.drawText(left, 10 * d, base, monoBold);

        // Right: status LED dot + red 7-segment counter
        float segW = 24 * d, segH = 16 * d;
        float sx = w - 10 * d - segW, sy = top + (barH - segH) / 2f;
        fill.setColor(0xFF020304);
        r.set(sx - 4 * d, sy - 2 * d, w - 6 * d, sy + segH + 2 * d);
        c.drawRoundRect(r, 2 * d, 2 * d, fill);
        drawSevenSegPair(c, roll.enabled() ? roll.sevenSegText() : (intvRunning ? pad2(intvShot) : "--"),
                sx, sy, segW, segH, RED);

        fill.setColor(dirty ? AMBER : GREEN);
        c.drawCircle(sx - 12 * d, top + barH / 2f, 3 * d, fill);

        // Center: SLR analog EV meter needle (-2 .. 0 .. +2) positioned inside free space
        float minMx = 10 * d + leftW + 10 * d;
        float maxRight = sx - 22 * d;
        float availW = maxRight - minMx;
        if (availW >= 72 * d) {
            float meterW = Math.min(160 * d, availW);
            float mx = minMx + (availW - meterW) / 2f, my = top + barH / 2f;
            int ev = edit != null && edit.length > Params.R_EV ? edit[Params.R_EV] : 0; // -15..+15 thirds
            drawEvMeter(c, mx, my, meterW, ev);
        }
    }

    private void drawEvMeter(Canvas c, float x, float cy, float width, int evThirds) {
        stroke.setColor(0x66FFFFFF);
        stroke.setStrokeWidth(d);
        c.drawLine(x, cy + 4 * d, x + width, cy + 4 * d, stroke);
        mono.setTextSize(7.5f * d);
        mono.setColor(0xAAFFFFFF);
        for (int i = -6; i <= 6; i++) {
            float tx = x + width * (i + 6) / 12f;
            float th = (i % 3 == 0) ? 5 * d : 2.5f * d;
            c.drawLine(tx, cy + 4 * d - th, tx, cy + 4 * d, stroke);
            if (i % 3 == 0) {
                String lbl = i == 0 ? "0" : (i > 0 ? "+" + (i / 3) : String.valueOf(i / 3));
                c.drawText(lbl, tx - mono.measureText(lbl) / 2f, cy - 3 * d, mono);
            }
        }
        int clamped = Math.max(-6, Math.min(6, evThirds));
        float nx = x + width * (clamped + 6) / 12f;
        fill.setColor(evThirds == 0 ? GREEN : AMBER);
        c.drawRect(nx - 1.5f * d, cy - 2 * d, nx + 1.5f * d, cy + 7 * d, fill);
    }

    private void drawFilmBack(Canvas c, float w, float h) {
        fill.setColor(BG_BACK);
        c.drawRect(0, 0, w, h, fill);

        float pad = 12 * d;
        // Subtle machined backplate border
        stroke.setColor(0x22FFFFFF);
        stroke.setStrokeWidth(d);
        r.set(pad, pad, w - pad, h - pad);
        c.drawRoundRect(r, 4 * d, 4 * d, stroke);

        // Top header strip with subtle Magic Lantern logo
        float hx = pad + 10 * d;
        Bitmap logo = MlAssets.logo(getContext());
        if (logo != null && logo.getHeight() > 0) {
            float lh = 12 * d, lw = lh * logo.getWidth() / (float) logo.getHeight();
            r.set(hx, pad + 6 * d, hx + lw, pad + 6 * d + lh);
            bmpPaint.setAlpha(180);
            c.drawBitmap(logo, null, r, bmpPaint);
            bmpPaint.setAlpha(255);
            hx += lw + 6 * d;
        }
        monoBold.setTextSize(9 * d);
        monoBold.setColor(0x66FFFFFF);
        String header = cfg.vfStyle == MlConfig.VF_FILM_PEEK ? "M-FILM BACK  ·  S1 PEEK" : "M-FILM BACK  ·  PURE";
        c.drawText(header, hx, pad + 15 * d, monoBold);
        if (!clock.isEmpty()) {
            mono.setTextSize(9 * d);
            mono.setColor(0x66FFFFFF);
            c.drawText(clock, w - pad - 10 * d - mono.measureText(clock), pad + 15 * d, mono);
        }

        // Left: Film box reminder window (full-width header + title + centered 35mm box art below)
        float cardL = pad + 10 * d;
        float cardT = pad + 25 * d;
        float gap = 10 * d;
        float cardW = (w - 2 * pad - 20 * d - gap) * 0.63f;
        float cardH = h - 2 * pad - 54 * d;
        r.set(cardL, cardT, cardL + cardW, cardT + cardH);
        fill.setColor(0xFF11151D);
        c.drawRoundRect(r, 4 * d, 4 * d, fill);
        stroke.setColor(0x33FFFFFF);
        stroke.setStrokeWidth(d);
        c.drawRoundRect(r, 4 * d, 4 * d, stroke);

        int accent = recipe != null ? FilmRoll.stockAccent(recipe.group) : CYAN;
        r.set(cardL, cardT, cardL + cardW, cardT + 5 * d);
        fill.setColor(accent);
        c.drawRoundRect(r, 2 * d, 2 * d, fill);

        float tx = cardL + 10 * d;
        float textW = cardW - 20 * d;

        // Row 1: Maker header on left, ISO / DX pill on right
        filmTitle.setTextSize(11 * d);
        filmTitle.setColor(accent);
        c.drawText(FilmRoll.brandCode(recipe), tx, cardT + 17 * d, filmTitle);

        String isoTag = (roll.dxIsoSync() ? "DX " : "ISO ") + FilmRoll.nominalIso(recipe);
        monoBold.setTextSize(8.5f * d);
        float pillW = monoBold.measureText(isoTag) + 8 * d;
        float pillR = cardL + cardW - 10 * d;
        r.set(pillR - pillW, cardT + 7.5f * d, pillR, cardT + 19.5f * d);
        fill.setColor(roll.dxIsoSync() ? AMBER : 0x26FFFFFF);
        c.drawRoundRect(r, 2 * d, 2 * d, fill);
        monoBold.setColor(roll.dxIsoSync() ? INK : 0xDDFFFFFF);
        c.drawText(isoTag, r.left + 4 * d, r.centerY() - (monoBold.ascent() + monoBold.descent()) / 2f, monoBold);

        // Row 2: Full-width film model name (without redundant maker prefix)
        String stockName = recipe != null ? Recipes.stockDisplayName(recipe) : "NO FILM";
        boolean ascii = isAscii(stockName);
        Paint namePaint = ascii ? filmTitle : uiBold;
        namePaint.setColor(0xFFFFFFFF);
        activeMeasurePaint = namePaint;
        float max1 = (ascii ? 22f : 17f) * d, min1 = (ascii ? 15.5f : 13f) * d;
        namePaint.setTextSize(max1);
        float mw = namePaint.measureText(stockName);
        float subTop;
        if (mw <= textW) {
            c.drawText(stockName, tx, cardT + 38 * d, namePaint);
            subTop = cardT + 51 * d;
        } else if (mw * (min1 / max1) <= textW) {
            namePaint.setTextSize(max1 * textW / mw);
            c.drawText(stockName, tx, cardT + 37 * d, namePaint);
            subTop = cardT + 50 * d;
        } else {
            float sz2 = (ascii ? 18f : 14.5f) * d;
            float min2 = (ascii ? 12.5f : 11f) * d;
            int lines = 1;
            while (sz2 >= min2) {
                namePaint.setTextSize(sz2);
                lines = TextFit.wrap(stockName, paintWidth, textW, titleLines, 2);
                if (lines <= 1 || !titleLines[lines - 1].endsWith(TextFit.ELLIPSIS)) break;
                sz2 -= 1f * d;
            }
            float lineStep = sz2 * 1.12f;
            float y0 = cardT + 20 * d + sz2 * 0.88f;
            for (int i = 0; i < lines; i++) {
                c.drawText(titleLines[i], tx, y0 + i * lineStep, namePaint);
            }
            subTop = y0 + (lines - 1) * lineStep + 12 * d;
        }

        // Row 3: Canonical English model name or recipe summary
        String sub = recipe != null ? Recipes.stockOriginalName(recipe) : null;
        if (sub == null && recipe != null) sub = recipe.summary();
        float artZoneTop = subTop - 6 * d;
        if (sub != null) {
            ui.setTextSize(10f * d);
            ui.setColor(0x99FFFFFF);
            float sw = ui.measureText(sub);
            if (sw > textW) ui.setTextSize(Math.max(8f * d, 10f * d * textW / sw));
            activeMeasurePaint = ui;
            c.drawText(TextFit.ellipsize(sub, paintWidth, textW), tx, subTop, ui);
            artZoneTop = subTop + 5 * d;
        }

        // Row 4: Centered 35mm box + canister artwork in lower pocket window
        float barcodeH = 12 * d, barcodeY = cardT + cardH - barcodeH - 7 * d;
        float artZoneBot = barcodeY - 5 * d;
        Bitmap art = MlAssets.filmArt(getContext(), recipe, cardRoot);
        if (art != null && art.getWidth() > 0 && art.getHeight() > 0 && artZoneBot - artZoneTop >= 28 * d) {
            float availW = cardW - 20 * d, availH = artZoneBot - artZoneTop;
            float sc = Math.min(availW / art.getWidth(), availH / art.getHeight());
            float aw = art.getWidth() * sc, ah = art.getHeight() * sc;
            float ax = cardL + (cardW - aw) / 2f, ay = artZoneTop + (availH - ah) / 2f;
            r.set(ax, ay, ax + aw, ay + ah);
            c.drawBitmap(art, null, r, bmpPaint);
        }

        // Row 5: DX barcode along bottom of film tab
        drawDxBarcode(c, tx, barcodeY, textW, barcodeH, recipe != null ? recipe.group + 1 : 1);

        // Right: Recessed 7-segment LED frame counter module
        float modL = cardL + cardW + gap;
        float modW = w - pad - 10 * d - modL;
        r.set(modL, cardT, modL + modW, cardT + cardH);
        fill.setColor(0xFF0C0F14);
        c.drawRoundRect(r, 4 * d, 4 * d, fill);
        stroke.setColor(0x33FFFFFF);
        c.drawRoundRect(r, 4 * d, 4 * d, stroke);

        float ledH = 52 * d, ledW = Math.min(modW - 24 * d, 74 * d);
        float ledL = modL + (modW - ledW) / 2f, ledT = cardT + 12 * d;
        r.set(modL + 10 * d, ledT - 6 * d, modL + modW - 10 * d, ledT + ledH + 6 * d);
        fill.setColor(0xFF030406);
        c.drawRoundRect(r, 3 * d, 3 * d, fill);
        drawSevenSegPair(c, roll.sevenSegText(), ledL, ledT, ledW, ledH, RED);

        float infoY = ledT + ledH + 16 * d;
        monoBold.setTextSize(9.5f * d);
        monoBold.setColor(roll.finished() ? RED : 0xCCFFFFFF);
        String rollTxt = roll.enabled() ? roll.statusBadge() : "ROLL OFF";
        c.drawText(rollTxt, modL + (modW - monoBold.measureText(rollTxt)) / 2f, infoY, monoBold);

        // Live exposure readout (Mode · Shutter · Aperture)
        ExposureState exp = exposure != null ? exposure : ExposureState.UNKNOWN;
        if (exp.sceneMode == null && sceneMode != null) {
            exp = new ExposureState(sceneMode, exp.shutterN, exp.shutterD, exp.aperture, exp.iso);
        }
        infoY += 13 * d;
        monoBold.setTextSize(9.5f * d);
        monoBold.setColor(CYAN);
        String expoTxt = ExposureState.modeCode(exp.sceneMode) + " · " + exp.shutterText() + " · " + exp.apertureText();
        c.drawText(ellipsizeMono(expoTxt, modW - 12 * d), modL + Math.max(6 * d, (modW - monoBold.measureText(expoTxt)) / 2f), infoY, monoBold);

        // ISO / DX sync badge
        infoY += 13 * d;
        monoBold.setTextSize(9f * d);
        monoBold.setColor(roll.dxIsoSync() ? AMBER : 0xCCFFFFFF);
        String dxTxt = ExposureState.formatIso(exp.iso, roll.dxIsoSync(), FilmRoll.nominalIso(recipe))
                + (roll.dxIsoSync() ? " · SYNC" : "");
        c.drawText(dxTxt, modL + (modW - monoBold.measureText(dxTxt)) / 2f, infoY, monoBold);

        // Active / Preview LED + EV + Quality
        infoY += 13 * d;
        String stateTxt = dirty ? "PREVIEW" : (edited ? "EDITED" : "ACTIVE");
        fill.setColor(dirty ? AMBER : (edited ? CYAN : GREEN));
        float stW = monoBold.measureText(stateTxt);
        float sx = modL + (modW - stW - 10 * d) / 2f;
        c.drawCircle(sx + 3 * d, infoY - 3 * d, 3 * d, fill);
        monoBold.setColor(0xDDFFFFFF);
        c.drawText(stateTxt, sx + 10 * d, infoY, monoBold);

        if (edit != null && edit.length > Params.R_QUAL) {
            infoY += 13 * d;
            mono.setTextSize(9f * d);
            mono.setColor(0x88FFFFFF);
            String eq = "EV " + Recipes.evLabel(edit[Params.R_EV]) + "  ·  " + Params.Q_LABEL[edit[Params.R_QUAL]];
            c.drawText(eq, modL + (modW - mono.measureText(eq)) / 2f, infoY, mono);
        }

        String aebTxt = aebRunning ? "AEB RUN" : MlConfig.aebBadge(cfg.aeb);
        if (aebTxt != null) {
            infoY += 13 * d;
            monoBold.setTextSize(9f * d);
            monoBold.setColor(AMBER);
            c.drawText(aebTxt, modL + (modW - monoBold.measureText(aebTxt)) / 2f, infoY, monoBold);
        }

        // Bottom hint line
        float hintMaxW = w - 2 * pad - 20 * d;
        float hintSize = 9.5f * d;
        ui.setTextSize(hintSize);
        ui.setColor(0x77FFFFFF);
        String hint = Lang.t(cfg.vfStyle == MlConfig.VF_FILM_PEEK ? "ml_back_hint_peek" : "ml_back_hint_pure");
        float hw = ui.measureText(hint);
        if (hw > hintMaxW) ui.setTextSize(Math.max(7.5f * d, hintSize * hintMaxW / hw));
        c.drawText(hint, pad + 10 * d, h - pad - 10 * d, ui);
    }

    private void drawDxBarcode(Canvas c, float x, float y, float w, float h, int seed) {
        fill.setColor(0xFF1A202C);
        c.drawRect(x, y, x + w, y + h, fill);
        int cols = 12;
        float cw = w / cols;
        for (int i = 0; i < cols; i++) {
            boolean lit = i == 0 || i == cols - 1 || (((seed * 7 + i * 5) & 3) != 0);
            fill.setColor(lit ? 0xCCCFD8DC : 0xFF0A0C10);
            c.drawRect(x + i * cw + d, y + 2 * d, x + (i + 1) * cw - d, y + h - 2 * d, fill);
        }
    }

    // 7-segment bitmask: a=1, b=2, c=4, d=8, e=16, f=32, g=64
    private static int segMask(char ch) {
        switch (ch) {
            case '0': return 1 | 2 | 4 | 8 | 16 | 32;
            case '1': return 2 | 4;
            case '2': return 1 | 2 | 64 | 16 | 8;
            case '3': return 1 | 2 | 64 | 4 | 8;
            case '4': return 32 | 64 | 2 | 4;
            case '5': case 'S': return 1 | 32 | 64 | 4 | 8;
            case '6': return 1 | 32 | 64 | 16 | 4 | 8;
            case '7': return 1 | 2 | 4;
            case '8': return 1 | 2 | 4 | 8 | 16 | 32 | 64;
            case '9': return 1 | 2 | 32 | 64 | 4 | 8;
            case 'E': return 1 | 32 | 64 | 16 | 8;
            case 'n': return 16 | 64 | 4;
            case '-': return 64;
            default: return 0;
        }
    }

    private void drawSevenSegPair(Canvas c, String twoChars, float x, float y, float w, float h, int onColor) {
        float gap = Math.max(3 * d, w * 0.14f);
        float dw = (w - gap) / 2f;
        char c0 = twoChars.length() >= 1 ? twoChars.charAt(0) : ' ';
        char c1 = twoChars.length() >= 2 ? twoChars.charAt(1) : ' ';
        drawSevenSegDigit(c, c0, x, y, dw, h, onColor);
        drawSevenSegDigit(c, c1, x + dw + gap, y, dw, h, onColor);
    }

    private void drawSevenSegDigit(Canvas c, char ch, float x, float y, float w, float h, int onColor) {
        int mask = segMask(ch);
        float t = Math.max(1.8f * d, Math.min(w, h) * 0.15f);
        float halfH = h / 2f;
        drawSegBar(c, x + t, y, w - 2 * t, t, (mask & 1) != 0 ? onColor : RED_DIM);                  // a
        drawSegBar(c, x + w - t, y + t * 0.6f, t, halfH - t * 0.9f, (mask & 2) != 0 ? onColor : RED_DIM); // b
        drawSegBar(c, x + w - t, y + halfH + t * 0.3f, t, halfH - t * 0.9f, (mask & 4) != 0 ? onColor : RED_DIM); // c
        drawSegBar(c, x + t, y + h - t, w - 2 * t, t, (mask & 8) != 0 ? onColor : RED_DIM);          // d
        drawSegBar(c, x, y + halfH + t * 0.3f, t, halfH - t * 0.9f, (mask & 16) != 0 ? onColor : RED_DIM); // e
        drawSegBar(c, x, y + t * 0.6f, t, halfH - t * 0.9f, (mask & 32) != 0 ? onColor : RED_DIM);   // f
        drawSegBar(c, x + t, y + halfH - t / 2f, w - 2 * t, t, (mask & 64) != 0 ? onColor : RED_DIM); // g
    }

    private void drawSegBar(Canvas c, float x, float y, float w, float h, int color) {
        if (w <= 0 || h <= 0) return;
        seg.setColor(color);
        r.set(x, y, x + w, y + h);
        c.drawRoundRect(r, d, d, seg);
    }

    private String ellipsizeMono(String s, float maxW) {
        if (mono.measureText(s) <= maxW) return s;
        return TextFit.ellipsize(s, new TextFit.Width() {
            public float of(String str, int a, int b) { return mono.measureText(str, a, b); }
        }, maxW);
    }

    private static boolean isAscii(String s) {
        if (s == null) return true;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= 0x80) return false;
        return true;
    }

    private static String pad2(int n) { return n < 10 ? "0" + n : String.valueOf(n % 100); }
}
