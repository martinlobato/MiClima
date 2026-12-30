package martinlobato.com.ar.clima.ui;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;

import java.util.EnumMap;
import java.util.Map;

/**
 * Cielo de la demo, redibujado en cada cuadro. Pintar una escena entera tarda demasiado, así que se
 * preparan una vez dos capas por escena (lo que va detrás del sol o la luna y lo que va delante) y
 * en cada cuadro solo se mueve el astro entre ellas.
 */
public class DemoSkyView extends View {

    private static final class Layers {
        Bitmap back;
        /** Null en las escenas sin sol ni luna. */
        Bitmap front;
        /** Sol de la escena; null si lleva luna o nada. */
        Bitmap sun;
    }

    /** Primero las del comienzo; el resto se prepara mientras corre. */
    private static final Scene[] ORDER = {Scene.NIGHT, Scene.NIGHT_CLOUDY, Scene.DAWN, Scene.DAY, Scene.DUSK,
            Scene.PARTLY, Scene.CLOUDY, Scene.RAIN, Scene.FOG, Scene.STORM, Scene.SNOW};

    private final Map<Scene, Layers> layers = new EnumMap<>(Scene.class);
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint veil = new Paint();
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF();
    private final SkyEffects effects;
    private final int layerWidth;
    private boolean southern = true;
    @Nullable
    private DemoYear.Frame frame;
    /** Cuadro anterior a un salto de fecha: se va fundiendo para que no haya un corte. */
    @Nullable
    private DemoYear.Frame leaving;
    private float leavingAlpha;
    private float seconds;
    private Bitmap moon;
    private int moonStep = -1;
    private boolean started;
    private boolean released;

    public DemoSkyView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        effects = new SkyEffects(getResources().getDisplayMetrics().density);
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        // Las once escenas ocupan unos 50 MB a este ancho; con poca memoria, la mitad de grande.
        layerWidth = am != null && am.getMemoryClass() < 192 ? 270 : 540;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Empieza a preparar las capas en segundo plano. */
    void start(boolean southern) {
        this.southern = southern;
        if (started) return;
        started = true;
        for (final Scene scene : ORDER) {
            ScenePhotos.async(() -> released ? null : build(scene), done -> {
                if (done == null || released) return;
                layers.put(scene, done);
                invalidate();
            });
        }
    }

    void release() {
        released = true;
        layers.clear();
    }

    private Layers build(Scene scene) {
        Layers out = new Layers();
        out.back = SceneArt.layer(scene, layerWidth, false);
        if (hasSun(scene) || hasMoon(scene)) out.front = SceneArt.layer(scene, layerWidth, true);
        if (hasSun(scene)) out.sun = SceneArt.body(scene, 0.5f, true, layerWidth);
        return out;
    }

    private static boolean hasSun(Scene s) {
        return s == Scene.DAY || s == Scene.PARTLY || s == Scene.DAWN || s == Scene.DUSK;
    }

    private static boolean hasMoon(Scene s) {
        return s == Scene.NIGHT || s == Scene.NIGHT_CLOUDY;
    }

    /** ¿Están preparadas las escenas de ese cuadro? Si no, el reloj tiene que esperar. */
    boolean isReady(DemoYear.Frame f) {
        return layers.containsKey(f.from) && layers.containsKey(f.to);
    }

    /** {@code jump}: el cuadro no sigue al anterior; se funde en vez de cortar. */
    void show(DemoYear.Frame next, boolean jump, float elapsed) {
        if (jump && frame != null && leaving == null) {
            leaving = frame;
            leavingAlpha = 1;
        }
        leavingAlpha -= elapsed / 0.4f;
        if (leavingAlpha <= 0) leaving = null;
        seconds += elapsed;
        frame = next;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (frame == null || !isReady(frame)) {
            canvas.drawColor(Scene.NIGHT.look(true).dark);
            return;
        }
        draw(canvas, frame);
        if (leaving != null && isReady(leaving)) {
            canvas.saveLayerAlpha(0, 0, getWidth(), getHeight(), Math.round(255 * leavingAlpha));
            draw(canvas, leaving);
            canvas.restore();
        }
    }

    private void draw(Canvas canvas, DemoYear.Frame f) {
        int w = getWidth();
        int h = getHeight();
        if (f.mix < 1) drawScene(canvas, f.from, f);
        if (f.mix > 0) {
            if (f.mix < 1) canvas.saveLayerAlpha(0, 0, w, h, Math.round(255 * f.mix));
            drawScene(canvas, f.to, f);
            if (f.mix < 1) canvas.restore();
        }
        // Mismo velo que en Inicio, para que se lean los datos de arriba.
        Scene.Look a = f.from.look(true);
        Scene.Look b = f.to.look(true);
        int dark = ColorUtils.blendARGB(a.dark, b.dark, f.mix);
        float alpha = a.veil + (b.veil - a.veil) * f.mix;
        float end = Math.min(h, 460 * getResources().getDisplayMetrics().density);
        veil.setShader(new LinearGradient(0, 0, 0, end, new int[]{ScenePhotos.withAlpha(dark, alpha),
                ScenePhotos.withAlpha(dark, alpha), ScenePhotos.withAlpha(dark, 0)},
                new float[]{0, 0.78f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, end, veil);
    }

    private void drawScene(Canvas canvas, Scene scene, DemoYear.Frame f) {
        Layers l = layers.get(scene);
        int w = getWidth();
        int h = getHeight();
        float scale = Math.max(w / (float) l.back.getWidth(), h / (float) l.back.getHeight());
        float dx = (w - l.back.getWidth() * scale) / 2f;
        float dy = (h - l.back.getHeight() * scale) / 2f;
        matrix.setScale(scale, scale);
        matrix.postTranslate(dx, dy);
        canvas.drawBitmap(l.back, matrix, paint);
        float unit = scale * l.back.getWidth() / SceneArt.W;
        if (l.sun != null) {
            drawBody(canvas, l.sun, SceneArt.spot(Math.max(-0.15f, Math.min(1.15f, f.sun)), southern, false), unit, dx, dy);
        } else if (hasMoon(scene) && !Float.isNaN(f.moon)) {
            drawBody(canvas, moon(f.phase), SceneArt.spot(f.moon, southern, false), unit, dx, dy);
        }
        if (l.front != null) canvas.drawBitmap(l.front, matrix, paint);
        effects.draw(canvas, scene.effect, w, h, seconds);
    }

    private void drawBody(Canvas canvas, Bitmap body, float[] at, float unit, float dx, float dy) {
        float half = SceneArt.BODY_HALF * unit;
        float x = dx + at[0] * unit;
        float y = dy + at[1] * unit;
        rect.set(x - half, y - half, x + half, y + half);
        canvas.drawBitmap(body, null, rect, paint);
    }

    private Bitmap moon(float phase) {
        int step = Math.round(phase * 30) % 30;
        if (step != moonStep) {
            moonStep = step;
            moon = SceneArt.body(Scene.NIGHT, step / 30f, southern, 390);
        }
        return moon;
    }
}
