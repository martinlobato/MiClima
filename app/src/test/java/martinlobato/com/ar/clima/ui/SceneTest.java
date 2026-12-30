package martinlobato.com.ar.clima.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.text.format.DateUtils;

import org.junit.Test;

/** Qué cielo corresponde a cada clima y hora. */
public class SceneTest {

    private static final long SUNRISE = 1_000_000_000_000L;
    private static final long SUNSET = SUNRISE + 13 * DateUtils.HOUR_IN_MILLIS;
    private static final long NOON = SUNRISE + 6 * DateUtils.HOUR_IN_MILLIS;
    private static final long NIGHT = SUNSET + 4 * DateUtils.HOUR_IN_MILLIS;

    private static Scene at(int code, boolean day, long time) {
        return Scene.of(code, day, time, SUNRISE, SUNSET);
    }

    @Test
    public void weatherCodes() {
        assertEquals(Scene.DAY, at(0, true, NOON));
        assertEquals(Scene.PARTLY, at(2, true, NOON));
        assertEquals(Scene.CLOUDY, at(3, true, NOON));
        assertEquals(Scene.FOG, at(45, true, NOON));
        assertEquals(Scene.RAIN, at(51, true, NOON));
        assertEquals(Scene.RAIN, at(81, false, NIGHT));
        assertEquals(Scene.SNOW, at(73, true, NOON));
        assertEquals(Scene.SNOW, at(86, true, NOON));
        assertEquals(Scene.STORM, at(95, false, NIGHT));
        assertEquals(Scene.CLOUDY, Scene.of(Double.NaN, true, NOON, 0, 0));
    }

    @Test
    public void nightAndTwilight() {
        assertEquals(Scene.NIGHT, at(1, false, NIGHT));
        assertEquals(Scene.NIGHT_CLOUDY, at(3, false, NIGHT));
        assertEquals(Scene.DAWN, at(0, false, SUNRISE - 20 * DateUtils.MINUTE_IN_MILLIS));
        assertEquals(Scene.DUSK, at(2, true, SUNSET - 40 * DateUtils.MINUTE_IN_MILLIS));
        assertEquals(Scene.DAY, at(0, true, SUNSET - 50 * DateUtils.MINUTE_IN_MILLIS));
        // Nublado o con lluvia no hay atardecer que mostrar.
        assertEquals(Scene.CLOUDY, at(3, true, SUNSET));
        assertEquals(Scene.RAIN, at(61, true, SUNSET));
    }

    @Test
    public void whiteTextIsReadableOnGlass() {
        // Peor caso: vidrio sobre una zona blanca de la foto; el tono solo ya debe dejar margen.
        for (Scene s : Scene.values()) {
            for (boolean drawn : new boolean[]{false, true}) {
                assertTrue(s.name(), 1.05 / (luminance(s.look(drawn).glass) + 0.05) >= 4.5);
            }
        }
    }

    private static double luminance(int color) {
        double[] weights = {0.2126, 0.7152, 0.0722};
        double out = 0;
        for (int i = 0; i < 3; i++) {
            double c = ((color >> (16 - 8 * i)) & 0xFF) / 255.0;
            out += weights[i] * (c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4));
        }
        return out;
    }
}
