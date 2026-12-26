package sa.daw.car;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.icu.util.IslamicCalendar;
import android.location.*;
import android.media.AudioManager;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity implements LocationListener {
    private static final long REST_AFTER_MS = 2 * 60 * 60_000L;
    private final Modes modes = new Modes();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Modes.Mode forced;            // chosen by tapping the mode chip; null = automatic
    private Palette colors = Palette.DAY;
    private double kmh, meters, lat = 24.7136, lon = 46.6753;
    private float bearing;
    private long drivingSince;
    private Location last;
    private int unit;                     // 1% of the short side of the screen
    private String shown = "";
    private TextView speed, clock, date, prayer, trip, rest;
    private MapView map;

    private final Runnable tick = new Runnable() {
        @Override public void run() { refresh(); handler.postDelayed(this, 1000); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        immersive();
        listen();
        shown = "";
        handler.post(tick);
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
        ((LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(this);
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        shown = "";
        handler.post(this::refresh);
    }

    @Override public void onWindowFocusChanged(boolean focus) { super.onWindowFocusChanged(focus); if (focus) immersive(); }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { listen(); }

    @Override public void onBackPressed() { /* this is the home screen */ }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }

    private void listen() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (lm.getAllProviders().contains(LocationManager.GPS_PROVIDER)) {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
        }
    }

    @Override public void onLocationChanged(Location l) {
        kmh = l.hasSpeed() ? l.getSpeed() * 3.6 : 0;
        if (last != null && kmh >= 3) meters += last.distanceTo(l);
        last = l;
        lat = l.getLatitude();
        lon = l.getLongitude();
        if (l.hasBearing() && kmh >= 3) bearing = l.getBearing();
        if (map != null) map.move(lat, lon, bearing);
        refresh();
    }

    @Override public void onStatusChanged(String p, int s, Bundle e) { }
    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { kmh = 0; last = null; }

    private void refresh() {
        long now = SystemClock.elapsedRealtime();
        if (last != null && System.currentTimeMillis() - last.getTime() > 8000) kmh = 0;
        Modes.Mode mode = modes.update(kmh, now);
        if (forced != null) mode = forced;
        if (mode == Modes.Mode.PARKED) drivingSince = 0; else if (drivingSince == 0) drivingSince = now;

        Calendar c = Calendar.getInstance();
        int minute = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        IslamicCalendar hijri = new IslamicCalendar();
        hijri.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        int[] times = Prayer.times(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), lat, lon,
                TimeZone.getDefault().getOffset(c.getTimeInMillis()) / 3_600_000.0,
                hijri.get(IslamicCalendar.MONTH) == IslamicCalendar.RAMADAN);
        boolean night = minute >= times[4] || minute < times[1];
        int due = Prayer.due(times, minute);
        int w = getWindow().getDecorView().getWidth(), h = getWindow().getDecorView().getHeight();
        if (w == 0) { w = getResources().getDisplayMetrics().widthPixels; h = getResources().getDisplayMetrics().heightPixels; }

        String state = mode + " " + night + " " + (due >= 0) + " " + w + "x" + h + " " + (forced != null) + " " + (kmh < 8);
        if (!state.equals(shown)) {
            shown = state;
            colors = night ? Palette.NIGHT : Palette.DAY;
            build(mode, w, h, due >= 0);
        }

        Locale ar = Locale.forLanguageTag("ar-SA-u-nu-latn-ca-gregory");
        set(speed, String.valueOf(Math.round(kmh)));
        set(clock, new SimpleDateFormat("h:mm", Locale.US).format(c.getTime()));
        set(date, new SimpleDateFormat("EEEE d MMMM", ar).format(c.getTime()) + "  •  "
                + hijri.get(IslamicCalendar.DAY_OF_MONTH) + " " + HIJRI[hijri.get(IslamicCalendar.MONTH)]);
        set(trip, String.format(Locale.US, "%.1f كم", meters / 1000));
        long left = drivingSince == 0 ? REST_AFTER_MS : REST_AFTER_MS - (now - drivingSince);
        set(rest, left <= 0 ? "حان وقت الراحة" : String.format(Locale.US, "الراحة بعد %d:%02d", left / 3_600_000, left / 60_000 % 60));
        int show = due;
        if (show < 0) {
            for (int i = 0; i < times.length; i++) if (i != 1 && times[i] > minute) { show = i; break; }
        }
        if (show < 0) show = 0;
        int t = times[show];
        set(prayer, Prayer.NAMES[show] + "  " + String.format(Locale.US, "%d:%02d", (t / 60 + 11) % 12 + 1, t % 60));
    }

    private static final String[] HIJRI = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة", ""};

    private static void set(TextView v, String s) { if (v != null && !s.contentEquals(v.getText())) v.setText(s); }

    // ---- layout ----

    private void build(Modes.Mode mode, int w, int h, boolean prayerDue) {
        boolean wide = w > h;
        unit = Math.max(1, Math.min(w, h) / 100);
        speed = clock = date = prayer = trip = rest = null;
        map = null;

        LinearLayout root = column();
        root.setBackgroundColor(colors.back);
        root.setPadding(unit * 2, unit * 2, unit * 2, unit * 2);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(header(mode), new LinearLayout.LayoutParams(-1, unit * 9));
        if (prayerDue) {
            TextView card = text(6, colors.back);
            card.setBackground(round(Palette.ACCENT));
            prayer = card;
            add(root, card, -1, unit * 11);
        }

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));

        if (mode == Modes.Mode.HIGHWAY) {
            weigh(body, speedCard(wide ? 42 : 36), wide, 3);
            LinearLayout side = column();
            LinearLayout info = card();
            trip = text(8, colors.text);
            rest = text(5, colors.dim);
            info.addView(trip);
            info.addView(rest);
            weigh(side, info, false, 2);
            weigh(side, media(), false, 1);
            weigh(body, side, wide, 2);
        } else {
            boolean parked = mode == Modes.Mode.PARKED;
            LinearLayout side = column();
            if (parked) {
                LinearLayout time = card();
                clock = text(wide ? 17 : 18, colors.text);
                date = text(4, colors.dim);
                time.addView(clock);
                time.addView(date);
                if (!prayerDue) { prayer = text(5, Palette.ACCENT); time.addView(prayer); }
                weigh(side, time, false, 3);
                weigh(side, media(), false, 2);
            } else {
                weigh(side, speedCard(wide ? 26 : 24), false, 3);
                weigh(side, media(), false, 1);
            }
            map = new MapView(this);
            map.setBackground(round(colors.card));
            map.move(lat, lon, bearing);
            if (wide) {
                weigh(body, map, true, parked ? 4 : 6);
                weigh(body, side, true, parked ? 5 : 4);
            } else {
                weigh(body, side, false, parked ? 6 : 5);
                weigh(body, map, false, parked ? 4 : 6);
            }
        }
        if (mode == Modes.Mode.PARKED) add(root, apps(wide ? 7 : 4, true), -1, wide ? unit * 22 : -2);
        else if (mode == Modes.Mode.DRIVING && !pinned().isEmpty()) add(root, apps(4, false), -1, unit * 14);
        setContentView(root);
    }

    private View header(Modes.Mode mode) {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView name = text(5, Palette.ACCENT);
        name.setText("DO CAR");
        name.setLetterSpacing(0.15f);
        bar.addView(name);
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        if (mode != Modes.Mode.PARKED) { clock = text(6, colors.text); bar.addView(clock); }
        TextView chip = text(4, colors.text);
        String label = mode == Modes.Mode.PARKED ? "واقف" : mode == Modes.Mode.DRIVING ? "تمشي" : "خط سفر";
        chip.setText(label + (forced == null ? " • تلقائي" : " • يدوي"));
        chip.setBackground(round(colors.card));
        chip.setPadding(unit * 3, unit, unit * 3, unit);
        chip.setOnClickListener(v -> {
            forced = forced == null ? Modes.Mode.PARKED
                    : forced.ordinal() == 2 ? null : Modes.Mode.values()[forced.ordinal() + 1];
            refresh();
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.setMarginStart(unit * 3);
        bar.addView(chip, p);
        return bar;
    }

    private View speedCard(int size) {
        LinearLayout c = card();
        speed = text(size, colors.text);
        speed.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        speed.setIncludeFontPadding(false);
        TextView u = text(4, colors.dim);
        u.setText("كم/س");
        c.addView(speed);
        c.addView(u);
        return c;
    }

    private View media() {
        LinearLayout c = card();
        c.setOrientation(LinearLayout.HORIZONTAL);
        c.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        int[] keys = {KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_NEXT};
        String[] icons = {"⏮\uFE0E", "⏯\uFE0E", "⏭\uFE0E"};
        String[] names = {"السابق", "تشغيل أو إيقاف", "التالي"};
        for (int i = 0; i < 3; i++) {
            final int key = keys[i];
            TextView b = text(8, i == 1 ? Palette.ACCENT : colors.text);
            b.setText(icons[i]);
            b.setContentDescription(names[i]);
            b.setOnClickListener(v -> {
                AudioManager a = (AudioManager) getSystemService(AUDIO_SERVICE);
                a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
                a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
            });
            c.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
        }
        return c;
    }

    // ---- app shortcuts ----

    private List<String> pinned() {
        String s = getPreferences(MODE_PRIVATE).getString("apps", "");
        return new ArrayList<>(s.isEmpty() ? Collections.emptyList() : Arrays.asList(s.split(",")));
    }

    private void save(List<String> list) {
        getPreferences(MODE_PRIVATE).edit().putString("apps", String.join(",", list)).apply();
        shown = "";
        refresh();
    }

    private View apps(int perRow, boolean editable) {
        PackageManager pm = getPackageManager();
        List<String> list = pinned();
        LinearLayout box = column();
        LinearLayout row = null;
        int cells = 0;
        int max = editable ? perRow * (perRow == 4 ? 2 : 1) : perRow;
        boolean video = editable && kmh < 8;   // video only while the car is not moving
        if (video) { row = row(box); cells = 1; cell(row, youtube()); }
        for (String pkg : list) {
            if (cells == max - (editable ? 1 : 0)) break;
            if (video && pkg.equals(YOUTUBE)) continue;
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch == null) continue;
            if (cells++ % perRow == 0) row = row(box);
            try {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(pm.getApplicationIcon(pkg));
                icon.setContentDescription(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
                icon.setPadding(unit * 2, unit * 2, unit * 2, unit * 2);
                icon.setBackground(round(colors.card));
                icon.setOnClickListener(v -> startActivity(launch));
                icon.setOnLongClickListener(v -> { List<String> l = pinned(); l.remove(pkg); save(l); return true; });
                cell(row, icon);
            } catch (PackageManager.NameNotFoundException ignored) { cells--; }
        }
        if (editable) {
            if (cells++ % perRow == 0) row = row(box);
            TextView plus = text(9, Palette.ACCENT);
            plus.setText("+");
            plus.setContentDescription("إضافة تطبيق");
            plus.setBackground(round(colors.card));
            plus.setOnClickListener(v -> pick());
            cell(row, plus);
        }
        while (row != null && row.getChildCount() < perRow) cell(row, new View(this));
        return box;
    }

    private static final String YOUTUBE = "com.google.android.youtube";

    private View youtube() {
        TextView b = text(4, 0xFFFFFFFF);
        b.setText("▶\uFE0E يوتيوب");
        b.setContentDescription("يوتيوب");
        b.setBackground(round(0xFFC4302B));
        b.setOnClickListener(v -> {
            Intent i = getPackageManager().getLaunchIntentForPackage(YOUTUBE);
            if (i == null) i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://m.youtube.com"));
            try { startActivity(i); }
            catch (ActivityNotFoundException e) { Toast.makeText(this, "ما فيه تطبيق يوتيوب ولا متصفح", Toast.LENGTH_LONG).show(); }
        });
        return b;
    }

    private LinearLayout row(LinearLayout box) {
        LinearLayout r = new LinearLayout(this);
        box.addView(r, new LinearLayout.LayoutParams(-1, unit * (box.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT ? 17 : 20)));
        return r;
    }

    private void cell(LinearLayout row, View v) { add(row, v, 0, -1, 1); }

    private void pick() {
        PackageManager pm = getPackageManager();
        List<ResolveInfo> all = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        all.removeIf(r -> r.activityInfo.packageName.equals(getPackageName()));
        all.sort(Comparator.comparing(r -> r.loadLabel(pm).toString()));
        CharSequence[] names = new CharSequence[all.size()];
        for (int i = 0; i < all.size(); i++) names[i] = all.get(i).loadLabel(pm);
        new AlertDialog.Builder(this)
                .setTitle("اختر تطبيق (ضغطة مطولة على الأيقونة تحذفه)")
                .setItems(names, (d, i) -> {
                    List<String> l = pinned();
                    String pkg = all.get(i).activityInfo.packageName;
                    if (!l.contains(pkg)) l.add(0, pkg);
                    save(l);
                }).show();
    }

    // ---- small view helpers ----

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout card() {
        LinearLayout c = column();
        c.setGravity(Gravity.CENTER);
        c.setBackground(round(colors.card));
        return c;
    }

    private GradientDrawable round(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(unit * 3);
        return d;
    }

    private TextView text(int size, int color) {
        TextView t = new TextView(this);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, unit * size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void weigh(LinearLayout parent, View child, boolean horizontal, int weight) {
        add(parent, child, horizontal ? 0 : -1, horizontal ? -1 : 0, weight);
    }

    private void add(LinearLayout parent, View child, int w, int h) { add(parent, child, w, h, 0); }

    private void add(LinearLayout parent, View child, int w, int h, int weight) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h, weight);
        p.setMargins(unit, unit, unit, unit);
        parent.addView(child, p);
    }
}
