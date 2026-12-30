package martinlobato.com.ar.clima.ui;

/**
 * Reloj de la demo: convierte segundos reales en días. A 1× un día dura 6 segundos. En el resumen
 * el año entra en un minuto salteando días: se muestra uno cada doce, y el salto es al mediodía,
 * cuando no hay luna a la vista que cambie de golpe.
 */
final class DemoClock {

    static final float DAY_SECONDS = 6;
    private static final int SUMMARY_STEP = 12;
    private static final float SUMMARY_DAY_SECONDS = 2;

    /** Días desde el comienzo. */
    double time;
    /** 1, 2, 4, 8 o 16; 0 es el resumen de un minuto. */
    int speed = 4;

    /** Avanza y vuelve a empezar al terminar el año. Devuelve true si hubo un salto de fecha. */
    boolean advance(float seconds) {
        double before = time;
        time += seconds * (speed == 0 ? 1 / SUMMARY_DAY_SECONDS : speed / DAY_SECONDS);
        boolean jump = false;
        if (speed == 0 && Math.floor(time - 0.5) > Math.floor(before - 0.5)) {
            time += SUMMARY_STEP - 1;
            jump = true;
        }
        if (time >= DemoYear.DAYS) {
            time -= DemoYear.DAYS;
            jump = true;
        }
        return jump;
    }
}
