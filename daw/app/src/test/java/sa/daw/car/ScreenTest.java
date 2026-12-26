package sa.daw.car;

import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** Opens the screen in every mode on wide and tall displays; saves pictures when DAW_SHOTS is set. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34)
public class ScreenTest {
    @Test public void wide() throws Exception { run("w1280dp-h720dp-land-mdpi", "wide"); }
    @Test public void tall() throws Exception { run("w800dp-h1280dp-port-mdpi", "tall"); }
    @Test public void small() throws Exception { run("w800dp-h480dp-land-mdpi", "small"); }

    @Test public void youtubeOnlyWhileStopped() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        assertTrue(find(a.findViewById(android.R.id.content), "يوتيوب") != null);
        android.location.Location l = new android.location.Location("gps");
        l.setSpeed(20); l.setTime(System.currentTimeMillis()); l.setLatitude(24.7); l.setLongitude(46.7);
        a.onLocationChanged(l);
        TextView chip = find(a.findViewById(android.R.id.content), "•");
        chip.performClick();   // forcing "parked" by hand must not bring video back
        ShadowLooper.idleMainLooper();
        assertTrue(find(a.findViewById(android.R.id.content), "يوتيوب") == null);
    }

    private void run(String screen, String name) throws Exception {
        RuntimeEnvironment.setQualifiers(screen);
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        for (int i = 0; i < 3; i++) {
            View root = a.findViewById(android.R.id.content);
            TextView chip = find(root, "•");
            chip.performClick();
            ShadowLooper.idleMainLooper();
            save(a, name + "-" + i);
            assertTrue(find(a.findViewById(android.R.id.content), "DO CAR") != null);
        }
    }

    private static TextView find(View v, String part) {
        if (v instanceof TextView && ((TextView) v).getText().toString().contains(part)
                && (!part.equals("•") || ((TextView) v).isClickable())) return (TextView) v;
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
                TextView t = find(((ViewGroup) v).getChildAt(i), part);
                if (t != null) return t;
            }
        }
        return null;
    }

    private void save(MainActivity a, String name) throws Exception {
        String dir = System.getProperty("shots", "");
        if (dir.isEmpty()) return;
        int w = a.getResources().getDisplayMetrics().widthPixels, h = a.getResources().getDisplayMetrics().heightPixels;
        View v = a.findViewById(android.R.id.content);
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        try (FileOutputStream out = new FileOutputStream(dir + "/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
    }
}
