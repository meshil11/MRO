package sa.daw.car;

/** Umm al-Qura prayer times. Results are minutes after local midnight. */
public final class Prayer {
    public static final String[] NAMES = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};

    public static int[] times(int year, int month, int day, double lat, double lon, double utcOffset, boolean ramadan) {
        if (month <= 2) { year--; month += 12; }
        int a = year / 100;
        double jd = Math.floor(365.25 * (year + 4716)) + Math.floor(30.6001 * (month + 1)) + day + 2 - a + a / 4 - 1524.5;
        double d = jd + 0.5 - lon / 360 - 2451545.0;
        double g = rad(357.529 + 0.98560028 * d);
        double q = 280.459 + 0.98564736 * d;
        double l = rad(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g));
        double e = rad(23.439 - 0.00000036 * d);
        double decl = Math.asin(Math.sin(e) * Math.sin(l));
        double ra = Math.toDegrees(Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l))) / 15;
        double eqt = q / 15 - ra;
        eqt -= 24 * Math.floor(eqt / 24 + 0.5);
        double noon = 12 + utcOffset - lon / 15 - eqt;
        double la = rad(lat);
        double sun = hours(rad(-0.833), la, decl);
        double asr = Math.atan(1 / (1 + Math.tan(Math.abs(la - decl))));
        double maghrib = noon + sun;
        double[] t = {noon - hours(rad(-18.5), la, decl), noon - sun, noon,
                noon + hours(asr, la, decl), maghrib, maghrib + (ramadan ? 2.0 : 1.5)};
        int[] out = new int[t.length];
        for (int i = 0; i < t.length; i++) out[i] = (int) Math.round(t[i] * 60);
        return out;
    }

    /** Index of the prayer to show: from 15 minutes before it until 10 after, else -1. Sunrise is skipped. */
    public static int due(int[] times, int now) {
        for (int i = 0; i < times.length; i++) {
            if (i != 1 && now >= times[i] - 15 && now <= times[i] + 10) return i;
        }
        return -1;
    }

    private static double hours(double altitude, double lat, double decl) {
        double c = (Math.sin(altitude) - Math.sin(lat) * Math.sin(decl)) / (Math.cos(lat) * Math.cos(decl));
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, c)))) / 15;
    }

    private static double rad(double deg) { return Math.toRadians(deg); }
}
