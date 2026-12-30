package martinlobato.com.ar.clima.ui;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;

import androidx.annotation.WorkerThread;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Cielos dibujados: el mismo paisaje (cordillera y cerros) con la luz, las nubes y los colores de
 * cada {@link Scene}, el sol a la altura de la hora y la luna con su fase ({@link SkyMoment}). Es la alternativa a las fotos y se usa igual que ellas. Las semillas son
 * fijas, así que cada cielo sale siempre igual. Todo está en coordenadas de 390×844.
 */
final class SceneArt {

    static final float W = 390;
    static final float H = 844;
    /** Medio lado del recorte cuadrado de {@link #body}, con lugar para el resplandor. */
    static final float BODY_HALF = 230;
    /** Cumbres principales de la cordillera (x, y). */
    private static final float[][] PEAKS = {{-20, 470}, {35, 425}, {80, 452}, {138, 352}, {178, 398},
            {214, 372}, {262, 430}, {312, 392}, {352, 436}, {410, 410}};

    /** Horizonte y altura que alcanzan el sol y la luna a mitad de camino. */
    private static final float HORIZON = 396;
    private static final float ARC = 312;
    /** Cuánto se sube el paisaje para que las cumbres asomen por encima de las tarjetas. */
    private static final float LIFT = 34;

    /** Qué parte se dibuja: todo, lo que va detrás del sol o la luna, o lo que va delante. */
    private enum Part { ALL, BACK, FRONT }

    private Canvas canvas;
    private Part part = Part.ALL;
    /** Lienzo del otro lado del astro: el que no corresponde a la parte pedida se descarta. */
    private Canvas after;
    private final SkyMoment moment;
    /** Recorte apaisado (Lugares y widgets): el sol y la luna van más chicos y dentro de la franja. */
    private final boolean card;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private SceneArt(Canvas canvas, SkyMoment moment, boolean card) {
        this.canvas = canvas;
        this.moment = moment;
        this.card = card;
    }

