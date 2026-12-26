package sa.daw.car;

import android.content.Context;
import android.graphics.*;
import android.util.LruCache;
import android.view.View;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Small north-up OpenStreetMap view that follows the car. Tiles are cached on disk. */
final class MapView extends View {
    private static final int ZOOM = 16, TILE = 256;
    private static final LruCache<String, Bitmap> memory = new LruCache<>(48);
    private static final Set<String> loading = new HashSet<>();
    private static final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private double lat = 24.7136, lon = 46.6753;
    private float bearing;

    MapView(Context c) {
        super(c);
        // Invert and soften the light OSM tiles into a dark map.
        tilePaint.setColorFilter(new ColorMatrixColorFilter(new float[]{
                -0.75f, 0, 0, 0, 205, 0, -0.75f, 0, 0, 210, 0, 0, -0.72f, 0, 205, 0, 0, 0, 1, 0}));
        setClipToOutline(true);
    }

    void move(double lat, double lon, float bearing) {
        this.lat = lat; this.lon = lon; this.bearing = bearing;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xFF14201B);
        float scale = Math.max(1f, getResources().getDisplayMetrics().density);
        double n = 1 << ZOOM;
        double x = (lon + 180) / 360 * n;
        double r = Math.toRadians(lat);
        double y = (1 - Math.log(Math.tan(r) + 1 / Math.cos(r)) / Math.PI) / 2 * n;
        float size = TILE * scale, cx = getWidth() / 2f, cy = getHeight() / 2f;
        for (int tx = (int) Math.floor(x - cx / size); tx <= x + cx / size; tx++) {
            for (int ty = (int) Math.floor(y - cy / size); ty <= y + cy / size; ty++) {
                Bitmap b = tile(tx, ty);
                if (b == null) continue;
                float left = cx + (float) (tx - x) * size, top = cy + (float) (ty - y) * size;
                canvas.drawBitmap(b, null, new RectF(left, top, left + size + 1, top + size + 1), tilePaint);
            }
        }
        float u = 9 * scale;
        canvas.save();
        canvas.rotate(bearing, cx, cy);
        Path arrow = new Path();
        arrow.moveTo(cx, cy - u * 1.6f); arrow.lineTo(cx + u, cy + u); arrow.lineTo(cx, cy + u * .4f);
        arrow.lineTo(cx - u, cy + u); arrow.close();
        paint.setColor(Palette.ACCENT);
        canvas.drawPath(arrow, paint);
        canvas.restore();
        paint.setColor(0xCCF4EFE4);
        paint.setTextSize(10 * scale);
        canvas.drawText("© OpenStreetMap contributors", 8 * scale, getHeight() - 6 * scale, paint);
    }

    private Bitmap tile(int x, int y) {
        String key = ZOOM + "_" + x + "_" + y;
        Bitmap b = memory.get(key);
        if (b != null) return b;
        synchronized (loading) { if (!loading.add(key)) return null; }
        pool.execute(() -> {
            try {
                File f = new File(getContext().getCacheDir(), key + ".png");
                if (!f.exists()) download("https://tile.openstreetmap.org/" + ZOOM + "/" + x + "/" + y + ".png", f);
                Bitmap loaded = BitmapFactory.decodeFile(f.getPath());
                if (loaded != null) { memory.put(key, loaded); postInvalidate(); }
                Thread.sleep(50);
            } catch (Exception e) {
                // Offline: wait before this tile may be asked for again.
                try { Thread.sleep(5000); } catch (InterruptedException ignored) { return; }
            }
            synchronized (loading) { loading.remove(key); }
        });
        return null;
    }

    private void download(String url, File out) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", "DoCar/1.0 (sa.daw.car)");
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        File part = new File(out.getPath() + ".part");
        try (InputStream in = c.getInputStream(); OutputStream o = new FileOutputStream(part)) {
            byte[] buf = new byte[8192];
            for (int k; (k = in.read(buf)) > 0; ) o.write(buf, 0, k);
        } finally {
            c.disconnect();
        }
        if (!part.renameTo(out)) throw new IOException("rename failed");
    }
}
