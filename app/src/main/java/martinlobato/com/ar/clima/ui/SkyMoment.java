package martinlobato.com.ar.clima.ui;

import android.text.format.DateUtils;

import java.util.Locale;

import martinlobato.com.ar.clima.data.Forecast;
import martinlobato.com.ar.clima.util.Moon;

/**
 * Dónde están el sol y la luna en un momento, para los cielos dibujados. Los recorridos van de 0
 * (salida) a 1 (puesta) y se redondean, para no redibujar el fondo a cada minuto.
 */
public final class SkyMoment {

    /** Media mañana, sin luna: para el resumen de un día o si no hay datos. */
    static final SkyMoment DEFAULT = new SkyMoment(0.35f, Float.NaN, 0.5f, true);

    /** El sol por ponerse: para la pantalla sin datos. */
    static final SkyMoment SUNSET = new SkyMoment(0.96f, Float.NaN, 0.5f, true);

    /** Recorrido del sol; sale un poco de 0..1 en el crepúsculo. */
    final float sun;
    /** Recorrido de la luna; NaN si está bajo el horizonte. */
    final float moon;
    /** Fase como la da {@link Moon.Phase#cycle}: 0 nueva, 0,5 llena. */
    final float phase;
    final boolean southern;

    SkyMoment(float sun, float moon, float phase, boolean southern) {
        this.sun = Math.round(Math.max(-0.1f, Math.min(1.1f, sun)) * 50) / 50f;
        this.moon = Float.isNaN(moon) ? moon : Math.round(moon * 25) / 25f;
        this.phase = (Math.round(phase * 30) % 30) / 30f;
        this.southern = southern;
    }

    public static SkyMoment now(Forecast f, long now) {
        int d = f.dayIndexAt(now);
        if (d < 0 || d >= f.daily.size()) return DEFAULT;
        long rise = f.daily.sunrise[d];
        long set = f.daily.sunset[d];
        // Sin salida o puesta (verano o invierno polar) queda a media altura.
        float sun = rise > 0 && set > rise ? (now - rise) / (float) (set - rise) : DEFAULT.sun;
        return new SkyMoment(sun, moonProgress(f.daily.time[d], now, f.latitude, f.longitude),
                (float) Moon.phase(now).cycle, f.latitude < 0);
    }

    /** Parte del recorrido de la luna ya hecha; NaN si todavía no salió o ya se puso. */
    static float moonProgress(long dayStart, long now, double latitude, double longitude) {
        long rise = 0;
        long lastSet = 0;
        long nextSet = Long.MAX_VALUE;
        // La luna suele salir un día y ponerse al siguiente.
        for (int day = -1; day <= 1; day++) {
            Moon.Times t = Moon.times(dayStart + day * DateUtils.DAY_IN_MILLIS, latitude, longitude);
            if (t.rise > 0 && t.rise <= now) rise = Math.max(rise, t.rise);
            if (t.set > 0 && t.set <= now) lastSet = Math.max(lastSet, t.set);
            if (t.set > now) nextSet = Math.min(nextSet, t.set);
        }
        if (rise == 0 || rise < lastSet || nextSet == Long.MAX_VALUE) return Float.NaN;
        return (now - rise) / (float) (nextSet - rise);
    }

    /** Distingue los dibujos de una misma escena; vacío si ahí no se ven ni el sol ni la luna. */
    String key(Scene scene) {
        switch (scene) {
            case DAY:
            case PARTLY:
            case DAWN:
            case DUSK:
                return String.format(Locale.ROOT, "_%.2f_%b", sun, southern);
            case NIGHT:
            case NIGHT_CLOUDY:
                return Float.isNaN(moon) ? "_nomoon"
                        : String.format(Locale.ROOT, "_%.2f_%.2f_%b", moon, phase, southern);
            default:
                return "";
        }
    }
}
