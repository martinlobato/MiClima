package martinlobato.com.ar.clima.ui;

import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Color;

import androidx.core.graphics.ColorUtils;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;

/** Cielos dibujados: guarda cada uno como imagen y revisa que el texto blanco se lea encima. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SceneArtTest {

    private static SkyMoment moment(Scene scene) {
        return scene == Scene.DAWN ? new SkyMoment(0.04f, Float.NaN, 0, true)
                : scene == Scene.DUSK ? new SkyMoment(0.97f, Float.NaN, 0, true)
                : new SkyMoment(0.4f, 0.4f, 0.5f, true);
    }

    private static void save(Bitmap art, String name) throws Exception {
        File dir = new File("build/screenshots/art");
        dir.mkdirs();
        try (FileOutputStream out = new FileOutputStream(new File(dir, name + ".png"))) {
            art.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    /** Brillo medio alrededor de un punto (coordenadas de 390×844). */
    private static double light(Bitmap art, float x, float y) {
        float s = art.getWidth() / 390f;
        return ColorUtils.calculateLuminance(art.getPixel(Math.round(x * s), Math.round(y * s)) | 0xFF000000);
    }

    @Test
    public void sunFollowsTheHourAndMoonFollowsItsPhase() throws Exception {
        float[] suns = {0.08f, 0.25f, 0.5f, 0.75f, 0.92f};
        for (int i = 0; i < suns.length; i++) {
            save(SceneArt.paint(Scene.DAY, new SkyMoment(suns[i], Float.NaN, 0, true), 390, false), "sun-" + i);
        }
        float[] phases = {0.02f, 0.12f, 0.25f, 0.5f, 0.75f, 0.9f};
        for (int i = 0; i < phases.length; i++) {
            save(SceneArt.paint(Scene.NIGHT, new SkyMoment(0, 0.2f + i * 0.12f, phases[i], true), 390, false), "moon-" + i);
        }
        save(SceneArt.paint(Scene.NIGHT, new SkyMoment(0, 0.4f, 0.5f, true), 390, true), "card-moon");
        // Al mediodía el sol está arriba de todo; con el día avanzado, ahí ya no hay nada.
        float x = 342 - 74 * 0.5f;
        assertTrue(light(SceneArt.paint(Scene.DAY, new SkyMoment(0.5f, 0, 0, true), 390, false), x, 84) > 0.8);
        assertTrue(light(SceneArt.paint(Scene.DAY, new SkyMoment(0.9f, 0, 0, true), 390, false), x, 84) < 0.4);
        // En el hemisferio sur el cuarto creciente se ve iluminado a la izquierda; en el norte, a la derecha.
        Bitmap south = SceneArt.paint(Scene.NIGHT, new SkyMoment(0, 0.52f, 0.25f, true), 390, false);
        Bitmap north = SceneArt.paint(Scene.NIGHT, new SkyMoment(0, 0.52f, 0.25f, false), 390, false);
        float xs = 342 - 74 * 0.52f;
        float xn = 342 - 74 * 0.48f;
        assertTrue(light(south, xs - 13, 102) > 0.4 && light(south, xs + 13, 102) < 0.2);
        assertTrue(light(north, xn + 13, 102) > 0.4 && light(north, xn - 13, 102) < 0.2);
        // Luna llena: iluminada de los dos lados. Bajo el horizonte: no se dibuja.
        Bitmap full = SceneArt.paint(Scene.NIGHT, new SkyMoment(0, 0.52f, 0.5f, true), 390, false);
        assertTrue(light(full, xs - 20, 96) > 0.4 && light(full, xs + 20, 96) > 0.4);
        assertTrue(light(SceneArt.paint(Scene.NIGHT, new SkyMoment(0, Float.NaN, 0.5f, true), 390, false), xs - 20, 96) < 0.2);
    }

    @Test
    public void whiteTextIsReadableOnEveryDrawnSky() throws Exception {
        StringBuilder problems = new StringBuilder();
        for (Scene scene : Scene.values()) {
            Bitmap art = SceneArt.paint(scene, moment(scene), 540, false);
            save(art, scene.name());
            Scene.Look look = scene.look(true);
            // Zona del texto con el velo encima; el sol y la luna quedan siempre a la derecha.
            Bitmap small = Bitmap.createScaledBitmap(art, 78, 169, true);
            Bitmap soft = Bitmap.createScaledBitmap(small, 26, 56, true); // promedia estrellas sueltas
            double worst = 21;
            for (int y = 4; y < 19; y++) {
                for (int x = 2; x < 15; x++) {
                    int behind = ColorUtils.blendARGB(soft.getPixel(x, y), look.dark, look.veil);
                    worst = Math.min(worst, ColorUtils.calculateContrast(Color.WHITE, behind | 0xFF000000));
                }
            }
            if (worst < 4.5) problems.append(scene).append(" cielo ").append(worst).append('\n');
            // Vidrio de las tarjetas, con el texto secundario (blanco al 86 %).
            worst = 21;
            for (int y = 0; y < soft.getHeight(); y++) {
                for (int x = 0; x < soft.getWidth(); x++) {
                    int behind = ColorUtils.blendARGB(soft.getPixel(x, y), look.glass, look.glassAlpha) | 0xFF000000;
                    worst = Math.min(worst, ColorUtils.calculateContrast(
                            ColorUtils.blendARGB(behind, Color.WHITE, 0.86f), behind));
                }
            }
            if (worst < 4.5) problems.append(scene).append(" vidrio ").append(worst).append('\n');
        }
        assertTrue(problems.toString(), problems.length() == 0);
    }
}
