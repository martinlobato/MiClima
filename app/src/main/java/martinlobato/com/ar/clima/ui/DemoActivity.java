package martinlobato.com.ar.clima.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.Choreographer;
import android.view.WindowManager;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import martinlobato.com.ar.clima.Prefs;
import martinlobato.com.ar.clima.R;
import martinlobato.com.ar.clima.data.Forecast;
import martinlobato.com.ar.clima.data.PlaceStore;
import martinlobato.com.ar.clima.data.WeatherRepository;
import martinlobato.com.ar.clima.databinding.ActivityDemoBinding;
import martinlobato.com.ar.clima.util.BackgroundExecutor;
import martinlobato.com.ar.clima.util.UnitFormat;

/** Demo de los cielos dibujados: un año que corre solo, con el bloque principal de Inicio encima. */
public class DemoActivity extends AppCompatActivity {

    private static final String STATE_TIME = "time";
    private static final String STATE_SPEED = "speed";
    private static final int[] SPEEDS = {1, 2, 4, 8, 16, 0};
    private static final int[] SPEED_BUTTONS = {R.id.btnSpeed1, R.id.btnSpeed2, R.id.btnSpeed4,
            R.id.btnSpeed8, R.id.btnSpeed16, R.id.btnSpeedMinute};

    private ActivityDemoBinding binding;
    private DemoYear year;
    private UnitFormat uf;
    private final DemoClock clock = new DemoClock();
    private boolean playing = true;
    private boolean resumed;
    private boolean jumped;
    private long lastFrame;
    private String[] moonNames;
    private SimpleDateFormat dateFormat;
    private SimpleDateFormat weekdayFormat;
    private final Choreographer.FrameCallback tick = this::onFrame;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.Theme_MiClima_Sky);
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        binding = ActivityDemoBinding.inflate(getLayoutInflater().cloneInContext(SkyTheme.wrap(this)));
        setContentView(binding.getRoot());
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ViewCompat.setOnApplyWindowInsetsListener(binding.demoContent, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        uf = Prefs.units(this);
        moonNames = getResources().getStringArray(R.array.moon_phases);
        Locale locale = Locale.getDefault();
        dateFormat = new SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEdMMMMyyyy"), locale);
        weekdayFormat = new SimpleDateFormat("EEEE", locale);
        dateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
        weekdayFormat.setTimeZone(TimeZone.getTimeZone("UTC"));

        // Arranca un rato antes de que amanezca.
        clock.time = savedInstanceState == null ? 4 / 24.0 : savedInstanceState.getDouble(STATE_TIME);
        clock.speed = savedInstanceState == null ? 4 : savedInstanceState.getInt(STATE_SPEED);
        // Quien apagó las animaciones del sistema decide cuándo arranca.
        playing = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || ValueAnimator.areAnimatorsEnabled();
        setupControls();

        final Context app = getApplicationContext();
        BackgroundExecutor.execute(
                () -> WeatherRepository.loadCached(app, PlaceStore.selectedCacheKey(app)), this::begin);
    }

    /** {@code forecast} da el lugar y su zona horaria; sin datos guardados se usa Santiago. */
    private void begin(Forecast forecast) {
        if (isDestroyed()) return;
        double[] at = WeatherRepository.selectedCoordinates(this);
        TimeZone zone = forecast != null ? forecast.timeZone() : TimeZone.getDefault();
        if (at == null) {
            at = new double[]{-33.45, -70.67};
            zone = TimeZone.getTimeZone("America/Santiago");
        }
        binding.tvPlace.setText(forecast != null && forecast.place != null
                ? forecast.place : getString(R.string.demo_title));
        year = new DemoYear(System.currentTimeMillis(), at[0], at[1], zone);
        binding.demoSky.start(year.southern());
        render(0);
    }

    private void setupControls() {
        binding.btnClose.setOnClickListener(v -> finish());
        binding.btnPlay.setOnClickListener(v -> setPlaying(!playing));
        setPlaying(playing);
        for (int i = 0; i < SPEEDS.length; i++) {
            if (SPEEDS[i] == clock.speed) binding.toggleSpeed.check(SPEED_BUTTONS[i]);
        }
        binding.toggleSpeed.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked) return;
            for (int i = 0; i < SPEEDS.length; i++) {
                if (SPEED_BUTTONS[i] == id) clock.speed = SPEEDS[i];
            }
        });
        binding.seekYear.setMax(DemoYear.DAYS - 1);
        binding.seekYear.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int day, boolean fromUser) {
                // Cambia la fecha y conserva la hora.
                if (fromUser) seekTo(day + clock.time - Math.floor(clock.time));
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });
    }

    private void setPlaying(boolean play) {
        playing = play;
        binding.btnPlay.setImageResource(play ? R.drawable.ic_pause : R.drawable.ic_play);
        binding.btnPlay.setContentDescription(getString(play ? R.string.demo_pause : R.string.demo_play));
    }

    /** Salta a un momento del año, en días desde el comienzo. */
    public void seekTo(double time) {
        clock.time = time;
        // Sin animaciones no hay cuadros que completen el fundido: cambia directo.
        jumped = SkyView.animationsEnabled;
        if (year != null) render(0);
    }

    /** ¿Ya está dibujado el momento actual? */
    public boolean isReady() {
        return year != null && binding.demoSky.isReady(year.frame(clock.time));
    }

    private void onFrame(long nanos) {
        if (!resumed) return;
        // Tras una demora no se recupera el tiempo perdido: sería un salto.
        float elapsed = lastFrame == 0 ? 0 : Math.min(0.1f, (nanos - lastFrame) / 1e9f);
        lastFrame = nanos;
        if (year != null) {
            if (playing && isReady()) jumped |= clock.advance(elapsed);
            // En pausa el tiempo se frena, pero la lluvia y la nieve siguen cayendo.
            render(elapsed);
        }
        if (SkyView.animationsEnabled) Choreographer.getInstance().postFrameCallback(tick);
    }

    private void render(float elapsed) {
        DemoYear.Frame f = year.frame(clock.time);
        binding.demoSky.show(f, jumped, elapsed);
        jumped = false;
        int day = (int) Math.floor(clock.time);
        float hour = (float) (clock.time - day) * 24;
        String temp = uf.temp(year.temperature(clock.time));
        text(binding.tvCurrentTemp, temp);
        text(binding.tvHeadline, headline(day, hour));
        text(binding.tvCondition, getString(condition(f.main())));
        text(binding.tvFeelsLike, getString(R.string.fmt_info, getString(R.string.feels_like, temp),
                getString(R.string.hi_lo, uf.temp(year.max(day)), uf.temp(year.min(day)))));
        text(binding.tvDate, dateFormat.format(new Date(year.date(day))));
        // De a media hora: más fino sería un número ilegible.
        int half = (int) (hour * 2);
        text(binding.tvHour, clockText(half / 2f));
        text(binding.tvMoon, moonNames[year.moonPhase(clock.time).index()]);
        if (binding.seekYear.getProgress() != day) binding.seekYear.setProgress(day);
        binding.loading.setVisibility(isReady() ? android.view.View.GONE : android.view.View.VISIBLE);
    }

    private static void text(TextView view, String value) {
        if (!value.contentEquals(view.getText())) view.setText(value);
    }

    private static String clockText(float hour) {
        int minutes = Math.round(hour * 60);
        return String.format(Locale.getDefault(), "%02d:%02d", minutes / 60, minutes % 60);
    }

    /** La misma frase que tendría Inicio con este clima. */
    private String headline(int day, float hour) {
        boolean snow = year.weather(day) == DemoYear.Weather.SNOW;
        if (year.isWet(day)) {
            if (hour < year.wetFrom(day)) {
                return getString(snow ? R.string.headline_snow_from : R.string.headline_rain_from,
                        clockText(Math.round(year.wetFrom(day))));
            }
            if (hour < year.wetUntil(day)) {
                return getString(snow ? R.string.headline_snow_until : R.string.headline_rain_until,
                        clockText(Math.round(year.wetUntil(day))));
            }
        }
        for (int i = day + 1; i < day + 7; i++) {
            if (!year.isWet(i)) continue;
            return i == day + 1 && year.weather(i) != DemoYear.Weather.SNOW
                    ? getString(R.string.headline_rain_tomorrow)
                    : getString(R.string.headline_dry_until, weekdayFormat.format(new Date(year.date(i))));
        }
        return getString(R.string.headline_dry);
    }

    private static int condition(Scene scene) {
        switch (scene) {
            case PARTLY:
                return R.string.wx_partly_cloudy;
            case CLOUDY:
            case NIGHT_CLOUDY:
                return R.string.wx_overcast;
            case RAIN:
                return R.string.wx_rain;
            case STORM:
                return R.string.wx_thunderstorm;
            case SNOW:
                return R.string.wx_snow;
            case FOG:
                return R.string.wx_fog;
            default:
                return R.string.wx_clear;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        lastFrame = 0;
        if (SkyView.animationsEnabled) Choreographer.getInstance().postFrameCallback(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        Choreographer.getInstance().removeFrameCallback(tick);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putDouble(STATE_TIME, clock.time);
        out.putInt(STATE_SPEED, clock.speed);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding.demoSky.release();
    }
}
