package dev.arcana.staves.rules;

/** Plain-Java checks of levitation (Flight): {@code ./gradlew :staves:rulesSelfTest}. No JUnit, no Minecraft. */
public final class FlightSelfTest {
    private static int checks = 0;
    private static int failures = 0;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-6;
    }

    private static final double S = Flight.SECONDS;

    private static void ticks(Flight f, int n, boolean jump, boolean ground) {
        for (int i = 0; i < n; i++) {
            f.tick(S, jump, ground, true);
        }
    }

    /** Ticks spent rising while jump is held for {@code n} ticks in the air. */
    private static int hold(Flight f, double seconds, int n) {
        int up = 0;
        for (int i = 0; i < n; i++) {
            f.tick(seconds, true, false, true);
            up += f.rising() ? 1 : 0;
        }
        return up;
    }

    private static void charge() {
        Flight f = new Flight();
        check(f.isFull() && near(f.share(), 1) && near(f.secondsLeft(), S), "a new player starts full");
        ticks(f, 5, true, true);
        check(!f.rising() && f.isFull(), "jump held on the ground is a jump, not flight");
        check(hold(f, S, 200) == 60, "a full charge lasts 3 seconds");
        check(near(f.share(), 0) && !f.rising(), "then it is empty and you fall");

        ticks(f, 100, true, false);
        check(near(f.secondsLeft(), 0), "nothing comes back while jump is held");
        ticks(f, 1, false, false);
        check(near(f.secondsLeft(), 0.02), "after the wait, letting go brings it back at once");
        ticks(f, 49, false, false);
        check(near(f.secondsLeft(), 1.0), "2.5 seconds in the air give 1 second back");
        check(hold(f, S, 100) == 20, "which is what you can use");
    }

    private static void refill() {
        Flight f = new Flight();
        hold(f, S, 60);
        ticks(f, Flight.AIR_WAIT, false, false);
        check(near(f.secondsLeft(), 0), "in the air it waits first");
        ticks(f, 1, false, false);
        check(f.secondsLeft() > 0, "and then starts");

        f = new Flight();
        hold(f, S, 60);
        ticks(f, 9, false, true);
        check(!f.isFull(), "the ground fills it fast, but not at once");
        ticks(f, 1, false, true);
        check(f.isFull(), "empty to full takes half a second on the ground");
        ticks(f, 50, false, true);
        check(near(f.secondsLeft(), S), "and never goes above full");

        // Landing with jump still held refills too, and the next jump can fly again.
        f = new Flight();
        hold(f, S, 100);
        ticks(f, 10, true, true);
        check(f.isFull() && hold(f, S, 100) == 60, "landing with jump held refills and flies again");
    }

    private static void tapping() {
        Flight f = new Flight();
        ticks(f, 1, true, false);
        ticks(f, 1, false, false);
        check(near(f.secondsLeft(), S - 0.15), "a one-tick press costs three ticks");
        ticks(f, 1, true, false);
        ticks(f, 3, true, false);
        double before = f.secondsLeft();
        ticks(f, 1, false, false);
        check(near(f.secondsLeft(), before), "a longer press costs only what it used");

        // One tick on, one off: the charge is gone after 20 presses, each good for one tick of rising.
        f = new Flight();
        int up = 0;
        for (int i = 0; i < 40; i++) {
            f.tick(S, i % 2 == 0, false, true);
            up += f.rising() ? 1 : 0;
        }
        check(up == 20 && near(f.secondsLeft(), 0), "tapping gives a third of what holding gives");
    }

    private static void whereItWorks() {
        Flight f = new Flight();
        f.tick(S, true, false, false);
        check(!f.rising() && f.isFull(), "no flight in water, on ladders, in Creative");
        ticks(f, 10, true, false);
        check(f.rising(), "coming out of the water with jump held, it starts");
        f.tick(S, true, false, false);
        check(!f.rising(), "and it stops going back in");
    }

    private static void perks() {
        Flight f = new Flight();
        f.tick(2 * S, false, true, true);
        check(near(f.secondsLeft(), S * 2), "a new player with a longer flight starts full too");
        check(hold(f, 2 * S, 300) == 120, "twice as long: 6 seconds");

        f = new Flight();
        ticks(f, 1, false, true);
        f.tick(2 * S, false, false, true);
        check(near(f.secondsLeft(), S + 0.02), "getting the perk in the air adds room, not charge");
        f.tick(2 * S, false, true, true);
        f.tick(S, false, true, true);
        check(near(f.secondsLeft(), S) && f.isFull(), "losing it cuts the charge to the old maximum");

        f = new Flight();
        hold(f, S, 60);
        for (int i = 0; i < Flight.AIR_WAIT + 50; i++) {
            f.tick(S, 1.15, false, false, true);
        }
        check(near(f.secondsLeft(), 1.15), "it can come back faster in the air");

        f = new Flight();
        check(hold(f, 0, 20) == 0 && near(f.share(), 0) , "no flight at all with a time of 0");

        f = new Flight();
        hold(f, S, 60);
        f.setSecondsLeft(f.secondsLeft() + 1.2);
        check(near(f.secondsLeft(), 1.2), "a kill can give some back");
        check(hold(f, S, 100) == 24, "and it lifts you at once, with jump still held");
        f.setSecondsLeft(100);
        check(f.isFull(), "but never above full");
    }

    private static void speed() {
        double full = Flight.SPEED / 20;
        double v = Flight.rise(0, Flight.SPEED);
        check(v > 0 && v < full, "speed builds up");
        for (int i = 0; i < 6; i++) {
            v = Flight.rise(v, Flight.SPEED);
        }
        check(v > 0.99 * full && v <= full, "to full speed in about a third of a second");
        check(near(Flight.rise(1.2, Flight.SPEED), 1.2), "a blast's push is not slowed down");
        v = -1.5;
        int n = 0;
        while (v < 0) {
            v = Flight.rise(v, Flight.SPEED);
            n++;
        }
        check(n == 2, "a fast fall turns around in a moment (" + n + " ticks)");
        check(Flight.rise(0, 17.5) > Flight.rise(0, 10), "faster with a perk");
    }

    public static void main(String[] args) {
        charge();
        refill();
        tapping();
        whereItWorks();
        perks();
        speed();
        shake();
        System.out.println("rules self-test: " + checks + " checks, " + failures + " failures");
        if (failures > 0) {
            System.exit(1);
        }
    }

    /** The picture's shaking (Shake). */
    private static void shake() {
        check(Shake.left(150, 0) == 150 && Shake.left(150, 0.3) < 60, "a shake dies away");
        check(Shake.left(150, 0.9) > 0 && Shake.left(150, 1.5) == 0 && Shake.left(10, 0.7) == 0, "the gods' is the longest, about a second");
        double before = 0;
        for (double s = 5; s < 1000; s *= 2) {
            check(Shake.degrees(s) > before && Shake.degrees(s) < Shake.MOST, "stronger is further, up to a limit, at " + s);
            before = Shake.degrees(s);
        }
        check(Shake.degrees(0) == 0, "no shake, no jump");
        check(Shake.ofBlast(0.9, 0) == 0 && Shake.ofBlast(1, 0) > 0, "the smallest bolts don't shake");
        check(Shake.ofBlast(3, 0) > Shake.ofBlast(2, 0) && near(Shake.ofBlast(40, 0), 60), "larger blasts shake more, up to a limit");
        check(near(Shake.ofBlast(3, 5), Shake.ofBlast(3, 0)) && Shake.ofBlast(3, 30) < Shake.ofBlast(3, 5) && Shake.ofBlast(3, 60) == 0,
                "less from afar");
        double x = 0;
        double y = 0;
        int turns = 0;
        for (int i = 0; i < 4000; i++) {
            double[] a = Shake.place(i * 0.005);
            double[] b = Shake.place((i + 1) * 0.005);
            check(Math.abs(a[0]) <= 1 && Math.abs(a[1]) <= 1, "it stays within its strength");
            turns += a[1] * b[1] < 0 ? 1 : 0;
            x += a[0];
            y += a[1];
        }
        check(Math.abs(x / 4000) < 0.05 && Math.abs(y / 4000) < 0.05, "around the middle");
        check(turns > 500, "it jumps up and down: " + turns);
    }

    private FlightSelfTest() {
    }
}