    /** Dibuja el cielo a {@code width} px de ancho, con la misma proporción que las fotos. */
    @WorkerThread
    static Bitmap paint(Scene scene, SkyMoment moment, int width, boolean card) {
        Bitmap out = Bitmap.createBitmap(width, Math.round(width * H / W), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.scale(width / W, width / W);
        new SceneArt(canvas, moment, card).draw(scene);
        return out;
    }

    /** Media escena sin el sol ni la luna: la de atrás o, transparente donde no hay nada, la de adelante. */
    @WorkerThread
    static Bitmap layer(Scene scene, int width, boolean front) {
        Bitmap out = Bitmap.createBitmap(width, Math.round(width * H / W), Bitmap.Config.ARGB_8888);
        Canvas real = new Canvas(out);
        real.scale(width / W, width / W);
        Canvas discard = new Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888));
        SceneArt art = new SceneArt(front ? discard : real, SkyMoment.DEFAULT, false);
        art.part = front ? Part.FRONT : Part.BACK;
        art.after = front ? real : discard;
        art.draw(scene);
        return out;
    }

    /** Solo el sol o la luna de una escena, centrado; {@code width} es el ancho de la escena entera. */
    static Bitmap body(Scene scene, float phase, boolean southern, int width) {
        float scale = width / W;
        int side = Math.round(2 * BODY_HALF * scale);
        Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.scale(scale, scale);
        SceneArt art = new SceneArt(canvas, new SkyMoment(0.5f, 0.5f, phase, southern), false);
        boolean moon = scene == Scene.NIGHT || scene == Scene.NIGHT_CLOUDY;
        float[] at = art.spot(moon ? art.moment.moon : art.moment.sun);
        canvas.translate(BODY_HALF - at[0], BODY_HALF - at[1]);
        if (moon) art.moon();
        else art.sun(scene);
        return out;
    }

    /** Límite entre lo de atrás y lo de adelante; true si acá no hay que dibujar el astro. */
    private boolean split() {
        if (part == Part.ALL) return false;
        canvas = after;
        return true;
    }

    private void draw(Scene scene) {
        switch (scene) {
            case DAY:
                sky(0xFF12498A, 0f, 0xFF2B74B8, 0.36f, 0xFFA9D4EE, 0.52f);
                sun(scene);
                cloud(150, 326, 0.55f, 0xFFFFFFFF, 0xFFCFE3F2, 0.9f, 3);
                cloud(40, 348, 0.4f, 0xFFFFFFFF, 0xFFCFE3F2, 0.8f, 5);
                land(0xFF8FB6D3, 0xFF5F7F9D, 0xFF2F5479, 0xFFF7FBFF, 432, 0xFFCFE5F2, 0.5f,
                        0xFF5D8A78, 0xFF3F6F5E, 0xFF2B5548, 0xFF1D4038);
                break;
            case PARTLY:
                sky(0xFF1A5292, 0f, 0xFF3A7DBB, 0.36f, 0xFFB5D8EC, 0.52f);
                sun(scene);
                cloud(338, 196, 0.8f, 0xFFF4F9FD, 0xFFB9D0E2, 0.96f, 9);
                cloud(52, 330, 0.72f, 0xFFFFFFFF, 0xFFBFD6E7, 0.95f, 4);
                cloud(232, 330, 0.55f, 0xFFFFFFFF, 0xFFC6DCEB, 0.92f, 7);
                cloud(330, 340, 0.45f, 0xFFFFFFFF, 0xFFCFE3F2, 0.85f, 5);
                land(0xFF94B8D2, 0xFF64829E, 0xFF35587B, 0xFFF4F9FD, 432, 0xFFCFE5F2, 0.5f,
                        0xFF5A8574, 0xFF3D6B5B, 0xFF2A5246, 0xFF1C3D36);
                break;
            case CLOUDY:
                sky(0xFF51626F, 0f, 0xFF7B8D9A, 0.3f, 0xFFBECAD2, 0.52f);
                overcast(0xFF5F707D, 0xFF50606D, 0xFF93A3AE, 0xFF7E8F9B);
                land(0xFF9FAFBA, 0xFF72848F, 0xFF4F626F, 0xFFDDE5EA, 428, 0xFFC3CED5, 0.6f,
                        0xFF5C7770, 0xFF436059, 0xFF304A44, 0xFF213732);
                break;
            case DAWN:
                sky(0xFF3E5E96, 0f, 0xFF8E8FBE, 0.26f, 0xFFFFCFAE, 0.51f);
                sun(scene);
                streak(96, 330, 110, 5, 0xFFFFD3C2, 0.8f);
                streak(60, 344, 76, 4, 0xFFFFC2B4, 0.7f);
                streak(300, 300, 96, 4, 0xFFF3B9BE, 0.6f);
                streak(120, 176, 90, 5, 0xFF8C93C6, 0.6f);
                land(0xFFC79FB4, 0xFF85799F, 0xFF4F4C7C, 0xFFFFE0D2, 430, 0xFFFFD5BC, 0.55f,
                        0xFF6B6C8C, 0xFF4B5474, 0xFF343F5C, 0xFF232D45);
                break;
            case DUSK:
                sky(0xFF33285E, 0f, 0xFF6B3A76, 0.2f, 0xFFA94766, 0.36f, 0xFFFFB36B, 0.5f);
                sun(scene);
                streak(300, 346, 110, 5, 0xFFFFB08A, 0.8f);
                streak(340, 358, 80, 4, 0xFFFF9D86, 0.8f);
                streak(90, 350, 100, 4, 0xFFFFC48F, 0.6f);
                streak(330, 150, 90, 5, 0xFF8D4C86, 0.7f);
                streak(300, 166, 60, 4, 0xFFA0527F, 0.6f);
                land(0xFFC9717A, 0xFF7D4A70, 0xFF432A55, 0xFFFFC2A0, 430, 0xFFFF9F7A, 0.45f,
                        0xFF5C3560, 0xFF432850, 0xFF2D1C3D, 0xFF1D132C);
                break;
            case NIGHT:
                sky(0xFF070B24, 0f, 0xFF141D4D, 0.3f, 0xFF38488A, 0.55f);
                milkyWay();
                stars(330);
                moon();
                land(0xFF2E3B75, 0xFF26315F, 0xFF111839, 0xFF8F9FD6, 428, 0xFF5A6BB0, 0.35f,
                        0xFF1A2348, 0xFF131A38, 0xFF0D122A, 0xFF090D20);
                break;
            case NIGHT_CLOUDY:
                sky(0xFF0C1126, 0f, 0xFF1C2546, 0.3f, 0xFF3D4870, 0.55f);
                stars(70);
                moon();
                cloud(330, 176, 1.5f, 0xFF39436A, 0xFF252D4E, 0.94f, 9);
                cloud(60, 110, 1.6f, 0xFF242C4C, 0xFF1A213C, 0.94f, 4);
                cloud(120, 262, 1.4f, 0xFF333D62, 0xFF232B4A, 0.94f, 7);
                cloud(330, 312, 1.1f, 0xFF3F4A72, 0xFF2D3658, 0.92f, 3);
                land(0xFF2F3963, 0xFF262F54, 0xFF141A35, 0xFF7C89B4, 428, 0xFF4D5A8A, 0.45f,
                        0xFF1B2342, 0xFF141A33, 0xFF0E1327, 0xFF090D1C);
                break;
            case RAIN:
                sky(0xFF26323F, 0f, 0xFF465767, 0.28f, 0xFF8899A6, 0.55f);
                overcast(0xFF34424F, 0xFF2A3642, 0xFF576875, 0xFF475763);
                land(0xFF82929E, 0xFF6B7C8A, 0xFF4A5B69, 0xFFA9B6BF, 392, 0xFF8FA0AC, 0.6f,
                        0xFF4D6068, 0xFF3A4C54, 0xFF2A3A42, 0xFF1D2A31);
                glow(195, 384, 60, 0xFFA4B2BC, 0.35f);
                break;
            case STORM:
                sky(0xFF14182B, 0f, 0xFF2D3450, 0.28f, 0xFF6C7492, 0.55f);
                overcast(0xFF1E2339, 0xFF161A2C, 0xFF434B6B, 0xFF323955);
                land(0xFF5B6382, 0xFF454D6C, 0xFF2A3050, 0xFF8088A6, 392, 0xFF6C7492, 0.5f,
                        0xFF303A4C, 0xFF232B3B, 0xFF191F2D, 0xFF10141F);
                break;
            case SNOW:
                sky(0xFF64748A, 0f, 0xFF93A3B6, 0.3f, 0xFFD6DFE8, 0.54f);
                overcast(0xFF718298, 0xFF617188, 0xFFA9B7C6, 0xFF93A3B5);
                land(0xFFBAC7D4, 0xFF93A5B8, 0xFF7288A2, 0xFFFFFFFF, 520, 0xFFE6EDF3, 0.6f,
                        0xFFDCE6EF, 0xFFC5D3E0, 0xFFAABCCD, 0xFF8DA2B7);
                pines();
                break;
            case FOG:
            default:
                sky(0xFF78868E, 0f, 0xFF9FABB1, 0.3f, 0xFFCDD5D8, 0.55f);
                land(0xFFBAC4C9, 0xFFA3B0B6, 0xFF93A2A9, 0xFFC7D0D4, 420, 0xFFD3DADD, 0.9f,
                        0xFF8E9FA0, 0xFF728686, 0xFF586D6C, 0xFF3F5352);
                band(358, 60, 0xFFD3DADD, 0.75f);
                band(526, 44, 0xFFC6D0D3, 0.6f);
                band(606, 40, 0xFFB4C1C4, 0.5f);
                break;
        }
    }

    // ------------------------------------------------------------------ cielo

    /** Degradé vertical: pares color, posición (0..1). */
    private void sky(Object... stops) {
        int[] colors = new int[stops.length / 2];
        float[] at = new float[stops.length / 2];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = (Integer) stops[i * 2];
            at[i] = (Float) stops[i * 2 + 1];
        }
        paint.setShader(new LinearGradient(0, 0, 0, H, colors, at, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, W, H + 1, paint);
        paint.setShader(null);
    }

    private void fill(int color, float alpha, float blur) {
        paint.setColor(ScenePhotos.withAlpha(color, alpha));
        // El filtro pide un radio; los valores de acá son desvíos, unas 1,7 veces más chicos.
        paint.setMaskFilter(blur > 0 ? new BlurMaskFilter(blur * 1.7f, BlurMaskFilter.Blur.NORMAL) : null);
    }

    private void glow(float x, float y, float r, int color, float alpha) {
        fill(color, alpha, r * 0.4f);
        canvas.drawCircle(x, y, r, paint);
    }

    /**
     * Lugar del sol o la luna. La altura es la del recorrido; de costado se mueven poco y siempre a
     * la derecha, porque la izquierda es de la temperatura. Mirando a la cordillera desde el
     * hemisferio sur salen por la derecha; en el norte, al revés.
     */
    private float[] spot(float progress) {
        return spot(progress, moment.southern, card);
    }

    static float[] spot(float progress, boolean southern, boolean card) {
        float side = southern ? progress : 1 - progress;
        float height = (float) Math.sin(progress * Math.PI);
        return card ? new float[]{236 - 44 * side, 384 - 74 * height}
                : new float[]{342 - 74 * side, HORIZON - ARC * height};
    }

    private void sun(Scene scene) {
        if (split()) return;
        if (scene == Scene.DAWN) sun(0xFFFFE2A6, 0.8f, 0xFFFFF4D2);
        else if (scene == Scene.DUSK) sun(0xFFFFD27A, 0.75f, 0xFFFFF0C0);
        else sun(0xFFE2F0FB, 0.42f, 0xFFFFF3C8);
    }

    private void sun(int halo, float alpha, int disc) {
        float[] at = spot(moment.sun);
        glow(at[0], at[1], card ? 60 : 110, halo, alpha);
        fill(disc, 1, 0);
        canvas.drawCircle(at[0], at[1], card ? 17 : 30, paint);
    }

    private void streak(float x, float y, float rx, float ry, int color, float alpha) {
        fill(color, alpha, 4);
        canvas.drawOval(new RectF(x - rx, y - ry, x + rx, y + ry), paint);
    }

    private void band(float y, float height, int color, float alpha) {
        fill(color, alpha, 14);
        canvas.drawRect(-40, y, W + 40, y + height, paint);
    }

    private void cloud(float x, float y, float scale, int color, int shade, float alpha, int seed) {
        Random r = new Random(seed);
        canvas.saveLayerAlpha(null, Math.round(255 * alpha));
        canvas.translate(x, y);
        canvas.scale(scale, scale);
        fill(shade, 1, 4);
        canvas.drawOval(new RectF(-78, -4, 78, 22), paint);
        fill(color, 1, 4);
        for (int i = 0; i <= 10; i++) {
            float arc = (float) Math.sin(i / 10f * Math.PI);
            canvas.drawCircle(-70 + 14 * i + range(r, -5, 5), -arc * range(r, 12, 26),
                    8 + arc * range(r, 12, 20), paint);
        }
        canvas.drawOval(new RectF(-80, -7, 80, 13), paint);
        canvas.restore();
    }

    /** Techo de nubes: de {@code top} arriba a {@code low} cerca del horizonte. */
    private void overcast(int top, int topShade, int low, int lowShade) {
        float[][] c = {{60, 60, 2.1f}, {330, 90, 2.2f}, {190, 140, 2f}, {40, 206, 1.7f}, {330, 220, 1.8f}, {180, 268, 1.6f}};
        for (int i = 0; i < c.length; i++) {
            float t = i / (float) (c.length - 1);
            cloud(c[i][0], c[i][1], c[i][2], blend(top, low, t), blend(topShade, lowShade, t), 0.96f, i);
        }
    }

    private void stars(int count) {
        Random r = new Random(11);
        float[] sizes = {0.4f, 0.5f, 0.6f, 0.8f, 1.2f};
        for (int i = 0; i < count; i++) {
            float alpha = range(r, 0.3f, 1);
            float x = range(r, 0, W);
            float y = range(r, 0, 430);
            // Detrás de la temperatura y la frase brillan menos, para no ensuciar el texto.
            fill(0xFFFFFFFF, x < 240 && y < 300 ? alpha * 0.4f : alpha, 0);
            canvas.drawCircle(x, y, sizes[r.nextInt(sizes.length)], paint);
        }
    }

    private void milkyWay() {
        Random r = new Random(12);
        int[] colors = {0xFF6F7FD0, 0xFF8A7CC8, 0xFF5B86C9};
        for (int i = 0; i < 11; i++) {
            fill(colors[r.nextInt(3)], 0.26f, 14);
            float x = 60 + i * 30 + range(r, -14, 14);
            float y = 430 - i * 42;
            float rx = range(r, 26, 48);
            float ry = range(r, 26, 44);
            canvas.drawOval(new RectF(x - rx, y - ry, x + rx, y + ry), paint);
        }
        fill(0xFFE6E9FF, 0.8f, 0);
        for (int i = 0; i < 260; i++) {
            float t = r.nextFloat();
            canvas.drawCircle(60 + t * 300 + 20 * (float) r.nextGaussian(),
                    430 - t * 420 + 16 * (float) r.nextGaussian(), range(r, 0.3f, 0.6f), paint);
        }
    }

    /** Luna con la parte iluminada de esa noche; no se dibuja si está bajo el horizonte. */
    private void moon() {
        if (split()) return;
        if (Float.isNaN(moment.moon)) return;
        float[] at = spot(moment.moon);
        float x = at[0];
        float y = at[1];
        float r = card ? 16 : 27;
        double k = Math.cos(2 * Math.PI * moment.phase); // 1 nueva, -1 llena
        glow(x, y, r * 2.6f, 0xFFB9C6FF, 0.1f + 0.4f * (float) (1 - k) / 2);
        fill(0xFF2A3566, 1, 0);
        canvas.drawCircle(x, y, r, paint);
        float ex = (float) Math.max(0.01, Math.abs(k) * r);
        Path lit = new Path();
        lit.arcTo(new RectF(x - r, y - r, x + r, y + r), -90, 180, true);
        lit.arcTo(new RectF(x - ex, y - r, x + ex, y + r), 90, k > 0 ? -180 : 180, false);
        lit.close();
        // En el sur se ve al revés que en el norte.
        boolean flip = moment.phase > 0.5f != moment.southern;
        canvas.saveLayer(null, null);
        fill(0xFFF6F3DF, 1, 0);
        canvas.save();
        if (flip) canvas.scale(-1, 1, x, y);
        canvas.drawPath(lit, paint);
        canvas.restore();
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        float[][] seas = {{-0.32f, -0.3f, 0.26f}, {0.22f, -0.42f, 0.17f}, {0.36f, 0.02f, 0.2f}, {-0.1f, 0.3f, 0.15f}, {-0.48f, 0.14f, 0.16f}};
        for (float[] c : seas) {
            fill(0xFFCFCBB4, 0.75f, 0);
            canvas.drawCircle(x + c[0] * r, y + c[1] * r, c[2] * r, paint);
        }
        paint.setXfermode(null);
        canvas.restore();
    }

    // ------------------------------------------------------------------ paisaje

    private void land(int far, int rock, int shade, int snow, float snowLine, int haze, float hazeAlpha, int... hills) {
        canvas.save();
        canvas.translate(0, -LIFT);
        fill(far, 1, 0);
        List<float[]> back = new ArrayList<>();
        back.add(new float[]{-20, 430});
        back.add(new float[]{W + 20, 436});
        canvas.drawPath(ground(rough(new Random(3), back, 30, 0.52f, 8)), paint);
        andes(rock, shade, snow, snowLine);
        band(500, 26, haze, hazeAlpha);
        for (int i = 0; i < hills.length; i++) {
            List<float[]> line = new ArrayList<>();
            float y = 515 + i * 62;
            line.add(new float[]{-20, y});
            line.add(new float[]{W + 20, y + 5});
            fill(hills[i], 1, 0);
            canvas.drawPath(ground(rough(new Random(20 + i), line, 26 - 4 * i, 0.45f, 7)), paint);
        }
        canvas.restore();
    }

    private void andes(int rock, int shade, int snow, float snowLine) {
        List<float[]> line = new ArrayList<>();
        Collections.addAll(line, PEAKS);
        line = rough(new Random(7), line, 11, 0.55f, 5);
        canvas.saveLayer(null, null);
        fill(rock, 1, 0);
        canvas.drawPath(ground(line), paint);
        // Nieve y sombras solo sobre la montaña ya dibujada.
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
        Random r = new Random(4);
        Path white = new Path();
        white.moveTo(W + 20, 280);
        white.lineTo(-20, 280);
        int n = 0;
        for (float x = -20; x < W + 25; x += range(r, 5, 11)) {
            white.lineTo(x, snowLine + range(r, -20, 20) + (n++ % 2 == 0 ? -13 : 13));
        }
        white.close();
        fill(snow, 1, 0);
        canvas.drawPath(white, paint);
        // Cara en sombra a la derecha de cada cumbre, y aristas menores.
        for (int i = 1; i < PEAKS.length - 1; i++) {
            if (PEAKS[i][1] < 445) face(r, line, PEAKS[i][0], shade, 170, 62, 0.55f);
        }
        for (int i = 6; i < line.size() - 6; i += 9) face(r, line, line.get(i)[0], shade, 70, 16, 0.3f);
        paint.setXfermode(null);
        canvas.restore();
    }

    private void face(Random r, List<float[]> line, float peakX, int color, float length, float width, float alpha) {
        float[] top = line.get(0);
        for (float[] p : line) {
            if (Math.abs(p[0] - peakX) < Math.abs(top[0] - peakX)) top = p;
        }
        float y0 = top[1] - 2;
        List<float[]> left = new ArrayList<>();
        float x = top[0];
        float y = y0;
        Path path = new Path();
        path.moveTo(x, y);
        while (y < y0 + length) {
            y += range(r, 7, 15);
            x += range(r, 0.2f, 1) * 1.35f + range(r, -7, 7);
            path.lineTo(x, y);
            left.add(new float[]{x, y});
        }
        for (int i = left.size() - 1; i >= 0; i--) {
            float[] p = left.get(i);
            path.lineTo(p[0] + width * (float) Math.pow((p[1] - y0) / length, 0.75) + range(r, -4, 4), p[1]);
        }
        path.close();
        fill(color, alpha, 0);
        canvas.drawPath(path, paint);
    }

    /** Pinos nevados al pie, para que la nieve no quede vacía. */
    private void pines() {
        Random r = new Random(6);
        for (int i = 0; i < 26; i++) {
            float x = range(r, -10, W + 10);
            float base = range(r, 610, 830);
            float h = 30 + (base - 600) * 0.32f;
            for (int k = 0; k < 4; k++) {
                float top = base - h + k * h * 0.22f;
                float half = h * (0.12f + 0.07f * k);
                tier(x, top, half, h * 0.34f, 0xFF4F6A7E);
                tier(x, top, half * 0.62f, h * 0.17f, 0xFFF4F8FB);
            }
        }
    }

    private void tier(float x, float top, float half, float height, int color) {
        Path p = new Path();
        p.moveTo(x, top);
        p.lineTo(x + half, top + height);
        p.lineTo(x - half, top + height);
        p.close();
        fill(color, 1, 0);
        canvas.drawPath(p, paint);
    }

    /** Quiebra la línea partiendo cada tramo al medio, cada vez con menos amplitud. */
    private static List<float[]> rough(Random r, List<float[]> line, float amp, float decay, int passes) {
        for (int n = 0; n < passes; n++) {
            List<float[]> next = new ArrayList<>(line.size() * 2);
            for (int i = 0; i < line.size() - 1; i++) {
                float[] a = line.get(i);
                float[] b = line.get(i + 1);
                next.add(a);
                next.add(new float[]{(a[0] + b[0]) / 2 + range(r, -0.12f, 0.12f) * (b[0] - a[0]),
                        (a[1] + b[1]) / 2 + range(r, -amp, amp)});
            }
            next.add(line.get(line.size() - 1));
            line = next;
            amp *= decay;
        }
        return line;
    }

    private static Path ground(List<float[]> line) {
        Path p = new Path();
        p.moveTo(-20, H + LIFT + 2);
        for (float[] at : line) p.lineTo(at[0], at[1]);
        p.lineTo(W + 20, H + LIFT + 2);
        p.close();
        return p;
    }

    private static float range(Random r, float from, float to) {
        return from + r.nextFloat() * (to - from);
    }

    private static int blend(int a, int b, float t) {
        return androidx.core.graphics.ColorUtils.blendARGB(a, b, t);
    }
}
