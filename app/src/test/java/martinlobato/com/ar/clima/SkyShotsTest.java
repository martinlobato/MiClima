package martinlobato.com.ar.clima;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;

import androidx.core.widget.NestedScrollView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

import martinlobato.com.ar.clima.ui.CreditsActivity;
import martinlobato.com.ar.clima.ui.Scene;
import martinlobato.com.ar.clima.ui.SettingsActivity;
import martinlobato.com.ar.clima.ui.SkyView;
import martinlobato.com.ar.clima.util.ThemeUtils;

/** Inicio a tamaño de teléfono con cada cielo, arriba y desplazado (capturas para revisar a ojo). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "es-w411dp-h891dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SkyShotsTest {

    private Context ctx;

    @Before
    public void setUp() throws Exception {
        SkyView.animationsEnabled = false;
        ctx = ApplicationProvider.getApplicationContext();
        Prefs.setThemeMode(ctx, Prefs.THEME_MODE_LIGHT);
        ThemeUtils.applyNightMode(ctx);
    }

    @After
    public void tearDown() {
        SkyView.animationsEnabled = true;
    }

    private static void settle(int rounds) throws Exception {
        for (int i = 0; i < rounds; i++) {
            ShadowLooper.idleMainLooper();
            Thread.sleep(25);
        }
        ShadowLooper.idleMainLooper();
    }

    private static void waitForPhoto(ActivityScenario<?> scenario) throws Exception {
        final boolean[] ready = new boolean[1];
        for (int i = 0; i < 200 && !ready[0]; i++) {
            settle(1);
            scenario.onActivity(a -> {
                SkyView sky = a.findViewById(R.id.sky);
                ready[0] = sky != null && sky.isReady();
            });
        }
        assertTrue("la foto no cargó", ready[0]);
    }

    @Test
    public void everySky() throws Exception {
        TestData.writeCache(ctx);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForPhoto(scenario);
            for (final Scene scene : Scene.values()) {
                scenario.onActivity(a -> {
                    SkyView sky = a.findViewById(R.id.sky);
                    sky.setScene(scene);
                    a.<NestedScrollView>findViewById(R.id.scroll).scrollTo(0, 0);
                });
                waitForPhoto(scenario);
                scenario.onActivity(a -> {
                    assertEquals(scene, a.<SkyView>findViewById(R.id.sky).getScene());
                    TestData.saveScreenshot(a.getWindow().getDecorView(), "sky-" + scene.name().toLowerCase());
                });
            }
            for (int page = 1; page <= 4; page++) {
                final int y = page * 600 * 2;
                scenario.onActivity(a -> a.<NestedScrollView>findViewById(R.id.scroll).scrollTo(0, y));
                settle(2);
                final int n = page;
                scenario.onActivity(a -> TestData.saveScreenshot(a.getWindow().getDecorView(), "sky-scroll" + n));
            }
        }
    }

    /** Se eligen los dibujos en Ajustes y Inicio, Lugares y el widget pasan a usarlos. */
    @Test
    public void drawnSkyChosenInSettings() throws Exception {
        TestData.writeCache(ctx);
        try (ActivityScenario<SettingsActivity> scenario = ActivityScenario.launch(SettingsActivity.class)) {
            scenario.onActivity(a -> {
                com.google.android.material.button.MaterialButtonToggleGroup group = a.findViewById(R.id.toggleSkyStyle);
                assertEquals(R.id.btnSkyPhotos, group.getCheckedButtonId());
                a.findViewById(R.id.btnSkyDrawn).performClick();
                group.getParent().requestChildFocus(group, group);
            });
            settle(2);
            scenario.onActivity(a -> TestData.saveScreenshot(a.getWindow().getDecorView(), "settings-sky"));
        }
        assertTrue(Prefs.isSkyDrawn(ctx));
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForPhoto(scenario);
            for (final Scene scene : Scene.values()) {
                scenario.onActivity(a -> a.<SkyView>findViewById(R.id.sky).setScene(scene));
                waitForPhoto(scenario);
                scenario.onActivity(a -> TestData.saveScreenshot(
                        a.getWindow().getDecorView(), "drawn-" + scene.name().toLowerCase()));
            }
        }
        try (ActivityScenario<martinlobato.com.ar.clima.ui.PlacesActivity> scenario =
                     ActivityScenario.launch(martinlobato.com.ar.clima.ui.PlacesActivity.class)) {
            settle(20);
            scenario.onActivity(a -> TestData.saveScreenshot(a.getWindow().getDecorView(), "drawn-places"));
        }
    }

    /** La demo recorre el año: capturas de momentos distintos y controles. */
    @Test
    public void demo() throws Exception {
        TestData.writeCache(ctx);
        double[] times = {0.29, 0.5, 0.86, 0.97, 4.5, 10.7, 188.5, 7.4, 23.99};
        try (ActivityScenario<martinlobato.com.ar.clima.ui.DemoActivity> scenario =
                     ActivityScenario.launch(martinlobato.com.ar.clima.ui.DemoActivity.class)) {
            for (int i = 0; i < times.length; i++) {
                final double t = times[i];
                final boolean[] ready = new boolean[1];
                scenario.onActivity(a -> a.seekTo(t));
                for (int n = 0; n < 400 && !ready[0]; n++) {
                    settle(1);
                    scenario.onActivity(a -> ready[0] = a.isReady());
                }
                assertTrue("no se preparó " + t, ready[0]);
                final int shot = i;
                scenario.onActivity(a -> {
                    a.seekTo(t);
                    TestData.saveScreenshot(a.getWindow().getDecorView(), "demo-" + shot);
                });
            }
            scenario.onActivity(a -> {
                com.google.android.material.button.MaterialButtonToggleGroup speeds = a.findViewById(R.id.toggleSpeed);
                assertEquals(R.id.btnSpeed4, speeds.getCheckedButtonId());
                View play = a.findViewById(R.id.btnPlay);
                CharSequence before = play.getContentDescription();
                play.performClick();
                org.junit.Assert.assertNotEquals(before, play.getContentDescription());
            });
        }
    }

    /** El contenido deja libres las barras del sistema y la foto pasa por detrás. */
    @Test
    public void leavesRoomForSystemBars() throws Exception {
        TestData.writeCache(ctx);
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForPhoto(scenario);
            scenario.onActivity(a -> androidx.core.view.ViewCompat.dispatchApplyWindowInsets(a.findViewById(R.id.root),
                    new androidx.core.view.WindowInsetsCompat.Builder().setInsets(
                            androidx.core.view.WindowInsetsCompat.Type.systemBars(),
                            androidx.core.graphics.Insets.of(0, 64, 0, 48)).build()));
            settle(3);
            scenario.onActivity(a -> {
                assertEquals(0, a.findViewById(R.id.sky).getTop());
                assertEquals(64, a.findViewById(R.id.swipeRefresh).getTop());
                View bar = a.findViewById(R.id.bottomBar);
                assertEquals(a.findViewById(R.id.root).getHeight() - 48 - 32, bar.getBottom());
                TestData.saveScreenshot(a.getWindow().getDecorView(), "sky-bars");
                a.<NestedScrollView>findViewById(R.id.scroll).fullScroll(View.FOCUS_DOWN);
            });
            settle(3);
            scenario.onActivity(a -> TestData.saveScreenshot(a.getWindow().getDecorView(), "sky-bottom"));
        }
    }

    @Test
    public void emptyState() throws Exception {
        try (ActivityScenario<MainActivity> scenario = ActivityScenario.launch(MainActivity.class)) {
            waitForPhoto(scenario);
            scenario.onActivity(a -> {
                assertEquals(View.VISIBLE, a.findViewById(R.id.emptyState).getVisibility());
                TestData.saveScreenshot(a.getWindow().getDecorView(), "sky-empty");
            });
        }
    }

    @Test
    public void creditsAndSettings() {
        try (ActivityScenario<CreditsActivity> scenario = ActivityScenario.launch(CreditsActivity.class)) {
            scenario.onActivity(a -> {
                android.view.ViewGroup list = a.findViewById(R.id.listCredits);
                assertEquals(Scene.values().length + 1, list.getChildCount()); // más la introducción
                TestData.saveScreenshot(a.getWindow().getDecorView(), "credits");
            });
        }
        try (ActivityScenario<SettingsActivity> scenario = ActivityScenario.launch(SettingsActivity.class)) {
            scenario.onActivity(a -> TestData.saveScreenshot(a.getWindow().getDecorView(), "settings-phone"));
        }
    }
}
