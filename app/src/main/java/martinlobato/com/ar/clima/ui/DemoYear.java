package martinlobato.com.ar.clima.ui;

import java.util.Calendar;
import java.util.TimeZone;

import martinlobato.com.ar.clima.util.Moon;

/**
 * Un año inventado para la demo de los dibujos, desde una fecha y en un lugar. El sol y la luna son
 * los de verdad; el clima y la temperatura, un libreto fijo que pasa por todos los cielos.
 * El tiempo se mide en días desde el comienzo: 1,5 es el mediodía del segundo día.
 */
final class DemoYear {

    enum Weather { CLEAR, PARTLY, CLOUDY, RAIN, STORM, SNOW, FOG }

    /** Lo que se dibuja en un instante: {@code to} se funde sobre {@code from} según {@code mix}. */
    static final class Frame {
        Scene from;
        Scene to;
        float mix;
        float sun;
        /** NaN si la luna está bajo el horizonte. */
        float moon;
        float phase;

        /** La escena que más se ve. */
        Scene main() {
            return mix < 0.5f ? from : to;
        }
    }

    static final int DAYS = 365;
    /** Los largos no son múltiplos del salto de {@link DemoClock}: así también pasan todos por ahí. */
    private static final Weather[] USUAL = {Weather.CLEAR, Weather.PARTLY, Weather.CLEAR, Weather.CLOUDY,
            Weather.RAIN, Weather.PARTLY, Weather.CLEAR, Weather.FOG, Weather.CLEAR, Weather.PARTLY,
            Weather.STORM, Weather.CLEAR, Weather.PARTLY};
    private static final Weather[] WINTER = {Weather.CLEAR, Weather.CLOUDY, Weather.SNOW, Weather.PARTLY,
            Weather.FOG, Weather.SNOW, Weather.RAIN};
    /** Duración de cada fundido, en horas. */
    private static final float FADE = 0.8f;
    private static final long DAY_MS = 86_400_000L;

