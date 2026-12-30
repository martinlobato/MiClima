package martinlobato.com.ar.clima.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import martinlobato.com.ar.clima.Prefs;
import martinlobato.com.ar.clima.R;

/**
 * Fondo de Inicio: la foto del cielo, el efecto del clima encima, un velo para que se lea el
 * texto y el "vidrio" de las tarjetas. Las tarjetas son transparentes: esta vista dibuja debajo
 * de cada una (las marcadas con {@code android:tag="@string/glass_tag"}) el pedazo de foto
 * desenfocada que le toca, así el vidrio acompaña el desplazamiento.
 */
public class SkyView extends View {

    private static final long FRAME_MS = 33;
    /** Se apaga en los tests para que las capturas sean siempre iguales. */
    public static boolean animationsEnabled = true;

    private final Paint photoPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint veilPaint = new Paint();
    private final Paint fadePaint = new Paint();
    private final Paint glassPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint alertPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** Degradé de alto 1 que se estira a cada tarjeta. */
    private final LinearGradient edgeShader =
            new LinearGradient(0, 0, 0, 1, 0x66FFFFFF, 0x24FFFFFF, Shader.TileMode.CLAMP);
    private final Matrix edgeMatrix = new Matrix();
    private final Matrix cover = new Matrix();
    private final Matrix glassMatrix = new Matrix();
    private final RectF rect = new RectF();
    private final SkyEffects effects;
    private final float density;
    private final float radius;
    private final float smallRadius;

    @Nullable
    private Scene scene;
    /** Tonos del fondo elegido en Ajustes (foto o dibujo); se leen al cambiar de escena. */
    private Scene.Look look;
    /** Fondo pedido, para descartar los que terminan de cargar tarde. */
    @Nullable
    private String wanted;
    @Nullable
    private ScenePhotos.Sky sky;
    /** Vista que recorta las tarjetas (el área desplazable) y tarjetas que llevan vidrio. */
    @Nullable
    private View viewport;
    private final List<View> panes = new ArrayList<>();
    private boolean running;
    /** 0 arriba de todo, 1 con la temperatura ya fuera de la vista. */
    private float scrolled;
    private long startedAt = SystemClock.uptimeMillis();
    private final Runnable nextFrame = this::invalidate;

    public SkyView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        radius = getResources().getDimension(R.dimen.radius_card);
        smallRadius = getResources().getDimension(R.dimen.radius_cell);
        effects = new SkyEffects(density);
        edgePaint.setStyle(Paint.Style.STROKE);
        edgePaint.setStrokeWidth(density);
        alertPaint.setColor(0xE05C3A00);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Nullable
    public Scene getScene() {
        return scene;
    }

    /** ¿Ya está cargada la foto de la escena pedida? */
    public boolean isReady() {
        return sky != null;
    }

    /** Escena sin sol ni luna en un lugar particular: la del resumen de un día. */
    public void setScene(Scene next) {
        setScene(next, SkyMoment.DEFAULT);
    }

    /** {@code moment} ubica el sol y la luna si el cielo es dibujado; con fotos no cambia nada. */
    public void setScene(final Scene next, final SkyMoment moment) {
        final boolean drawn = Prefs.isSkyDrawn(getContext());
        final String key = next.name() + drawn + (drawn ? moment.key(next) : "");
        if (key.equals(wanted)) return;
        wanted = key;
        boolean sameScene = next == scene;
        scene = next;
        look = next.look(drawn);
        ScenePhotos.Sky ready = ScenePhotos.cached(next, moment, drawn);
        if (ready != null) {
            show(ready);
            return;
        }
        // Si solo se movió el sol o la luna, queda el dibujo anterior hasta tener el nuevo.
        if (!sameScene) sky = null;
        invalidate();
        final Context app = getContext().getApplicationContext();
        ScenePhotos.async(() -> ScenePhotos.load(app, next, moment, drawn), loaded -> {
            if (key.equals(wanted)) show(loaded);
        });
    }

    private void show(ScenePhotos.Sky loaded) {
        sky = loaded;
        glassPaint.setShader(new BitmapShader(loaded.glass, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        updateGeometry();
        invalidate();
    }

    /**
     * Busca en {@code content} las tarjetas de vidrio. Llamar después de armar el contenido;
     * {@code viewport} es la vista que las recorta al desplazarse.
     */
    public void attachGlass(View viewport, ViewGroup content) {
        this.viewport = viewport;
        panes.clear();
        collect(content);
        invalidate();
    }

    private void collect(ViewGroup group) {
        String glass = getContext().getString(R.string.glass_tag);
        String alert = getContext().getString(R.string.glass_alert_tag);
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (glass.equals(child.getTag()) || alert.equals(child.getTag())) {
                panes.add(child);
            } else if (child instanceof ViewGroup) {
                collect((ViewGroup) child);
            }
        }
    }

    /** Cuánto se desplazó el contenido, en píxeles. */
    public void setScrolled(int scrollY) {
        scrolled = Math.max(0, Math.min(1f, scrollY / (320 * density)));
        invalidate();
    }

    /** Las animaciones corren solo con la página a la vista. */
    public void setRunning(boolean running) {
        this.running = running;
        if (running) invalidate();
        else removeCallbacks(nextFrame);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(nextFrame);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateGeometry();
    }

    private void updateGeometry() {
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0 || scene == null) return;
        if (sky != null) {
            fit(cover, sky.photo, w, h, look.cropTop);
            fit(glassMatrix, sky.glass, w, h, look.cropTop);
            glassPaint.getShader().setLocalMatrix(glassMatrix);
        }
        float veilEnd = Math.min(h, 460 * density);
        // En un encabezado bajo el texto cae sobre lo más cargado de la foto: necesita más velo.
        float veil = h < 460 * density ? Math.max(look.veil, look.glassAlpha) : look.veil;
        veilPaint.setShader(new LinearGradient(0, 0, 0, veilEnd,
                new int[]{ScenePhotos.withAlpha(look.dark, veil), ScenePhotos.withAlpha(look.dark, veil),
                        ScenePhotos.withAlpha(look.dark, 0)},
                new float[]{0, 0.78f, 1}, Shader.TileMode.CLAMP));
        fadePaint.setShader(new LinearGradient(0, h * 0.5f, 0, h,
                ScenePhotos.withAlpha(look.dark, 0), ScenePhotos.withAlpha(look.dark, 0.72f), Shader.TileMode.CLAMP));
    }

