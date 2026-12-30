package martinlobato.com.ar.clima.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Instant;

/** Recorrido de la luna en Santiago, con sus fases reales. */
public class SkyMomentTest {

    private static final double LAT = -33.45;
    private static final double LON = -70.67;

    private static float moonAt(String midnight, String time) {
        return SkyMoment.moonProgress(Instant.parse(midnight).toEpochMilli(),
                Instant.parse(time).toEpochMilli(), LAT, LON);
    }

    @Test
    public void fullMoonIsHighAtMidnightAndNewMoonIsNotUp() {
        // Luna llena del 3/1/2026: a la 1 de la mañana (UTC-3) va por la mitad del recorrido.
        float full = moonAt("2026-01-03T03:00:00Z", "2026-01-03T04:00:00Z");
        assertTrue("llena " + full, full > 0.3f && full < 0.7f);
        // Luna nueva del 18/1/2026: de noche no se ve.
        assertTrue(Float.isNaN(moonAt("2026-01-18T03:00:00Z", "2026-01-18T04:30:00Z")));
        // Al mediodía la luna llena está bajo el horizonte.
        assertTrue(Float.isNaN(moonAt("2026-01-03T03:00:00Z", "2026-01-03T16:00:00Z")));
    }

    @Test
    public void onlyRedrawsWhenSomethingVisibleMoves() {
        SkyMoment a = new SkyMoment(0.40f, 0.5f, 0.5f, true);
        SkyMoment b = new SkyMoment(0.404f, 0.5f, 0.5f, true);
        SkyMoment c = new SkyMoment(0.50f, 0.5f, 0.25f, true);
        assertEquals(a.key(Scene.DAY), b.key(Scene.DAY));
        assertNotEquals(a.key(Scene.DAY), c.key(Scene.DAY));
        assertNotEquals(a.key(Scene.NIGHT), c.key(Scene.NIGHT));
        assertEquals(a.key(Scene.RAIN), c.key(Scene.RAIN));
    }
}
