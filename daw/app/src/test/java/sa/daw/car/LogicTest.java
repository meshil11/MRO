package sa.daw.car;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class LogicTest {
    @Test public void modesChangeOnlyAfterTheirDelay() {
        Modes m = new Modes();
        assertEquals(Modes.Mode.PARKED, m.update(0, 0));
        assertEquals(Modes.Mode.DRIVING, m.update(20, 1_000));
        assertEquals(Modes.Mode.DRIVING, m.update(0, 2_000));
        assertEquals(Modes.Mode.DRIVING, m.update(0, 40_000));
        assertEquals(Modes.Mode.PARKED, m.update(0, 47_000));
        m.update(20, 48_000);
        assertEquals(Modes.Mode.DRIVING, m.update(120, 49_000));
        assertEquals(Modes.Mode.HIGHWAY, m.update(120, 139_000));
        assertEquals(Modes.Mode.HIGHWAY, m.update(50, 140_000));
        assertEquals(Modes.Mode.DRIVING, m.update(50, 200_000));
    }

    /** Jeddah, 24 Dec 2026: Maghrib 17:48 as shown in a published Saudi car app screenshot. */
    @Test public void jeddahMaghrib() {
        int[] t = Prayer.times(2026, 12, 24, 21.54, 39.17, 3, false);
        assertEquals(17 * 60 + 48, t[4], 2);
        assertEquals(t[4] + 90, t[5]);
    }

    @Test public void prayerCardWindow() {
        int[] t = {300, 400, 700, 900, 1000, 1090};
        assertEquals(-1, Prayer.due(t, 284));
        assertEquals(0, Prayer.due(t, 285));
        assertEquals(4, Prayer.due(t, 1010));
        assertEquals(-1, Prayer.due(t, 400));
    }
}
