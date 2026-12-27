package com.snowtoggle.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.content.res.AssetFileDescriptor;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import java.io.InputStream;
import java.util.Random;

/**
 * 自然开关合集：一个界面等比例缩小装下 9 个主题开关，两列网格。
 * 每个开关独立拨动，动效三段：按压摊开 → 拖动滞后 → 松手回弹晃两下。
 */
public class MainActivity extends Activity {
    private GridView view;
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        view = new GridView(this);
        setContentView(view);
    }
    @Override protected void onPause() { super.onPause(); view.pauseAudio(); }
    @Override protected void onResume() { super.onResume(); view.resumeAudio(); }

    static class GridView extends View {
        private static final String[] NAMES = {
            "苔藓森林", "雨后竹林", "海洋珊瑚", "沙漠绿洲", "雪地云雾",
            "秋日枫林", "夜光蘑菇", "樱花庭院", "云端彩虹"};
        private static final String[] FILES = {
            "moss", "bamboo", "coral", "desert", "snow",
            "maple", "mushroom", "sakura", "cloud"};
        // 每主题旋钮几何（相对轨道图）：left起点 / 行程 / 直径 / 圆心高
        private static final float[][] GEO = {
            {.141f, .388f, .325f, .548f}, {.106f, .463f, .325f, .538f},
            {.129f, .413f, .325f, .558f}, {.141f, .388f, .325f, .567f},
            {.180f, .415f, .250f, .490f}, {.163f, .350f, .325f, .548f},
            {.075f, .525f, .325f, .538f}, {.129f, .413f, .325f, .567f},
            {.129f, .413f, .325f, .567f}};
        private static final int N = 9;

        private final Bitmap[] tracks = new Bitmap[N], knobs = new Bitmap[N];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fogPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private final float[] x = new float[N], v = new float[N], target = new float[N];
        private final float[] press = new float[N], pv = new float[N], ptarget = new float[N];
        private final float[] glow = new float[N];
        private final boolean[] on = new boolean[N];
        private final RectF[] cells = new RectF[N];
        private int active = -1;
        private float downX = 0, moved = 0;
        private long lastNs = 0;
        private float time = 0;

        // 总背景：全关=黑夜，全开=黄昏，按开的比例渐变；音效同步交叉淡化
        private float bgT = 0f;
        private MediaPlayer xmas, crickets;
        private boolean audioStarted = false, muted = false;
        private float masterVol = 0f; // 总音量缓慢淡入淡出，避免突兀
        private static final int STARS = 110;
        private final float[] sx2 = new float[STARS], sy2 = new float[STARS], sr2 = new float[STARS];

        private static final int FLAKES = 150;
        private final float[] fx = new float[FLAKES], fy = new float[FLAKES],
                fr = new float[FLAKES], fs = new float[FLAKES], fp = new float[FLAKES];
        private final Random rnd = new Random(7);

        GridView(Context ctx) {
            super(ctx);
            for (int i = 0; i < N; i++) {
                tracks[i] = load(ctx, FILES[i] + "_track.webp");
                knobs[i] = load(ctx, FILES[i] + "_knob.png");
                cells[i] = new RectF();
            }
            textPaint.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i < FLAKES; i++) {
                fx[i] = rnd.nextFloat(); fy[i] = rnd.nextFloat();
                fr[i] = 1.2f + rnd.nextFloat() * 2.8f;
                fs[i] = 0.008f + rnd.nextFloat() * 0.02f;
                fp[i] = rnd.nextFloat() * 6.28f;
            }
            for (int i = 0; i < STARS; i++) {
                sx2[i] = rnd.nextFloat(); sy2[i] = rnd.nextFloat() * 0.75f;
                sr2[i] = 0.8f + rnd.nextFloat() * 1.8f;
            }
            xmas = makePlayer(ctx, "xmas.ogg");
            crickets = makePlayer(ctx, "crickets.ogg");
            setContentDescription("自然开关合集，九个主题开关");
        }

        private MediaPlayer makePlayer(Context ctx, String asset) {
            try {
                MediaPlayer mp = new MediaPlayer();
                AssetFileDescriptor afd = ctx.getAssets().openFd(asset);
                mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
                mp.setLooping(true);
                mp.setVolume(0f, 0f);
                mp.prepare();
                return mp;
            } catch (Exception e) { return null; }
        }
        private void startAudio() {
            if (audioStarted) return;
            audioStarted = true;
            if (xmas != null) xmas.start();
            if (crickets != null) crickets.start();
        }
        void pauseAudio() {
            if (xmas != null && xmas.isPlaying()) xmas.pause();
            if (crickets != null && crickets.isPlaying()) crickets.pause();
        }
        void resumeAudio() {
            if (!audioStarted) return;
            if (xmas != null) xmas.start();
            if (crickets != null) crickets.start();
        }
        private static int lerpColor(int a, int b, float t) {
            return Color.rgb(
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
        }

        private Bitmap load(Context ctx, String name) {
            try (InputStream in = ctx.getAssets().open(name)) {
                return BitmapFactory.decodeStream(in);
            } catch (Exception e) {
                return Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
            }
        }

        private static float clamp(float n, float a, float b) {
            return Math.max(a, Math.min(b, n));
        }

        /** 计算网格布局：两列五排，最后一格居中，整体等比例缩小适配屏幕。 */
        private void layout(int W, int H) {
            float margin = W * 0.045f, gap = W * 0.035f;
            float top = H * 0.115f, bottom = H * 0.975f;
            float cellW = (W - margin * 2 - gap) / 2f;
            float labelH = W * 0.052f;
            float cellH = cellW * 520f / 800f + labelH;
            float gridH = cellH * 5 + gap * 4;
            float avail = bottom - top;
            if (gridH > avail) { // 等比例缩小
                float s = avail / gridH;
                cellW *= s; cellH *= s; gap *= s;
                gridH = avail;
            }
            float startX = (W - (cellW * 2 + gap)) / 2f;
            for (int i = 0; i < N; i++) {
                int row = i / 2, col = i % 2;
                float cx = (i == 8) ? (W - cellW) / 2f : startX + col * (cellW + gap);
                float cy = top + row * (cellH + gap);
                cells[i].set(cx, cy, cx + cellW, cy + cellH - labelH * (cellH / (cellW * 520f / 800f + labelH)));
            }
        }

        @Override protected void onDraw(Canvas c) {
            int W = getWidth(), H = getHeight();
            long now = System.nanoTime();
            float dt = lastNs == 0 ? 0.016f : Math.min(0.033f, (now - lastNs) / 1e9f);
            lastNs = now; time += dt;
            layout(W, H);

            // 总背景：全关=黑夜，全开=黄昏，按开的比例平滑渐变
            int onCount = 0;
            for (boolean b : on) if (b) onCount++;
            bgT += (onCount / (float) N - bgT) * Math.min(1f, dt * 2.2f);
            int top = lerpColor(Color.rgb(8, 12, 34), Color.rgb(58, 42, 96), bgT);
            int mid = lerpColor(Color.rgb(16, 24, 54), Color.rgb(196, 96, 84), bgT);
            int bot = lerpColor(Color.rgb(24, 34, 66), Color.rgb(244, 164, 96), bgT);
            paint.setShader(new LinearGradient(0, 0, 0, H,
                    new int[]{top, mid, bot}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, H, paint);
            paint.setShader(null);

            // 星星与月亮（黑夜时显现）
            if (bgT < 0.98f) {
                dotPaint.setColor(Color.WHITE);
                for (int i = 0; i < STARS; i++) {
                    float tw = 0.55f + 0.45f * (float) Math.sin(time * 2f + i * 1.7f);
                    dotPaint.setAlpha((int) (200 * (1f - bgT) * tw));
                    c.drawCircle(sx2[i] * W, sy2[i] * H, sr2[i] * W / 420f, dotPaint);
                }
                fogPaint.setColor(Color.rgb(238, 242, 250));
                fogPaint.setAlpha((int) (235 * (1f - bgT)));
                c.drawCircle(W * 0.85f, H * 0.055f, W * 0.032f, fogPaint);
                fogPaint.setColor(top);
                fogPaint.setAlpha((int) (235 * (1f - bgT)));
                c.drawCircle(W * 0.862f, H * 0.048f, W * 0.028f, fogPaint);
            }
            // 落日辉光（黄昏时显现）
            if (bgT > 0.02f) {
                fogPaint.setColor(Color.rgb(255, 150, 70));
                fogPaint.setAlpha((int) (90 * bgT));
                c.drawOval(new RectF(W * 0.05f, H * 0.72f, W * 0.95f, H * 1.12f), fogPaint);
                fogPaint.setColor(Color.rgb(255, 205, 130));
                fogPaint.setAlpha((int) (200 * bgT));
                c.drawCircle(W / 2f, H * 0.965f, W * 0.085f, fogPaint);
            }
            // 漂移云雾
            for (int i = 0; i < 3; i++) {
                float fxx = ((time * (0.006f + i * 0.003f) + i * 0.37f) % 1.3f - 0.15f) * W;
                float fyy = H * (0.16f + i * 0.34f);
                fogPaint.setColor(Color.WHITE); fogPaint.setAlpha(30);
                c.drawOval(new RectF(fxx - W * 0.45f, fyy - H * 0.03f,
                        fxx + W * 0.45f, fyy + H * 0.03f), fogPaint);
            }
            // 音效交叉淡化：黑夜蟋蟀 ↔ 黄昏圣诞，总音量缓慢淡入淡出
            if (audioStarted) {
                masterVol += ((muted ? 0f : 1f) - masterVol) * Math.min(1f, dt * 0.9f);
                float xv = (float) Math.pow(bgT, 1.4) * 0.85f * masterVol;
                float cv = (float) Math.pow(1f - bgT, 1.4) * 1.0f * masterVol;
                if (xmas != null) xmas.setVolume(xv, xv);
                if (crickets != null) crickets.setVolume(cv, cv);
            }

            // 标题
            textPaint.setColor(Color.WHITE);
            textPaint.setShadowLayer(6f, 0f, 2f, Color.argb(140, 0, 0, 0));
            textPaint.setTextSize(W * 0.058f);
            textPaint.setFakeBoldText(true);
            c.drawText("自然开关", W / 2f, H * 0.062f, textPaint);
            textPaint.setFakeBoldText(false);
            textPaint.setTextSize(W * 0.033f);
            textPaint.setColor(Color.argb(215, 240, 244, 250));
            String sub = onCount == 0 ? "黑夜 · 蟋蟀鸣叫"
                    : onCount == N ? "黄昏 · 圣诞音乐"
                    : "已开 " + onCount + " / " + N + " · 天色渐变中";
            c.drawText(sub, W / 2f, H * 0.095f, textPaint);
            // 静音按钮（右上角音符）
            textPaint.setTextSize(W * 0.05f);
            textPaint.setColor(Color.argb(muted ? 110 : 235, 255, 255, 255));
            c.drawText(muted ? "♪̸" : "♪", W * 0.925f, H * 0.062f, textPaint);
            textPaint.clearShadowLayer();

            for (int i = 0; i < N; i++) drawToggle(c, i, dt);

            // 雪花降落（黑夜黄昏都下）
            dotPaint.setColor(Color.WHITE);
            for (int i = 0; i < FLAKES; i++) {
                fy[i] += fs[i] * dt * 1.6f;
                if (fy[i] > 1.02f) { fy[i] = -0.02f; fx[i] = rnd.nextFloat(); }
                float px = (fx[i] + (float) Math.sin(time * 0.9f + fp[i]) * 0.012f) * W;
                dotPaint.setAlpha(120 + (int) (80 * (fr[i] / 4f)));
                c.drawCircle(px, fy[i] * H, fr[i] * W / 360f, dotPaint);
            }
            postInvalidateOnAnimation();
        }

        private void drawToggle(Canvas c, int i, float dt) {
            if (i != active) { v[i] += (-72f * (x[i] - target[i]) - 9.2f * v[i]) * dt; x[i] += v[i] * dt; }
            pv[i] += (-190f * (press[i] - ptarget[i]) - 17f * pv[i]) * dt; press[i] += pv[i] * dt;
            glow[i] += ((on[i] ? 1f : 0f) - glow[i]) * Math.min(1f, dt * 5f);

            RectF cell = cells[i];
            float cw = cell.width(), ch = cell.height();
            // 轨道图等比例放入格子（contain）
            float ia = (float) tracks[i].getWidth() / tracks[i].getHeight();
            float tw = cw, th = tw / ia;
            if (th > ch) { th = ch; tw = th * ia; }
            float tx = cell.left + (cw - tw) / 2f, ty = cell.top + (ch - th) / 2f;
            RectF rect = new RectF(tx, ty, tx + tw, ty + th);
            float radius = tw * 0.055f;

            // 阴影 + 开状态辉光
            fogPaint.setColor(Color.rgb(80, 115, 140));
            fogPaint.setAlpha(70 + (int) (60 * glow[i]));
            c.drawRoundRect(new RectF(rect.left, rect.top + th * 0.05f,
                    rect.right, rect.bottom + th * 0.05f), radius, radius, fogPaint);

            c.save();
            Path clip = new Path();
            clip.addRoundRect(rect, radius, radius, Path.Direction.CW);
            c.clipPath(clip);
            paint.setAlpha(255);
            c.drawBitmap(tracks[i], null, rect, paint);
            if (glow[i] > 0.01f) { // 开时整体提亮
                fogPaint.setColor(Color.WHITE);
                fogPaint.setAlpha((int) (36 * glow[i]));
                c.drawRect(rect, fogPaint);
            }
            c.restore();

            // 旋钮
            float[] g = GEO[i];
            float kd = tw * g[2];
            float kx = tx + tw * (g[0] + clamp(x[i], -0.06f, 1.06f) * g[1]);
            float ky = ty + th * g[3] - kd / 2f;
            float stretch = clamp(Math.abs(v[i]) * 0.055f, 0f, 0.16f);
            float sx = 1f + 0.30f * press[i] + stretch;
            float sy = 1f - 0.27f * press[i] - stretch * 0.45f;
            float skew = clamp(v[i] * 0.12f, -0.23f, 0.23f);
            c.save();
            c.translate(kx + kd / 2f, ky + kd * 0.92f);
            c.skew(skew, 0f);
            c.scale(sx, sy);
            c.translate(-kd / 2f, -kd * 0.92f);
            fogPaint.setColor(Color.rgb(60, 90, 115));
            fogPaint.setAlpha(80);
            c.drawOval(new RectF(kd * 0.08f, kd * 0.86f, kd * 0.92f, kd * 1.02f), fogPaint);
            c.drawBitmap(knobs[i], null, new RectF(0, 0, kd, kd), paint);
            c.restore();

            // 名称 + 状态点
            float ly = cell.bottom + cw * 0.085f;
            textPaint.setTextSize(cw * 0.082f);
            textPaint.setColor(Color.rgb(238, 243, 248));
            textPaint.setShadowLayer(4f, 0f, 1f, Color.argb(150, 0, 0, 0));
            c.drawText(NAMES[i], cell.centerX() - cw * 0.04f, ly, textPaint);
            dotPaint.setColor(on[i] ? Color.rgb(64, 170, 110) : Color.rgb(178, 192, 202));
            dotPaint.setAlpha(255);
            float nameW = textPaint.measureText(NAMES[i]);
            c.drawCircle(cell.centerX() - cw * 0.04f + nameW / 2f + cw * 0.055f,
                    ly - cw * 0.028f, cw * 0.022f, dotPaint);
        }

        private void setState(int i, boolean next) {
            if (next != on[i]) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            on[i] = next; target[i] = on[i] ? 1f : 0f;
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    // 右上角音符：静音开关
                    if (e.getX() > getWidth() * 0.85f && e.getY() < getHeight() * 0.09f) {
                        muted = !muted; // 音量在 onDraw 里缓慢淡出/淡入
                        startAudio();
                        return true;
                    }
                    startAudio(); // 首次触摸后开始背景音
                    active = -1;
                    for (int i = 0; i < N; i++) {
                        RectF r = new RectF(cells[i]);
                        r.inset(-r.width() * 0.04f, -r.height() * 0.10f);
                        if (r.contains(e.getX(), e.getY())) { active = i; break; }
                    }
                    if (active >= 0) {
                        moved = 0; downX = e.getX(); ptarget[active] = 1f;
                    }
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (active < 0) return true;
                    moved = Math.max(moved, Math.abs(e.getX() - downX));
                    RectF cell = cells[active];
                    float ia = (float) tracks[active].getWidth() / tracks[active].getHeight();
                    float tw = cell.width(), th = tw / ia;
                    if (th > cell.height()) { th = cell.height(); tw = th * ia; }
                    float tx = cell.left + (cell.width() - tw) / 2f;
                    float[] g = GEO[active];
                    float pos = clamp(((e.getX() - tx) / tw - g[0] - g[2] / 2f) / g[1], 0f, 1f);
                    v[active] = (pos - x[active]) * 9f;
                    x[active] = pos; target[active] = pos;
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (active >= 0) {
                        ptarget[active] = 0f;
                        setState(active, moved < getWidth() * 0.015f ? !on[active] : x[active] > 0.5f);
                        active = -1;
                    }
                    return true;
            }
            return super.onTouchEvent(e);
        }
    }
}
