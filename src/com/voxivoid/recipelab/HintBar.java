package com.voxivoid.recipelab;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

/**
 * Key legend under the main panel, for the keys this body has ({@link Keys#hints}), on as many lines as it needs.
 * Caches measured height and offscreen Bitmap so repeated panel redraws incur zero path/text rasterization.
 */
public class HintBar extends View {
    public static final int RECIPE = Keys.H_RECIPE, CHIPS = Keys.H_CHIPS, EDIT = Keys.H_EDIT;

    private final Legend legend;
    private int mode = RECIPE;
    private Keys.Caps caps = Keys.Caps.UNKNOWN;
    private Typeface tf;

    private int measW = -1, measMode = -1, measLang = -1, measHeight = 0;
    private boolean measFn = false;
    private Typeface measTf;

    private Bitmap cachedBmp;
    private Canvas cachedCanvas;
    private int bmpW = -1, bmpH = -1, bmpMode = -1, bmpLang = -1;
    private boolean bmpFn = false;
    private Typeface bmpTf;

    public HintBar(Context c, AttributeSet a) {
        super(c, a);
        legend = new Legend(c.getResources().getDisplayMetrics().density);
    }

    public void setMode(int m) {
        if (mode != m) {
            mode = m;
            requestLayout();
            invalidate();
        }
    }

    /** what the key probe found; until it is set only the universal keys are named */
    public void setCaps(Keys.Caps k) {
        caps = k != null ? k : Keys.Caps.UNKNOWN;
        requestLayout();
        invalidate();
    }

    /** the display language's typeface ({@link UiFont}); the labels themselves come from {@link Keys#hints} as it draws */
    public void setTypeface(Typeface typeface) {
        tf = typeface;
        legend.setTypeface(typeface);
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        int lang = Lang.current();
        boolean hasFn = caps.hasFn();
        if (width != measW || mode != measMode || lang != measLang || hasFn != measFn || tf != measTf) {
            measW = width; measMode = mode; measLang = lang; measFn = hasFn; measTf = tf;
            measHeight = (int) Math.ceil(legend.height(legend.lines(width, Keys.hints(mode, caps))));
        }
        setMeasuredDimension(width, measHeight);
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        int lang = Lang.current();
        boolean hasFn = caps.hasFn();
        if (cachedBmp == null || w != bmpW || h != bmpH) {
            if (cachedBmp != null) cachedBmp.recycle();
            try {
                cachedBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                cachedCanvas = new Canvas(cachedBmp);
                bmpW = w; bmpH = h; bmpMode = -1;
            } catch (OutOfMemoryError oom) {
                cachedBmp = null; cachedCanvas = null;
            }
        }
        if (cachedBmp == null || cachedCanvas == null) {
            legend.drawWrapped(c, 0, 0, w, Keys.hints(mode, caps));
            return;
        }
        if (mode != bmpMode || hasFn != bmpFn || lang != bmpLang || tf != bmpTf) {
            cachedBmp.eraseColor(0);
            legend.drawWrapped(cachedCanvas, 0, 0, w, Keys.hints(mode, caps));
            bmpMode = mode; bmpFn = hasFn; bmpLang = lang; bmpTf = tf;
        }
        c.drawBitmap(cachedBmp, 0, 0, null);
    }
}
