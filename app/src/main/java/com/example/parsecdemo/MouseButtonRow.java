package com.example.parsecdemo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Compact bottom mouse-button strip shown in touchpad mode. Three buttons:
 *   • Left   — press-and-hold then drag with another finger = click+drag
 *   • Middle — press-and-hold to engage scroll mode; vertical drag scrolls
 *   • Right  — press-and-hold for right click+drag (or quick tap for right click)
 *
 * The leading drag handle (six-dot grip) lets the user pick the row up and
 * place it anywhere on the screen. Position is persisted via {@link Settings}.
 */
public final class MouseButtonRow extends LinearLayout {

    public interface ButtonListener {
        /** Mouse button press/release. parsecButton uses Parsec.MOUSE_L / MOUSE_MIDDLE / MOUSE_R. */
        void onButton(int parsecButton, boolean pressed);
        /** Quick tap on the middle button fires a middle-click on the host. */
        void onMiddleClick();
        /** Wheel ticks emitted while the user is dragging on the middle button
         *  itself. Positive y = scroll down (matches Parsec SDK convention). */
        void onScrollDelta(int ticksX, int ticksY);
        /** User finished dragging the row; final position should be persisted. */
        void onRepositioned(float xPx, float yPx);
    }

    static final int MOUSE_LEFT = 1;
    static final int MOUSE_MIDDLE = 2;
    static final int MOUSE_RIGHT = 3;

    private final ButtonListener listener;
    private View wheelView;
    /** Vertical wheel strip, to be placed by the host layout. */
    public View getWheelView() { return wheelView; }
    @Override public void setVisibility(int v) {
        super.setVisibility(v);
        if (wheelView != null) wheelView.setVisibility(v);
    }

    public MouseButtonRow(Context ctx, ButtonListener listener) {
        super(ctx);
        this.listener = listener;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);

        // UU-Remote style: no container, just floating round mouse buttons
        // and a vertical wheel strip; the grip moves the whole cluster.
        setPadding(dp(4), dp(4), dp(4), dp(4));
        setClipChildren(false);

