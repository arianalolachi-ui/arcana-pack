package dev.arcana.staves.engine;

/** A colour that a modifier gives a projectile, whatever it is. */
public enum Tint {
    RED(0xFF3A3A),
    ORANGE(0xFF9A2A),
    YELLOW(0xFFEC4A),
    GREEN(0x4AFF6A),
    BLUE(0x4A8AFF),
    PURPLE(0xB84AFF),
    /** All of them in turn. */
    RAINBOW(0xFFFFFF),
    /** Nothing to see but where it hits. */
    INVISIBLE(0);

    private static final Tint[] COLOURS = {RED, ORANGE, YELLOW, GREEN, BLUE, PURPLE};

    private final int rgb;

    Tint(int rgb) {
        this.rgb = rgb;
    }

    /** Its colour at a moment, 0xRRGGBB. */
    public int rgb(int age) {
        return this == RAINBOW ? COLOURS[Math.floorMod(age, COLOURS.length)].rgb : rgb;
    }
}
