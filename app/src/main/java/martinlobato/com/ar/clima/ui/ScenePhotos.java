package martinlobato.com.ar.clima.ui;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.util.LruCache;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.core.graphics.ColorUtils;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import martinlobato.com.ar.clima.Prefs;
import martinlobato.com.ar.clima.util.BackgroundExecutor;

/**
 * Fondos de {@link Scene} (foto o dibujo) listos para usar, con caché en memoria: el completo, su copia
 * desenfocada y teñida (el "vidrio" de las tarjetas) y el recorte apaisado con velo que usan
 * Lugares, el detalle de día y los widgets.
 */
public final class ScenePhotos {

    /** Foto y vidrio de una escena. */
    public static final class Sky {
        public final Bitmap photo;
        /** Copia chica, desenfocada y con el tono del vidrio ya aplicado. */
        public final Bitmap glass;

        Sky(Bitmap photo, Bitmap glass) {
            this.photo = photo;
            this.glass = glass;
        }
    }

    /** Ancho de las fotos en drawable-nodpi; los dibujos se hacen igual. */
    private static final int FULL_WIDTH = 1080;
    private static final int GLASS_WIDTH = 72;
    /** Alto del recorte de tarjeta respecto de su ancho. */
    private static final float CARD_RATIO = 0.52f;

    private static final LruCache<String, Sky> SKIES = new LruCache<String, Sky>(
            (int) Math.min(48L << 20, Runtime.getRuntime().maxMemory() / 6)) {
        @Override
        protected int sizeOf(@NonNull String key, @NonNull Sky value) {
            return value.photo.getByteCount() + value.glass.getByteCount();
        }
    };
    private static final LruCache<String, Bitmap> CARDS = new LruCache<>(Scene.values().length);

    /** Cola propia: la de BackgroundExecutor puede estar esperando a la red. */
    private static final ExecutorService DECODER = Executors.newSingleThreadExecutor();

    private ScenePhotos() {
    }

    /** La foto y el dibujo de una escena se guardan por separado. */
    private static String key(Scene scene, SkyMoment moment, boolean drawn) {
        return drawn ? scene.name() + "_drawn" + moment.key(scene) : scene.name();
    }

    /** Prepara una foto en segundo plano y la entrega en el hilo principal. */
    static <T> void async(BackgroundExecutor.Task<T> task, BackgroundExecutor.Result<T> callback) {
        DECODER.execute(() -> {
            final T value = task.run();
            BackgroundExecutor.runOnMain(() -> callback.onResult(value));
        });
    }

