package sa.daw.car;

/** Picks the driving mode from GPS speed, with delays so the screen does not flicker. */
public final class Modes {
    public enum Mode { PARKED, DRIVING, HIGHWAY }

    private Mode mode = Mode.PARKED;
    private Mode pending;
    private long since;

    public Mode mode() { return mode; }

    public Mode update(double kmh, long nowMs) {
        Mode want = mode;
        long wait = 0;
        switch (mode) {
            case PARKED:
                if (kmh >= 8) want = Mode.DRIVING;
                break;
            case DRIVING:
                if (kmh < 3) { want = Mode.PARKED; wait = 45_000; }
                else if (kmh >= 100) { want = Mode.HIGHWAY; wait = 90_000; }
                break;
            case HIGHWAY:
                if (kmh < 70) { want = Mode.DRIVING; wait = 60_000; }
                break;
        }
        if (want == mode) { pending = null; return mode; }
        if (want != pending) { pending = want; since = nowMs; }
        if (nowMs - since >= wait) { mode = want; pending = null; }
        return mode;
    }
}
