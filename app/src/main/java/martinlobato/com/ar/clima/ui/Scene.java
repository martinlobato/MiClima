package martinlobato.com.ar.clima.ui;

import android.content.Context;
import android.text.format.DateUtils;

import androidx.annotation.DrawableRes;

import martinlobato.com.ar.clima.Prefs;
import martinlobato.com.ar.clima.R;
import martinlobato.com.ar.clima.data.Forecast;

/**
 * Cielo que se muestra de fondo según el clima y la hora: una foto (o su versión
 * dibujada, {@link SceneArt}), el efecto que se anima encima y los tonos del "vidrio" de las
 * tarjetas: primero los de la foto y después los del dibujo. Salen del promedio de cada fondo y
 * las opacidades están calculadas para que el texto blanco quede en 4,5:1 o más: si se cambia un
 * fondo hay que recalcularlos.
 */
public enum Scene {
    DAY(R.drawable.sky_day, Effect.NONE,
            new Look(0xFF293D58, 0xFF0C131B, 0.36f, 0.66f, 0.38f),
            new Look(0xFF174862, 0xFF07161E, 0.12f, 0.82f, 0.33f)),
    PARTLY(R.drawable.sky_partly, Effect.NONE,
            new Look(0xFF03427A, 0xFF011426, 0.42f, 0.64f, 0.33f),
            new Look(0xFF1C475D, 0xFF09161D, 0.16f, 0.82f, 0.33f)),
    CLOUDY(R.drawable.sky_cloudy, Effect.NONE,
            new Look(0xFF384047, 0xFF111416, 0.56f, 0.78f, 0.38f),
            new Look(0xFF314549, 0xFF0F1617, 0.34f, 0.80f, 0.33f)),
    DAWN(R.drawable.sky_dawn, Effect.NONE,
            new Look(0xFF533F2D, 0xFF1A130E, 0.60f, 0.82f, 0.35f),
            new Look(0xFF363852, 0xFF11111A, 0.42f, 0.78f, 0.33f)),
    DUSK(R.drawable.sky_dusk, Effect.NONE,
            new Look(0xFF5F3B25, 0xFF1D120B, 0.42f, 0.70f, 0.38f),
            new Look(0xFF54214B, 0xFF1A0A17, 0.24f, 0.74f, 0.33f)),
    NIGHT(R.drawable.sky_night, Effect.NONE,
            new Look(0xFF24306A, 0xFF0B0F21, 0.12f, 0.50f, 0.20f),
            new Look(0xFF1E2A5A, 0xFF070D28, 0.12f, 0.74f, 0.33f)),
    NIGHT_CLOUDY(R.drawable.sky_night_cloudy, Effect.NONE,
            new Look(0xFF513C32, 0xFF19130F, 0.32f, 0.74f, 0.35f),
            new Look(0xFF222C54, 0xFF090F24, 0.12f, 0.74f, 0.33f)),
    RAIN(R.drawable.sky_rain, Effect.RAIN,
            new Look(0xFF2F4649, 0xFF0E1617, 0.52f, 0.76f, 0.28f),
            new Look(0xFF2C4251, 0xFF0E1519, 0.12f, 0.66f, 0.33f)),
    STORM(R.drawable.sky_storm, Effect.STORM,
            new Look(0xFF31404D, 0xFF0F1418, 0.44f, 0.68f, 0.40f),
            new Look(0xFF283662, 0xFF0C111F, 0.12f, 0.50f, 0.33f)),
    SNOW(R.drawable.sky_snow, Effect.SNOW,
            new Look(0xFF413D41, 0xFF141314, 0.58f, 0.78f, 0.45f),
            new Look(0xFF36404A, 0xFF111417, 0.42f, 0.82f, 0.33f)),
    FOG(R.drawable.sky_fog, Effect.FOG,
            new Look(0xFF464B2E, 0xFF16170E, 0.56f, 0.82f, 0.36f),
            new Look(0xFF384346, 0xFF111516, 0.40f, 0.76f, 0.33f));

    public enum Effect { NONE, RAIN, STORM, SNOW, FOG }

    /** Ventana alrededor de la salida y la puesta en la que se usa el cielo de esa hora. */
    static final long TWILIGHT_MS = 45 * DateUtils.MINUTE_IN_MILLIS;

    /** Tonos y opacidades que acompañan a un fondo; la foto y el dibujo tienen cada uno los suyos. */
    public static final class Look {
        /** Tono del vidrio y tono oscuro de los velos (opacos; la opacidad va aparte). */
        public final int glass;
        public final int dark;
        /** Velo sobre el fondo detrás de la temperatura. */
        public final float veil;
        /** Opacidad del tono del vidrio sobre el fondo desenfocado. */
        public final float glassAlpha;
        /** Desde qué altura (0..1) se recorta el fondo para las tarjetas de Lugares y los widgets. */
        public final float cropTop;

        Look(int glass, int dark, float veil, float glassAlpha, float cropTop) {
            this.glass = glass;
            this.dark = dark;
            this.veil = veil;
            this.glassAlpha = glassAlpha;
            this.cropTop = cropTop;
        }
    }

    @DrawableRes
    public final int photo;
    public final Effect effect;
    private final Look photoLook;
    private final Look artLook;

    Scene(int photo, Effect effect, Look photoLook, Look artLook) {
        this.photo = photo;
        this.effect = effect;
        this.photoLook = photoLook;
        this.artLook = artLook;
    }

    /** Tonos según el fondo elegido en Ajustes. */
    public Look look(Context context) {
        return look(Prefs.isSkyDrawn(context));
    }

    Look look(boolean drawn) {
        return drawn ? artLook : photoLook;
    }

    /**
     * Cielo para un código WMO. {@code sunrise}/{@code sunset} en 0 si no se conocen; con cielo
     * despejado o parcial, cerca de esas horas se muestra el amanecer o el atardecer.
     */
    public static Scene of(double code, boolean isDay, long time, long sunrise, long sunset) {
        int c = Double.isNaN(code) ? 3 : (int) code;
        if (c >= 95) return STORM;
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return SNOW;
        if (c >= 51) return RAIN;
        if (c == 45 || c == 48) return FOG;
        if (c <= 2) {
            if (sunrise > 0 && Math.abs(time - sunrise) <= TWILIGHT_MS) return DAWN;
            if (sunset > 0 && Math.abs(time - sunset) <= TWILIGHT_MS) return DUSK;
        }
        if (!isDay) return c <= 1 ? NIGHT : NIGHT_CLOUDY;
        return c <= 1 ? DAY : c == 2 ? PARTLY : CLOUDY;
    }

    /** Cielo de la hora en curso de un pronóstico (serie horaria). */
    public static Scene now(Forecast f, long now) {
        int h = f.hourIndexAt(now);
        int d = f.dayIndexAt(now);
        boolean hasDay = d >= 0 && d < f.daily.size();
        return of(f.hourly.code[h], f.hourly.isDay[h], now,
                hasDay ? f.daily.sunrise[d] : 0, hasDay ? f.daily.sunset[d] : 0);
    }

    /** Cielo que resume un día completo. */
    public static Scene ofDay(Forecast f, int day) {
        return of(f.daily.code[day], true, 0, 0, 0);
    }
}