    private final long firstDay; // medianoche UTC de la fecha de comienzo
    private final double latitude;
    private final double longitude;
    private final TimeZone zone;
    private final Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));

    DemoYear(long now, double latitude, double longitude, TimeZone zone) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.zone = zone;
        long local = now + zone.getOffset(now);
        firstDay = local - Math.floorMod(local, DAY_MS);
    }

    boolean southern() {
        return latitude < 0;
    }

    /** Fecha del día, como medianoche UTC: formatearla en UTC. */
    long date(int day) {
        return firstDay + day * DAY_MS;
    }

    /** Instante real de la medianoche local de ese día. */
    private long midnight(int day) {
        return date(day) - zone.getOffset(date(day));
    }

    private int field(int day, int field) {
        utc.setTimeInMillis(date(day));
        return utc.get(field);
    }

    boolean isWinter(int day) {
        int month = field(day, Calendar.MONTH);
        return southern() ? month >= Calendar.JUNE && month <= Calendar.AUGUST
                : month == Calendar.DECEMBER || month <= Calendar.FEBRUARY;
    }

    Weather weather(int day) {
        Weather[] list = isWinter(day) ? WINTER : USUAL;
        return list[Math.floorMod(day, list.length)];
    }

    // ------------------------------------------------------------------ sol

    /** Medio día de luz, en horas. Cerca de los polos se acota para que siempre haya día y noche. */
    private float halfDay(int day) {
        double tilt = Math.toRadians(-23.44) * Math.cos(2 * Math.PI * (field(day, Calendar.DAY_OF_YEAR) + 10) / 365);
        double cos = -Math.tan(Math.toRadians(latitude)) * Math.tan(tilt);
        return (float) (Math.acos(Math.max(-0.75, Math.min(0.75, cos))) * 12 / Math.PI) + 0.06f;
    }

    private float noon(int day) {
        float noon = (float) (12 + zone.getOffset(date(day)) / 3_600_000.0 - longitude / 15);
        // Una zona horaria que no es la del lugar no puede correr la noche al mediodía.
        return Math.max(11, Math.min(14.5f, noon));
    }

    float sunrise(int day) {
        return noon(day) - halfDay(day);
    }

    float sunset(int day) {
        return noon(day) + halfDay(day);
    }

    // ------------------------------------------------------------------ cielo

    private Scene night(int day) {
        Weather w = weather(day);
        return w == Weather.CLEAR || w == Weather.PARTLY ? Scene.NIGHT : Scene.NIGHT_CLOUDY;
    }

    /** Cambios de cielo de un día: hora del centro del fundido y escena que entra. */
    private Object[] changes(int day) {
        float rise = sunrise(day);
        float set = sunset(day);
        Scene tonight = night(day + 1);
        switch (weather(day)) {
            case CLOUDY:
                return new Object[]{rise, Scene.CLOUDY, set, tonight};
            case RAIN:
                return new Object[]{rise, Scene.RAIN, set, tonight};
            case SNOW:
                return new Object[]{rise, Scene.SNOW, set, tonight};
            case STORM:
                return new Object[]{rise - 0.7f, Scene.DAWN, rise + 1.1f, Scene.PARTLY,
                        stormStart(day), Scene.STORM, set, tonight};
            case FOG:
                return new Object[]{rise, Scene.FOG, noon(day) - 0.5f, Scene.DAY,
                        set - 1.1f, Scene.DUSK, set + 0.7f, tonight};
            default:
                return new Object[]{rise - 0.7f, Scene.DAWN,
                        rise + 1.1f, weather(day) == Weather.CLEAR ? Scene.DAY : Scene.PARTLY,
                        set - 1.1f, Scene.DUSK, set + 0.7f, tonight};
        }
    }

    private float stormStart(int day) {
        return noon(day) + 1.5f;
    }

    Frame frame(double time) {
        int day = (int) Math.floor(time);
        float hour = (float) (time - day) * 24;
        Frame f = new Frame();
        f.from = f.to = night(day);
        Object[] changes = changes(day);
        for (int i = 0; i < changes.length; i += 2) {
            float start = (Float) changes[i] - FADE / 2;
            if (hour < start) break;
            f.from = f.to;
            f.to = (Scene) changes[i + 1];
            f.mix = Math.min(1, (hour - start) / FADE);
        }
        if (f.from == f.to) f.mix = 0;
        float rise = sunrise(day);
        f.sun = (hour - rise) / (sunset(day) - rise);
        long now = midnight(day) + Math.round(hour * 3_600_000d);
        f.moon = SkyMoment.moonProgress(midnight(day), now, latitude, longitude);
        f.phase = (float) moonPhase(time).cycle;
        return f;
    }

    Moon.Phase moonPhase(double time) {
        int day = (int) Math.floor(time);
        return Moon.phase(midnight(day) + Math.round((time - day) * DAY_MS));
    }

    // ------------------------------------------------------------------ temperatura

    double max(int day) {
        Weather w = weather(day);
        if (w == Weather.SNOW) return 1;
        return mean(day) + (w == Weather.CLEAR ? 7 : w == Weather.PARTLY || w == Weather.STORM ? 6 : 2);
    }

    double min(int day) {
        Weather w = weather(day);
        if (w == Weather.SNOW) return -4;
        return mean(day) - (w == Weather.CLEAR || w == Weather.PARTLY ? 6 : 3);
    }

    /** Media de la época: más fría cuanto más lejos del ecuador, con enero o julio en el pico. */
    private double mean(int day) {
        double lat = Math.abs(latitude);
        double season = Math.cos(2 * Math.PI * (field(day, Calendar.DAY_OF_YEAR) - 15) / 365) * (southern() ? 1 : -1);
        return 28 - 0.4 * lat + 0.25 * lat * season + 2 * Math.sin(day * 1.7);
    }

    /** Temperatura del momento: mínima a las 5, máxima a las 16. */
    double temperature(double time) {
        int day = (int) Math.floor(time);
        double hour = (time - day) * 24;
        if (hour < 5) return ease(max(day - 1), min(day), (hour + 8) / 13);
        if (hour < 16) return ease(min(day), max(day), (hour - 5) / 11);
        return ease(max(day), min(day + 1), (hour - 16) / 13);
    }

    private static double ease(double a, double b, double t) {
        return a + (b - a) * (1 - Math.cos(Math.PI * t)) / 2;
    }

    // ------------------------------------------------------------------ lluvia

    boolean isWet(int day) {
        Weather w = weather(day);
        return w == Weather.RAIN || w == Weather.STORM || w == Weather.SNOW;
    }

    float wetFrom(int day) {
        return weather(day) == Weather.STORM ? stormStart(day) : sunrise(day);
    }

    float wetUntil(int day) {
        return sunset(day);
    }
}
