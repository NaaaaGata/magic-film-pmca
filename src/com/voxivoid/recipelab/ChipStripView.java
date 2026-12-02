package com.voxivoid.recipelab;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.util.Arrays;

/**
 * Single-View Canvas replacement for the 98-view HorizontalScrollView/TextView chip strip.
 * Zero allocations in onDraw and deterministic horizontal scroll positioning on Android 2.3.7.
 */
public class ChipStripView extends View {
    private static final int BG_NORMAL = 0x26FFFFFF, ACCENT = 0xFF38BDF8, INK = 0xFF061018, WHITE = 0xFFFFFFFF, DIM = 0x99FFFFFF;

    private final float d;
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG), strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG),
            sepPaint = new Paint(), lblPaint = new Paint(Paint.ANTI_ALIAS_FLAG),
            valUiPaint = new Paint(Paint.ANTI_ALIAS_FLAG), valOsdPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    private final boolean[] vis = new boolean[Params.N];
    private final boolean[] sep = new boolean[Params.N];
    private final boolean[] dirty = new boolean[Params.N];
    private final boolean[] ascii = new boolean[Params.N];
    private final String[] labels = new String[Params.N];
    private final String[] vals = new String[Params.N];
    private final float[] chipX = new float[Params.N];
    private final float[] chipW = new float[Params.N];
    private final float[] sepX = new float[Params.N];

    private final int[] lastCur = new int[Params.N];
    private final int[] lastEdit = new int[Params.N];
    private boolean hasState = false;
    private int lastStoredSub = -1, lastRow = 0, lastLang = -1;
    private boolean lastFocus = false, lastOnActions = false;

    private int selectedRow = 0;
    private boolean focused = false, onActions = false;
    private float totalW = 0f, scrollX = 0f;
    private int lastWidth = -1;
    private boolean layoutDirty = true;

    public ChipStripView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(1.5f * d);
        strokePaint.setColor(ACCENT);
        sepPaint.setColor(DIM);

        lblPaint.setTextSize(9f * d);
        valUiPaint.setTextSize(13f * d);
        valUiPaint.setFakeBoldText(true);
        valOsdPaint.setTextSize(13f * d);
        valOsdPaint.setFakeBoldText(true);
        valOsdPaint.setTypeface(MlAssets.osdFont(c));
    }

    public void setTypeface(Typeface tf) {
        lblPaint.setTypeface(tf);
        valUiPaint.setTypeface(tf);
        layoutDirty = true;
        requestLayout();
        invalidate();
    }

    public void set(int[] cur, int[] edit, int storedSub, int row, boolean focus, boolean actionsActive) {
        int lang = Lang.current();
        if (hasState && row == lastRow && focus == lastFocus && actionsActive == lastOnActions
                && storedSub == lastStoredSub && lang == lastLang
                && Arrays.equals(edit, lastEdit) && Arrays.equals(cur, lastCur)) {
            return;
        }
        System.arraycopy(cur, 0, lastCur, 0, Params.N);
        System.arraycopy(edit, 0, lastEdit, 0, Params.N);
        lastStoredSub = storedSub;
        lastRow = row;
        lastFocus = focus;
        lastOnActions = actionsActive;
        lastLang = lang;
        hasState = true;

        selectedRow = row;
        focused = focus;
        onActions = actionsActive;

        for (int idx = 0; idx < Params.ORDER.length; idx++) {
            int i = Params.ORDER[idx];
            vis[i] = Params.rowVisible(i, edit);
            if (!vis[i]) {
                sep[i] = false;
                continue;
            }
            sep[i] = Params.separatorBefore(i, edit);
            dirty[i] = Params.rowDirty(i, cur, edit, i == Params.R_SUB ? storedSub : 0);
            labels[i] = Params.rowName(i);
            String v = Params.fmt(i, edit[i], edit);
            vals[i] = v;
            ascii[i] = isAscii(v);
        }
        layoutDirty = true;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        float lblH = -lblPaint.ascent() + lblPaint.descent();
        float valH = -valUiPaint.ascent() + valUiPaint.descent();
        int h = Math.max((int) (35 * d + 0.5f), (int) Math.ceil(lblH + valH + 8 * d));
        setMeasuredDimension(w, h);
    }

    private void ensureLayout(int viewW) {
        if (!layoutDirty && viewW == lastWidth) return;
        lastWidth = viewW;
        layoutDirty = false;

        float padH = 8 * d, gap = 5 * d, sepW = Math.max(1f, d);
        float x = 0f;
        for (int idx = 0; idx < Params.ORDER.length; idx++) {
            int i = Params.ORDER[idx];
            if (!vis[i]) continue;
            if (sep[i]) {
                sepX[i] = x;
                x += sepW + gap;
            }
            String lbl = labels[i] != null ? labels[i] : "";
            String val = vals[i] != null ? vals[i] : "";
            Paint vp = ascii[i] ? valOsdPaint : valUiPaint;
            float cw = Math.max(lblPaint.measureText(lbl), vp.measureText(val)) + 2 * padH;
            chipX[i] = x;
            chipW[i] = cw;
            x += cw + gap;
        }
        totalW = x > gap ? x - gap : 0f;

        if (viewW <= 0 || totalW <= viewW || selectedRow == 0) {
            scrollX = 0f;
        } else if (selectedRow > 0 && selectedRow < Params.N && vis[selectedRow]) {
            float l = chipX[selectedRow] - padH;
            float rgt = chipX[selectedRow] + chipW[selectedRow] + padH;
            if (l < scrollX) scrollX = l;
            else if (rgt > scrollX + viewW) scrollX = rgt - viewW;
            float maxScroll = Math.max(0f, totalW - viewW);
            if (scrollX < 0f) scrollX = 0f;
            else if (scrollX > maxScroll) scrollX = maxScroll;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0 || !hasState) return;
        ensureLayout(w);

        float rad = 3 * d;
        float padT = 3 * d, padH = 8 * d;
        float lblBase = padT - lblPaint.ascent();
        float valBase = h - 4 * d - valUiPaint.descent();
        float sx = scrollX;

        for (int idx = 0; idx < Params.ORDER.length; idx++) {
            int i = Params.ORDER[idx];
            if (!vis[i]) continue;
            if (sep[i]) {
                float sl = sepX[i] - sx;
                if (sl >= -2 * d && sl <= w) {
                    c.drawRect(sl, 4 * d, sl + Math.max(1f, d), h - 4 * d, sepPaint);
                }
            }
            float l = chipX[i] - sx, cw = chipW[i], rgt = l + cw;
            if (rgt < 0f || l > w) continue;

            boolean sel = i == selectedRow && !onActions;
            boolean foc = sel && focused;
            boolean ch = dirty[i];

            r.set(l, 0, rgt, h);
            bgPaint.setColor(foc ? ACCENT : BG_NORMAL);
            c.drawRoundRect(r, rad, rad, bgPaint);
            if (sel && !foc) {
                r.set(l + 0.75f * d, 0.75f * d, rgt - 0.75f * d, h - 0.75f * d);
                c.drawRoundRect(r, rad, rad, strokePaint);
            }

            lblPaint.setColor(foc ? INK : sel ? ACCENT : DIM);
            if (labels[i] != null) c.drawText(labels[i], l + padH, lblBase, lblPaint);

            Paint vp = ascii[i] ? valOsdPaint : valUiPaint;
            vp.setColor(foc ? INK : ch ? ACCENT : WHITE);
            if (vals[i] != null) {
                float vw = vp.measureText(vals[i]);
                c.drawText(vals[i], l + (cw - vw) * 0.5f, valBase, vp);
            }
        }
    }

    private static boolean isAscii(String s) {
        if (s == null) return true;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= 0x80) return false;
        return true;
    }
}