    /** Cubre {@code w}×{@code h} sin deformar, centrando lo que sobra. */
    private static void fit(Matrix matrix, Bitmap bitmap, int w, int h, float cropTop) {
        float scale = Math.max(w / (float) bitmap.getWidth(), h / (float) bitmap.getHeight());
        matrix.setScale(scale, scale);
        float extra = bitmap.getHeight() * scale - h;
        // En un encabezado apaisado se muestra la franja más linda de la foto, no el centro.
        float top = extra > h * 0.3f ? Math.min(extra, bitmap.getHeight() * scale * cropTop) : extra / 2f;
        matrix.postTranslate((w - bitmap.getWidth() * scale) / 2f, -top);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (scene == null) return;
        int w = getWidth();
        int h = getHeight();
        canvas.drawColor(look.dark);
        if (sky != null) canvas.drawBitmap(sky.photo, cover, photoPaint);
        boolean animate = running && animationsEnabled && SkyEffects.animated(scene.effect) && animatorsOn();
        // Con las animaciones del sistema apagadas queda un cuadro fijo, sin destello.
        float seconds = animate ? (SystemClock.uptimeMillis() - startedAt) / 1000f + 1.5f : 1.5f;
        // La niebla queda detrás del velo; gotas y copos, delante, para que se noten.
        boolean behind = scene.effect == Scene.Effect.FOG;
        if (behind) effects.draw(canvas, scene.effect, w, h, seconds);
        canvas.drawRect(0, 0, w, h, veilPaint);
        canvas.drawRect(0, h * 0.5f, w, h, fadePaint);
        // Al desplazar, la foto se apaga para que se lean los títulos que van sin tarjeta.
        if (scrolled > 0) canvas.drawColor(ScenePhotos.withAlpha(look.dark, 0.6f * scrolled));
        if (!behind) effects.draw(canvas, scene.effect, w, h, seconds);
        drawPanes(canvas);
        if (animate) {
            removeCallbacks(nextFrame);
            postDelayed(nextFrame, FRAME_MS);
        }
    }

    private static boolean animatorsOn() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled();
    }

    private void drawPanes(Canvas canvas) {
        if (viewport == null || panes.isEmpty()) return;
        canvas.save();
        int[] base = offsetInParent(viewport);
        canvas.clipRect(base[0], base[1], base[0] + viewport.getWidth(), base[1] + viewport.getHeight());
        String alertTag = getContext().getString(R.string.glass_alert_tag);
        String cellTag = getContext().getString(R.string.glass_tag);
        for (View pane : panes) {
            if (!pane.isShown() || pane.getWidth() == 0) continue;
            int[] at = offsetInParent(pane);
            if (at[1] + pane.getHeight() < 0 || at[1] > getHeight()) continue;
            float half = density / 2f;
            rect.set(at[0] + half, at[1] + half, at[0] + pane.getWidth() - half, at[1] + pane.getHeight() - half);
            float r = pane.getId() == R.id.cellRoot && cellTag.equals(pane.getTag()) ? smallRadius : radius;
            if (sky != null) canvas.drawRoundRect(rect, r, r, glassPaint);
            if (alertTag.equals(pane.getTag())) {
                canvas.drawRoundRect(rect, r, r, alertPaint);
                edgePaint.setShader(null);
                edgePaint.setColor(0x99FFD55E);
            } else {
                // Borde más claro arriba, como si la luz viniera del cielo.
                edgePaint.setColor(0xFFFFFFFF);
                edgeMatrix.setScale(1, rect.height());
                edgeMatrix.postTranslate(0, rect.top);
                edgeShader.setLocalMatrix(edgeMatrix);
                edgePaint.setShader(edgeShader);
            }
            canvas.drawRoundRect(rect, r, r, edgePaint);
        }
        canvas.restore();
    }

    /** Posición de {@code view} respecto de esta vista (ambas comparten el contenedor de la página). */
    private int[] offsetInParent(View view) {
        int x = 0;
        int y = 0;
        View v = view;
        while (v != null && v != getParent()) {
            x += v.getLeft() + Math.round(v.getTranslationX());
            y += v.getTop() + Math.round(v.getTranslationY());
            if (!(v.getParent() instanceof View)) break;
            v = (View) v.getParent();
            x -= v.getScrollX();
            y -= v.getScrollY();
        }
        return new int[]{x - getLeft(), y - getTop()};
    }
}
