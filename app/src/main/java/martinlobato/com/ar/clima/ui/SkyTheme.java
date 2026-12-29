package martinlobato.com.ar.clima.ui;

import android.content.Context;
import android.content.res.Configuration;

import androidx.appcompat.view.ContextThemeWrapper;

import martinlobato.com.ar.clima.R;

/** Contexto para inflar lo que va sobre la foto del cielo: blanco sobre oscuro en cualquier modo. */
public final class SkyTheme {

    private SkyTheme() {
    }

    public static Context wrap(Context base) {
        ContextThemeWrapper ctx = new ContextThemeWrapper(base, R.style.Theme_MiClima_Sky);
        // Los íconos de clima salen de recursos con variante nocturna, no del tema.
        Configuration night = new Configuration();
        night.fontScale = 0;
        night.uiMode = Configuration.UI_MODE_NIGHT_YES;
        ctx.applyOverrideConfiguration(night);
        return ctx;
    }
}
