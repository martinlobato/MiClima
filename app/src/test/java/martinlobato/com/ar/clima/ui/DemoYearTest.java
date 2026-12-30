package martinlobato.com.ar.clima.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.TimeZone;

/** Libreto y reloj de la demo, desde el 30/12/2026 en Santiago. */
public class DemoYearTest {

    private static final long NOW = Instant.parse("2026-12-30T15:00:00Z").toEpochMilli();
    private final DemoYear year = new DemoYear(NOW, -33.45, -70.67, TimeZone.getTimeZone("America/Santiago"));

    @Test
    public void sunMatchesTheRealTimes() {
        // Santiago, 30/12: sale 6:36 y se pone 20:55. En julio, 7:46 y 17:50.
        assertEquals(6.6, year.sunrise(0), 0.2);
        assertEquals(20.9, year.sunset(0), 0.2);
        assertEquals(7.75, year.sunrise(188), 0.25);
        assertEquals(17.85, year.sunset(188), 0.25);
    }

    @Test
    public void skyNeverJumpsAndTheYearShowsEveryScene() {
        Set<Scene> seen = EnumSet.noneOf(Scene.class);
        DemoYear.Frame before = year.frame(0);
        double step = 0.1 / 24;
        for (double t = step; t < DemoYear.DAYS; t += step) {
            DemoYear.Frame f = year.frame(t);
            seen.add(f.main());
            // Lo visible cambia de a poco: o sigue el mismo fundido, o empieza otro desde lo que se veía.
            float moved = f.from == before.from && f.to == before.to ? Math.abs(f.mix - before.mix)
                    : (before.from == before.to ? before.to : before.mix > 0.8f ? before.to : before.from) == f.from
                    ? f.mix : 1;
            if (f.from == f.to && (before.mix > 0.8f ? before.to : before.from) == f.to) moved = 0;
            assertTrue("salto en " + t + ": " + before.to + " → " + f.from + "/" + f.to, moved < 0.3f);
            before = f;
        }
        assertEquals(EnumSet.allOf(Scene.class), seen);
    }

    @Test
    public void snowOnlyInWinter() {
        DemoYear north = new DemoYear(NOW, 40.4, -3.7, TimeZone.getTimeZone("Europe/Madrid"));
        int snow = 0;
        for (int d = 0; d < DemoYear.DAYS; d++) {
            if (year.weather(d) == DemoYear.Weather.SNOW) {
                assertTrue(year.isWinter(d));
                snow++;
            }
        }
        assertTrue(snow > 15);
        assertTrue(north.isWinter(0) && !year.isWinter(0));
        assertTrue(year.isWinter(188) && !north.isWinter(188));
    }

    @Test
    public void speedsLastWhatTheySay() {
        assertEquals(DemoYear.DAYS * 6 / 4f, secondsForAYear(4, null), 1);
        assertEquals(DemoYear.DAYS * 6 / 16f, secondsForAYear(16, null), 1);
        // En el minuto también se ven todos los cielos.
        Set<Scene> seen = EnumSet.noneOf(Scene.class);
        assertEquals(60, secondsForAYear(0, seen), 4);
        assertEquals(EnumSet.allOf(Scene.class), seen);
    }

    private float secondsForAYear(int speed, Set<Scene> seen) {
        DemoClock clock = new DemoClock();
        clock.speed = speed;
        int frames = 0;
        double last;
        do {
            last = clock.time;
            clock.advance(1 / 60f);
            if (seen != null) seen.add(year.frame(clock.time).main());
            frames++;
        } while (clock.time > last);
        return frames / 60f;
    }
}
