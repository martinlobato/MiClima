package martinlobato.com.ar.clima.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

import java.util.Random;

/**
 * Lluvia, nieve, rayos y niebla dibujados sobre la foto. Todo es función del tiempo: no guarda
 * estado entre cuadros, así que se puede frenar y retomar en cualquier momento.
 */
final class SkyEffects {

    private static final int DROPS = 130;
    private static final int FLAKES = 90;
    /** Un rayo cada tantos segundos; un solo destello suave para no molestar a la vista. */
    private static final float BOLT_PERIOD = 9f;
    private static final float BOLT_LENGTH = 0.9f;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fog = new Paint();
    private final Matrix matrix = new Matrix();
    private final float density;
    private final float[] x = new float[DROPS];
    private final float[] phase = new float[DROPS];
    private final float[] size = new float[DROPS];
    private final Path bolt = new Path();
    private LinearGradient fogShader;

    SkyEffects(float density) {
        this.density = density;
        Random r = new Random(8);
        for (int i = 0; i < DROPS; i++) {
            x[i] = r.nextFloat();
            phase[i] = r.nextFloat();
            size[i] = r.nextFloat();
        }
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    static boolean animated(Scene.Effect effect) {
        return effect != Scene.Effect.NONE;
    }

    void draw(Canvas canvas, Scene.Effect effect, float w, float h, float seconds) {
        switch (effect) {
            case STORM:
                drawBolt(canvas, w, h, seconds);
                drawRain(canvas, w, h, seconds);
                break;
            case RAIN:
                drawRain(canvas, w, h, seconds);
                break;
            case SNOW:
                drawSnow(canvas, w, h, seconds);
                break;
            case FOG:
                drawFog(canvas, w, h, seconds);
                break;
            default:
                break;
        }
    }

    private static float cycle(float v) {
        return v - (float) Math.floor(v);
    }

    private void drawRain(Canvas canvas, float w, float h, float t) {
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < DROPS; i++) {
            float depth = size[i]; // 0 lejos, 1 cerca
            float len = (14 + 26 * depth) * density;
            float speed = 0.75f + 0.65f * depth;
            float y = cycle(phase[i] + t * speed) * (h + 2 * len) - len;
            float px = x[i] * (w * 1.2f) - y * 0.12f;
            if (px < 0) px += w * 1.2f;
            paint.setStrokeWidth((0.7f + 0.7f * depth) * density);
            paint.setColor(Color.argb((int) (35 + 60 * depth), 255, 255, 255));
            canvas.drawLine(px, y, px - len * 0.12f, y + len, paint);
        }
    }

    private void drawSnow(Canvas canvas, float w, float h, float t) {
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < FLAKES; i++) {
            float depth = size[i] * size[i]; // pocos copos grandes
            float r = (1.4f + 4.2f * depth) * density;
            float y = cycle(phase[i] + t * (0.05f + 0.09f * depth)) * (h + 4 * r) - 2 * r;
            float sway = (float) Math.sin(t * (0.5f + size[i]) + i) * 14 * density;
            paint.setColor(Color.argb((int) (200 - 90 * depth), 255, 255, 255));
            canvas.drawCircle(x[i] * w + sway, y, r, paint);
        }
    }

    private void drawBolt(Canvas canvas, float w, float h, float t) {
        float in = t % BOLT_PERIOD;
        if (in > BOLT_LENGTH) return;
        // Aparece de golpe y se apaga de a poco.
        float light = 1 - in / BOLT_LENGTH;
        light *= light;
        canvas.drawColor(Color.argb((int) (70 * light), 205, 215, 255));
        // Cada rayo cae en un lugar distinto, siempre a la derecha para no cruzar la temperatura.
        Random r = new Random((long) (t / BOLT_PERIOD) * 31 + 7);
        float px = w * (0.62f + 0.3f * r.nextFloat());
        float y = 0;
        float bottom = h * (0.42f + 0.1f * r.nextFloat());
        bolt.reset();
        bolt.moveTo(px, y);
        while (y < bottom) {
            y += (14 + 22 * r.nextFloat()) * density;
            px += (r.nextFloat() - 0.52f) * 30 * density;
            bolt.lineTo(px, y);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        int[] widths = {14, 6, 2};
        int[] alphas = {36, 90, 255};
        for (int i = 0; i < widths.length; i++) {
            paint.setStrokeWidth(widths[i] * density);
            paint.setColor(Color.argb((int) (alphas[i] * light), 226, 231, 255));
            canvas.drawPath(bolt, paint);
        }
    }

    private void drawFog(Canvas canvas, float w, float h, float t) {
        if (fogShader == null) {
            // Banda horizontal suave en coordenadas 0..1; después se estira y se mueve.
            fogShader = new LinearGradient(0, 0, 0, 1,
                    new int[]{0x00FFFFFF, 0x66FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
            fog.setShader(fogShader);
        }
        for (int i = 0; i < 3; i++) {
            float band = h * (0.16f + 0.04f * i);
            float cy = h * (0.42f + 0.12f * i) + (float) Math.sin(t * 0.12f + i * 2.1f) * h * 0.03f;
            matrix.setScale(1, band);
            matrix.postTranslate(0, cy - band / 2);
            fogShader.setLocalMatrix(matrix);
            fog.setAlpha((int) (170 + 60 * Math.sin(t * 0.2f + i)));
            canvas.drawRect(0, cy - band / 2, w, cy + band / 2, fog);
        }
    }
}