        addView(makeButton(ctx, "L", MOUSE_LEFT,   false));
        addView(makeButton(ctx, "R", MOUSE_RIGHT,  false));
        // The wheel lives on its own at the right edge (UU layout); the
        // activity adds it to the root separately.
        wheelView = makeButton(ctx, "M", MOUSE_MIDDLE, true);
    }

    private View makeDragHandle(Context ctx) {
        DotGrip grip = new DotGrip(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(20), dp(36));
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(6);
        grip.setLayoutParams(lp);
        grip.setOnTouchListener(new DragTouchListener());
        return grip;
    }

    /** Six-dot drag-handle (two columns × three rows) rendered with Canvas. */
    private final class DotGrip extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        DotGrip(Context ctx) {
            super(ctx);
            paint.setColor(MaterialUi.color(ctx,
                    com.google.android.material.R.attr.colorOnSurfaceVariant));
        }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth();
            int h = getHeight();
            float dotR = dp(2);
            float colGap = w / 2f;
            float rowGap = h / 4f;
            for (int col = 0; col < 2; col++) {
                float cx = colGap * (col + 0.5f);
                for (int row = 0; row < 3; row++) {
                    float cy = rowGap * (row + 1);
                    c.drawCircle(cx, cy, dotR, paint);
                }
            }
        }
    }

    /** Touch handler that lets the user pick up the whole row and drop it
     *  somewhere else. Touch is on the drag handle, but the row's translation
     *  changes as a whole. */
    private final class DragTouchListener implements OnTouchListener {
        private float startTouchX, startTouchY;
        private float startRowX, startRowY;
        private boolean dragging;

        @Override public boolean onTouch(View v, MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: {
                    startTouchX = ev.getRawX();
                    startTouchY = ev.getRawY();
                    startRowX = MouseButtonRow.this.getX();
                    startRowY = MouseButtonRow.this.getY();
                    dragging = true;
                    return true;
                }
                case MotionEvent.ACTION_MOVE: {
                    if (!dragging) return false;
                    float dx = ev.getRawX() - startTouchX;
                    float dy = ev.getRawY() - startTouchY;
                    moveTo(startRowX + dx, startRowY + dy);
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    if (!dragging) return false;
                    dragging = false;
                    listener.onRepositioned(MouseButtonRow.this.getX(), MouseButtonRow.this.getY());
                    return true;
                }
            }
            return false;
        }

        private void moveTo(float x, float y) {
            ViewGroup parent = (ViewGroup) MouseButtonRow.this.getParent();
            if (parent == null) return;
            // Clamp inside parent so the row can't be dragged offscreen.
            float maxX = Math.max(0, parent.getWidth()  - MouseButtonRow.this.getWidth());
            float maxY = Math.max(0, parent.getHeight() - MouseButtonRow.this.getHeight());
            float clampedX = Math.min(Math.max(0, x), maxX);
            float clampedY = Math.min(Math.max(0, y), maxY);
            MouseButtonRow.this.setX(clampedX);
            MouseButtonRow.this.setY(clampedY);
        }
    }

    private View makeButton(Context ctx, String label, final int parsecButton, final boolean scroll) {
        final MouseGlyph btn = new MouseGlyph(ctx, parsecButton);
        final MouseGlyph bg = btn;
        final MouseGlyph t = btn;
        final int idleBg = 0, idleFg = 0, pressedBg = 1, pressedFg = 1;

        LinearLayout.LayoutParams lp = scroll
                ? new LinearLayout.LayoutParams(dp(36), dp(132))
                : new LinearLayout.LayoutParams(dp(48), dp(48));
        lp.gravity = Gravity.CENTER_VERTICAL;
        if (!scroll) { lp.leftMargin = dp(14); lp.rightMargin = dp(14); }
        btn.setLayoutParams(lp);

        if (scroll) {
            // Middle button = press-and-drag scroll wheel.
            //
            // Finger A touches M, then slides up/down WITHOUT lifting. Because
            // the M button captures the ACTION_DOWN, all subsequent MOVE/UP
            // events for that pointer are delivered here, even when the finger
            // is well past the button bounds. We translate the Y-delta into
            // wheel ticks directly. If the finger never moves enough to fire
            // a tick AND lifts quickly, we fire MOUSE_MIDDLE instead.
            final long[] downAtMs = { 0L };
            final float[] lastY = { 0f };
            final float[] accumY = { 0f };
            final boolean[] hasScrolled = { false };
            // Match ClientGLSurface.SCROLL_PX_PER_TICK (raw px) so the
            // user's Scroll Sensitivity slider produces the same scroll
            // speed on the M button as it does on two-finger surface
            // scrolls. Previously this was dp(8) which on a ~3x density
            // device meant ~3x more finger travel per tick.
            final float pxPerTick = 8f;

            btn.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        bg.setPressedState(true);
                        
                        downAtMs[0] = System.currentTimeMillis();
                        lastY[0] = ev.getRawY();
                        accumY[0] = 0f;
                        hasScrolled[0] = false;
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dy = ev.getRawY() - lastY[0];
                        lastY[0] = ev.getRawY();
                        accumY[0] += dy;
                        int ticks = (int) (accumY[0] / pxPerTick);
                        if (ticks != 0) {
                            accumY[0] -= ticks * pxPerTick;
                            // Parsec wheel: positive y = scroll down.
                            // Finger drag DOWN should scroll the page DOWN
                            // (Windows touchpad convention), so ticks already
                            // match (positive dy → positive ticks).
                            listener.onScrollDelta(0, ticks);
                            hasScrolled[0] = true;
                            btn.rollBy(ticks);
                            btn.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK,
                                    android.view.HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP:
                        bg.setPressedState(false);
                        
                        if (!hasScrolled[0]) {
                            long dt = System.currentTimeMillis() - downAtMs[0];
                            if (dt < MIDDLE_CLICK_MAX_MS) listener.onMiddleClick();
                        }
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        bg.setPressedState(false);
                        
                        return true;
                }
                return false;
            });
        } else {
            btn.setOnTouchListener((v, ev) -> {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        bg.setPressedState(true);
                        
                        listener.onButton(parsecButton, true);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        bg.setPressedState(false);
                        
                        listener.onButton(parsecButton, false);
                        return true;
                }
                return false;
            });
        }
        return btn;
    }

    /** Below this duration on the middle button, treat the gesture as a tap
     *  and fire a middle-click after release. Above it, the user was holding
     *  to scroll and no click should fire. */
    private static final long MIDDLE_CLICK_MAX_MS = 220L;

    /** Translucent grey disc with a mouse drawn on it (left or right half lit),
     *  or for the middle button a vertical wheel strip with arrows. */
    private final class MouseGlyph extends View {
        private final int which;
        private boolean pressed;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        MouseGlyph(Context ctx, int which) { super(ctx); this.which = which; }
        void setPressedState(boolean v) { pressed = v; invalidate(); }
        private float roll = 0f;
        void rollBy(int ticks) {
            roll = ((roll - ticks * 0.5f) % 14f + 14f) % 14f;
            invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            int accent = 0xFF3B82F6;
            p.setStyle(Paint.Style.FILL);
            if (which == MOUSE_MIDDLE) {
                // UU-style wheel: a recessed slot with a ribbed wheel inside
                // that visibly rolls as you drag.
                float rad = w / 2f;
                p.setColor(0xB3202124);
                c.drawRoundRect(0, 0, w, h, rad, rad, p);
                float inset = dp(5);
                float wl = inset, wr = w - inset, wt = inset * 1.6f, wb = h - inset * 1.6f;
                float wrad = (wr - wl) / 2f;
                android.graphics.LinearGradient g = new android.graphics.LinearGradient(
                        0, wt, 0, wb,
                        new int[]{0xFF3A3A3D, 0xFFB8B8BC, 0xFFE6E6EA, 0xFFB8B8BC, 0xFF3A3A3D},
                        new float[]{0f, 0.25f, 0.5f, 0.75f, 1f},
                        android.graphics.Shader.TileMode.CLAMP);
                p.setShader(g);
                if (pressed) p.setAlpha(230);
                c.drawRoundRect(wl, wt, wr, wb, wrad, wrad, p);
                p.setShader(null);
                p.setAlpha(255);
                // Ribs: spaced on a virtual cylinder, compressed toward the ends.
                c.save();
                c.clipRect(wl, wt, wr, wb);
                float cy = (wt + wb) / 2f, half = (wb - wt) / 2f;
                p.setStrokeWidth(dp(1));
                int ribs = 14;
                double step = Math.PI / ribs;
                for (int i = 0; i < ribs; i++) {
                    double ang = -Math.PI / 2 + ((i + roll) % ribs) * step;
                    if (ang < -Math.PI / 2 + 0.05 || ang > Math.PI / 2 - 0.05) continue;
                    float y = cy + (float) Math.sin(ang) * half;
                    float shade = (float) Math.cos(ang);
                    int dark = (int) (40 + 60 * (1 - shade));
                    p.setColor(android.graphics.Color.argb((int)(120 + 120 * shade), dark, dark, dark + 4));
                    c.drawLine(wl + dp(3), y, wr - dp(3), y, p);
                }
                c.restore();
                if (pressed) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(dp(2));
                    p.setColor(0xFF3B82F6);
                    c.drawRoundRect(dp(1), dp(1), w - dp(1), h - dp(1), rad, rad, p);
                    p.setStyle(Paint.Style.FILL);
                }
                return;
            }
            float r = Math.min(w, h) / 2f;
            p.setColor(pressed ? 0xCC9CA3AF : 0x99A0A0A0);
            c.drawCircle(w / 2f, h / 2f, r, p);
            // mouse body
            float bw = r * 0.8f, bh = r * 1.05f;
            float l = w / 2f - bw / 2f, t = h / 2f - bh / 2f;
            android.graphics.RectF body = new android.graphics.RectF(l, t, l + bw, t + bh);
            p.setColor(0xFFF3F4F6);
            c.drawRoundRect(body, bw / 2f, bw / 2f, p);
            // lit half
            c.save();
            c.clipRect(which == MOUSE_LEFT ? l : w / 2f, t, which == MOUSE_LEFT ? w / 2f : l + bw, t + bh * 0.42f);
            p.setColor(pressed ? 0xFF1D4ED8 : accent);
            c.drawRoundRect(body, bw / 2f, bw / 2f, p);
            c.restore();
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(2));
            p.setColor(0xFF111827);
            c.drawRoundRect(body, bw / 2f, bw / 2f, p);
            c.drawLine(w / 2f, t, w / 2f, t + bh * 0.42f, p);
            c.drawLine(l, t + bh * 0.42f, l + bw, t + bh * 0.42f, p);
        }
    }

    private View divider(Context ctx) {
        View v = new View(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(1), dp(20));
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(2);
        v.setLayoutParams(lp);
        v.setBackgroundColor(MaterialUi.color(ctx,
                com.google.android.material.R.attr.colorOutlineVariant));
        return v;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