    /** Miniatura de la foto tal como se usa en la app. */
    @WorkerThread
    static Bitmap thumbnail(Context context, Scene scene) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        options.inSampleSize = 4;
        return tinted(BitmapFactory.decodeResource(context.getResources(), scene.photo, options), scene);
    }

    /** La escena si ya está en memoria (para dibujar sin parpadeo); null si hay que cargarla. */
    @Nullable
    static Sky cached(Scene scene, SkyMoment moment, boolean drawn) {
        return SKIES.get(key(scene, moment, drawn));
    }

    @WorkerThread
    static Sky load(Context context, Scene scene, SkyMoment moment, boolean drawn) {
        Sky sky = SKIES.get(key(scene, moment, drawn));
        if (sky != null) return sky;
        Resources res = context.getResources();
        // En pantallas angostas alcanza con la mitad de la resolución.
        Bitmap photo = background(context, scene, moment, drawn,
                res.getDisplayMetrics().widthPixels <= 600 ? 2 : 1, false);
        sky = new Sky(photo, glass(photo, scene.look(drawn)));
        SKIES.put(key(scene, moment, drawn), sky);
        return sky;
    }

    /** Recorte apaisado de la foto con un velo oscuro, para poner texto blanco encima. */
    @WorkerThread
    public static Bitmap card(Context context, Scene scene, SkyMoment moment) {
        boolean drawn = Prefs.isSkyDrawn(context);
        Bitmap card = CARDS.get(key(scene, moment, drawn));
        if (card != null) return card;
        Scene.Look look = scene.look(drawn);
        Bitmap photo = background(context, scene, moment, drawn, 2, true);
        int w = photo.getWidth();
        int h = Math.round(w * CARD_RATIO);
        int top = Math.min(photo.getHeight() - h, Math.round(photo.getHeight() * look.cropTop));
        card = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(card);
        canvas.drawBitmap(photo, new Rect(0, top, w, top + h), new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
        Paint veil = new Paint();
        // El velo cubre lo que le falta a la foto para dar contraste: más en las fotos claras.
        float strong = Math.min(0.88f, look.glassAlpha + 0.1f);
        veil.setShader(new LinearGradient(0, 0, w, 0,
                withAlpha(look.dark, strong), withAlpha(look.dark, look.glassAlpha), Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, veil);
        CARDS.put(key(scene, moment, drawn), card);
        return card;
    }

    /** Fondo completo, foto o dibujo, a 1/{@code sample} del tamaño original. */
    private static Bitmap background(Context context, Scene scene, SkyMoment moment, boolean drawn,
                                     int sample, boolean card) {
        if (drawn) return SceneArt.paint(scene, moment, FULL_WIDTH / sample, card);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false;
        options.inSampleSize = sample;
        return tinted(BitmapFactory.decodeResource(context.getResources(), scene.photo, options), scene);
    }

    static int withAlpha(int color, float alpha) {
        return ColorUtils.setAlphaComponent(color, Math.round(255 * Math.max(0, Math.min(1, alpha))));
    }

    /** La foto de tormenta se enfría para que no parezca un día de playa. */
    private static Bitmap tinted(Bitmap photo, Scene scene) {
        if (scene != Scene.STORM) return photo;
        Bitmap out = Bitmap.createBitmap(photo.getWidth(), photo.getHeight(), Bitmap.Config.ARGB_8888);
        Paint paint = new Paint();
        paint.setColorFilter(new LightingColorFilter(Color.rgb(158, 189, 242), 0));
        new Canvas(out).drawBitmap(photo, 0, 0, paint);
        photo.recycle();
        return out;
    }

    /**
     * Desenfoque barato: se achica muchísimo, se promedia y después se estira al dibujar. Sirve en
     * cualquier versión de Android porque el fondo no se mueve.
     */
    private static Bitmap glass(Bitmap photo, Scene.Look look) {
        int w = GLASS_WIDTH;
        int h = Math.max(1, Math.round(w * photo.getHeight() / (float) photo.getWidth()));
        Bitmap small = photo;
        while (small.getWidth() / 2 > w) {
            small = Bitmap.createScaledBitmap(small, small.getWidth() / 2, small.getHeight() / 2, true);
        }
        small = Bitmap.createScaledBitmap(small, w, h, true);
        int[] px = new int[w * h];
        small.getPixels(px, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 3; pass++) {
            px = boxBlur(px, w, h, 3);
            // Transpone para desenfocar también en vertical con el mismo recorrido.
            px = boxBlur(transpose(px, w, h), h, w, 3);
            px = transpose(px, h, w);
        }
        for (int i = 0; i < px.length; i++) {
            px[i] = ColorUtils.blendARGB(px[i] | 0xFF000000, look.glass, look.glassAlpha);
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }

    private static int[] transpose(int[] px, int w, int h) {
        int[] out = new int[px.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) out[x * h + y] = px[y * w + x];
        }
        return out;
    }

    private static int[] boxBlur(int[] px, int w, int h, int radius) {
        int[] out = new int[px.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int r = 0;
                int g = 0;
                int b = 0;
                int n = 0;
                for (int k = Math.max(0, x - radius); k <= Math.min(w - 1, x + radius); k++) {
                    int c = px[y * w + k];
                    r += Color.red(c);
                    g += Color.green(c);
                    b += Color.blue(c);
                    n++;
                }
                out[y * w + x] = Color.rgb(r / n, g / n, b / n);
            }
        }
        return out;
    }
}
