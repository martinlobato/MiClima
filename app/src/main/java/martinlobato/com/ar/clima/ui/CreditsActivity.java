package martinlobato.com.ar.clima.ui;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import martinlobato.com.ar.clima.R;
import martinlobato.com.ar.clima.databinding.FragmentCreditsBinding;
import martinlobato.com.ar.clima.databinding.ItemCreditBinding;

/** Autor y licencia de cada foto (las licencias Creative Commons piden mostrarlo). */
public class CreditsActivity extends HostActivity {

    private static final String BY = "CC BY 4.0";
    private static final String BY_SA = "CC BY-SA 4.0";
    private static final String CC0 = "CC0 1.0";

    /** Escena, título de la obra (o null), autor y licencia. */
    private static final Object[][] CREDITS = {
            {Scene.DAY, "Lake Sherburne", "Budgie Desktop Developers", CC0},
            {Scene.PARTLY, "Kanchanjunga Peaks", "Pushkar Deshpande", BY},
            {Scene.CLOUDY, null, "Matteo Botto", BY_SA},
            {Scene.DAWN, "Sunset", "Kacperu", BY},
            {Scene.DUSK, "Lonely tree", "Aabhas Lall", BY_SA},
            {Scene.NIGHT, "The Rise of the Milky Way", "Gilberto Ferreira", BY_SA},
            {Scene.NIGHT_CLOUDY, "Weathercock", "BlackBird", BY_SA},
            {Scene.RAIN, null, "Gabriele Diwald", BY_SA},
            {Scene.STORM, "Blue sea and clouds", "marxpresso", BY_SA},
            {Scene.SNOW, "Snowy pines above Planica", "Jan Makovecki", BY_SA},
            {Scene.FOG, null, "Thierry Marthy", BY},
    };

    @Override
    protected Fragment createFragment() {
        return new CreditsFragment();
    }

    @Override
    protected int titleRes() {
        return R.string.credits_title;
    }

    public static class CreditsFragment extends Fragment {
        @Nullable
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                                 @Nullable Bundle savedInstanceState) {
            FragmentCreditsBinding binding = FragmentCreditsBinding.inflate(inflater, container, false);
            for (Object[] credit : CREDITS) {
                ItemCreditBinding row = ItemCreditBinding.inflate(inflater, binding.listCredits, false);
                final String title = (String) credit[1];
                final String author = (String) credit[2];
                final String license = (String) credit[3];
                final Scene scene = (Scene) credit[0];
                final Context app = requireContext().getApplicationContext();
                final float radius = getResources().getDimension(R.dimen.radius_cell);
                ScenePhotos.async(() -> ScenePhotos.thumbnail(app, scene),
                        photo -> row.creditPhoto.setBackground(new CoverDrawable(photo, radius)));
                row.tvCreditTitle.setText(title != null ? title : author);
                row.tvCreditAuthor.setText(title != null ? getString(R.string.fmt_info, author, license) : license);
                row.getRoot().setOnClickListener(v -> openLicense(license));
                binding.listCredits.addView(row.getRoot());
            }
            return binding.getRoot();
        }

        private void openLicense(String license) {
            String path = CC0.equals(license) ? "publicdomain/zero/1.0/"
                    : BY.equals(license) ? "licenses/by/4.0/" : "licenses/by-sa/4.0/";
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://creativecommons.org/" + path)));
            } catch (ActivityNotFoundException ignored) {
                // Sin navegador: el nombre de la licencia ya está a la vista.
            }
        }
    }
}
