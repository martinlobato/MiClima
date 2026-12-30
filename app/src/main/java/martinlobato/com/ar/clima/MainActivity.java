package martinlobato.com.ar.clima;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager2.widget.ViewPager2;

import java.util.ArrayList;
import java.util.List;

import martinlobato.com.ar.clima.data.Place;
import martinlobato.com.ar.clima.data.PlaceStore;
import martinlobato.com.ar.clima.databinding.ActivityMainBinding;
import martinlobato.com.ar.clima.ui.HomeFragment;
import martinlobato.com.ar.clima.ui.PlacePagerAdapter;
import martinlobato.com.ar.clima.ui.PlacesActivity;
import martinlobato.com.ar.clima.ui.Scene;
import martinlobato.com.ar.clima.ui.SettingsActivity;
import martinlobato.com.ar.clima.util.ThemeUtils;
import martinlobato.com.ar.clima.widget.WeatherWidgetProvider;

/**
 * Activity principal: el clima de cada lugar en una página que se pasa deslizando, con
 * Ajustes en el encabezado de la página y abajo la lista de lugares, el indicador de página y la búsqueda.
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private PlacePagerAdapter adapter;
    /** Al volver de Ajustes se recrea la pantalla para aplicar tema y unidades. */
    private boolean returningFromSettings;
    private Insets systemBars = Insets.NONE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(ThemeUtils.resolveThemeRes(this));
        // Íconos claros en las barras del sistema: siempre van sobre la foto del cielo.
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        final int barMargin = getResources().getDimensionPixelSize(R.dimen.space_2);
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams) binding.bottomBar.getLayoutParams();
            lp.setMargins(barMargin + systemBars.left, barMargin, barMargin + systemBars.right,
                    barMargin + systemBars.bottom);
            binding.bottomBar.setLayoutParams(lp);
            for (androidx.fragment.app.Fragment page : getSupportFragmentManager().getFragments()) {
                if (page instanceof HomeFragment) ((HomeFragment) page).applySystemBars(systemBars);
            }
            return insets;
        });

        adapter = new PlacePagerAdapter(this);
        binding.pager.setAdapter(adapter);
        binding.pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                binding.pageDots.setCurrent(position);
                // El lugar a la vista es el "seleccionado": lo usan el detalle de día, los
                // widgets y la actualización en segundo plano.
                long id = adapter.idAt(position);
                Place shown = id == HomeFragment.CURRENT_LOCATION ? null : findPlace(id);
                Place before = PlaceStore.selected(MainActivity.this);
                if ((before == null ? HomeFragment.CURRENT_LOCATION : before.id) != id) {
                    PlaceStore.select(MainActivity.this, shown);
                    WeatherWidgetProvider.requestUpdate(MainActivity.this);
                }
            }
        });
        binding.btnPlacesList.setOnClickListener(v -> openPlaces(false));
        binding.btnSearch.setOnClickListener(v -> openPlaces(true));

        loadPages();
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (returningFromSettings) {
            returningFromSettings = false;
            recreate();
            return;
        }
        // Al volver de Lugares puede haber lugares nuevos, quitados u otro elegido.
        loadPages();
    }

    private Place findPlace(long id) {
        for (Place p : PlaceStore.list(this)) {
            if (p.id == id) return p;
        }
        return null;
    }

    /** Arma las páginas (ubicación actual + guardados) y muestra la del lugar seleccionado. */
    private void loadPages() {
        List<Long> ids = new ArrayList<>();
        ids.add(HomeFragment.CURRENT_LOCATION);
        for (Place p : PlaceStore.list(this)) {
            ids.add(p.id);
        }
        adapter.setIds(ids);
        binding.pageDots.setPages(ids.size(), true);
        Place selected = PlaceStore.selected(this);
        int position = Math.max(0, adapter.positionOf(selected == null ? HomeFragment.CURRENT_LOCATION : selected.id));
        binding.pager.setCurrentItem(position, false);
        binding.pageDots.setCurrent(position);
    }

    /** Abre la lista de lugares; con {@code search} entra directo a buscar una ciudad. */
    public void openPlaces(boolean search) {
        startActivity(PlacesActivity.intent(this, search));
    }

    /** Ajustes se abre desde el encabezado de cada página. */
    public void openSettings() {
        returningFromSettings = true;
        startActivity(new Intent(this, SettingsActivity.class));
    }

    /** Barras del sistema: las páginas ocupan toda la pantalla y dejan ese lugar libre. */
    public Insets systemBars() {
        return systemBars;
    }

    /** La barra inferior toma el tono del cielo de la página a la vista. */
    public void showSceneTone(Scene scene) {
        Scene.Look look = scene.look(this);
        android.graphics.drawable.GradientDrawable bar =
                (android.graphics.drawable.GradientDrawable) binding.bottomBar.getBackground().mutate();
        bar.setColor(androidx.core.graphics.ColorUtils.blendARGB(look.glass, look.dark, 0.35f));
    }
}
