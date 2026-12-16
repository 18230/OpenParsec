package com.example.parsecdemo;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** UU-Remote style black bar on the right edge holding the session actions. */
public final class SideBar extends LinearLayout {

    public static final int ICON_MENU = 0, ICON_KEYBOARD = 1, ICON_DESKTOP = 2, ICON_WINDOWS = 3;

    public SideBar(Context ctx) {
        super(ctx);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setBackgroundColor(0xFF000000);
        setClickable(true); // swallow touches so they don't reach the desktop
        setPadding(0, dp(12), 0, dp(12));
    }

    public View addItem(int icon, String label, Runnable action) {
        LinearLayout item = new LinearLayout(getContext());
        item.setOrientation(VERTICAL);
        item.setGravity(Gravity.CENTER);
        Glyph g = new Glyph(getContext(), icon);
        item.addView(g, new LayoutParams(dp(24), dp(24)));
        TextView tv = new TextView(getContext());
        tv.setText(label);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(10);
        tv.setGravity(Gravity.CENTER);
        tv.setMaxLines(2);
        LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(4);
        item.addView(tv, tlp);
        item.setOnTouchListener((v, ev) -> {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: v.setAlpha(0.5f); return true;
                case MotionEvent.ACTION_UP:
                    v.setAlpha(1f);
                    float x = ev.getX(), y = ev.getY();
                    if (x >= 0 && y >= 0 && x <= v.getWidth() && y <= v.getHeight()) action.run();
                    return true;
                case MotionEvent.ACTION_CANCEL: v.setAlpha(1f); return true;
            }
            return true;
        });
        addView(item, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f));
        return item;
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private final class Glyph extends View {
        private final int icon;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(Context c, int icon) { super(c); this.icon = icon; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), s = dp(1.5f);
            p.setColor(0xFFFFFFFF);
            p.setStrokeWidth(s);
            p.setStyle(Paint.Style.STROKE);
            float in = s;
            switch (icon) {
                case ICON_MENU: {
                    float ph = h * 0.30f;
                    RectF a = new RectF(in, h * 0.14f, w - in, h * 0.14f + ph);
                    RectF b = new RectF(in, h * 0.56f, w - in, h * 0.56f + ph);
                    c.drawRoundRect(a, ph / 2, ph / 2, p);
                    c.drawRoundRect(b, ph / 2, ph / 2, p);
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(a.left + ph / 2, a.centerY(), ph * 0.28f, p);
                    c.drawCircle(b.right - ph / 2, b.centerY(), ph * 0.28f, p);
                    break;
                }
                case ICON_KEYBOARD: {
                    RectF r = new RectF(in, h * 0.14f, w - in, h * 0.86f);
                    c.drawRoundRect(r, dp(3.5f), dp(3.5f), p);
                    p.setStyle(Paint.Style.FILL);
                    float kw = r.width() / 6f, kh = r.height() / 4.5f;
                    for (int row = 0; row < 3; row++)
                        for (int col = 0; col < 5; col++) {
                            float cx = r.left + kw * (col + 0.5f) + kw * 0.5f;
                            float cy = r.top + kh * (row + 0.9f);
                            if (row == 2 && (col == 0 || col == 4)) continue;
                            if (row == 2) { c.drawRect(r.left + kw * 1.6f, cy - s / 1.5f, r.right - kw * 1.6f, cy + s / 1.5f, p); break; }
                            c.drawRect(cx - s, cy - s, cx + s, cy + s, p);
                        }
                    break;
                }
                case ICON_DESKTOP: {
                    RectF r = new RectF(in, h * 0.12f, w - in, h * 0.80f);
                    c.drawRoundRect(r, dp(3.5f), dp(3.5f), p);
                    c.drawLine(w * 0.3f, h * 0.92f, w * 0.7f, h * 0.92f, p);
                    p.setStyle(Paint.Style.FILL);
                    for (int i = 0; i < 3; i++) {
                        float y = r.top + dp(4) + i * dp(3.5f);
                        c.drawRect(r.left + dp(3.5f), y, r.left + dp(5.5f), y + dp(1.5f), p);
                        c.drawRect(r.left + dp(7), y, r.left + dp(11), y + dp(1.5f), p);
                    }
                    break;
                }
                default: {
                    RectF r = new RectF(in, h * 0.12f, w - in, h * 0.88f);
                    c.drawRoundRect(r, dp(3), dp(3), p);
                    c.drawLine(r.left, r.top + r.height() * 0.28f, r.right, r.top + r.height() * 0.28f, p);
                    c.drawLine(r.centerX(), r.top + r.height() * 0.28f, r.centerX(), r.bottom, p);
                    float my = r.top + r.height() * 0.64f;
                    c.drawLine(r.left, my, r.right, my, p);
                    break;
                }
            }
        }
    }
}
