package com.frontier.core.zone;

/**
 * Pure spatial calculator that classifies 2D world coordinates {@code (x, z)}
 * into concentric frontier zones around a configurable center.
 */
public final class ZoneCalculator {

    public static final double DEFAULT_CENTER_X = 0.0;
    public static final double DEFAULT_CENTER_Z = 0.0;
    public static final double DEFAULT_GREEN_RADIUS = 350.0;
    public static final double DEFAULT_YELLOW_RADIUS = 900.0;
    public static final double DEFAULT_RED_RADIUS = 1600.0;

    /**
     * Concentric frontier zone classifications ordered from safest (innermost) to out-of-bounds.
     */
    public enum ZoneType {
        GREEN,
        YELLOW,
        RED,
        OUT_OF_BOUNDS
    }

    private final double centerX;
    private final double centerZ;
    private final double greenRadius;
    private final double yellowRadius;
    private final double redRadius;

    /**
     * Creates a calculator centered at {@code (0.0, 0.0)} with default radii
     * ({@code 350.0}, {@code 900.0}, {@code 1600.0}).
     */
    public ZoneCalculator() {
        this(
                DEFAULT_CENTER_X,
                DEFAULT_CENTER_Z,
                DEFAULT_GREEN_RADIUS,
                DEFAULT_YELLOW_RADIUS,
                DEFAULT_RED_RADIUS
        );
    }

    /**
     * Creates a calculator with a custom center and strictly increasing positive finite radii.
     *
     * @param centerX      center X coordinate (must be finite)
     * @param centerZ      center Z coordinate (must be finite)
     * @param greenRadius  outer inclusive radius of {@link ZoneType#GREEN} (must be finite and &gt; 0)
     * @param yellowRadius outer inclusive radius of {@link ZoneType#YELLOW} (must be finite and &gt; greenRadius)
     * @param redRadius    outer inclusive radius of {@link ZoneType#RED} (must be finite and &gt; yellowRadius)
     * @throws IllegalArgumentException if any center coordinate is non-finite or radii are invalid
     */
    public ZoneCalculator(
            double centerX,
            double centerZ,
            double greenRadius,
            double yellowRadius,
            double redRadius
    ) {
        if (!Double.isFinite(centerX) || !Double.isFinite(centerZ)) {
            throw new IllegalArgumentException("Center coordinates must be finite.");
        }
        if (!Double.isFinite(greenRadius) || greenRadius <= 0.0) {
            throw new IllegalArgumentException("Green radius must be finite and > 0.");
        }
        if (!Double.isFinite(yellowRadius) || yellowRadius <= greenRadius) {
            throw new IllegalArgumentException("Yellow radius must be finite and > greenRadius.");
        }
        if (!Double.isFinite(redRadius) || redRadius <= yellowRadius) {
            throw new IllegalArgumentException("Red radius must be finite and > yellowRadius.");
        }
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.greenRadius = greenRadius;
        this.yellowRadius = yellowRadius;
        this.redRadius = redRadius;
    }

    /**
     * Classifies {@code (x, z)} into a {@link ZoneType} using Euclidean distance
     * {@code Math.hypot(x - centerX, z - centerZ)}.
     *
     * <p>Non-finite coordinates ({@code NaN} or {@code Infinity}) return {@link ZoneType#OUT_OF_BOUNDS}.
     * Zone boundaries are inclusive on the outer edge of {@code GREEN}, {@code YELLOW}, and {@code RED}.
     *
     * @param x world X coordinate
     * @param z world Z coordinate
     * @return the classified {@link ZoneType}
     */
    public ZoneType classify(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) {
            return ZoneType.OUT_OF_BOUNDS;
        }
        double distance = Math.hypot(x - centerX, z - centerZ);
        if (!Double.isFinite(distance)) {
            return ZoneType.OUT_OF_BOUNDS;
        }
        if (distance <= greenRadius) {
            return ZoneType.GREEN;
        }
        if (distance <= yellowRadius) {
            return ZoneType.YELLOW;
        }
        if (distance <= redRadius) {
            return ZoneType.RED;
        }
        return ZoneType.OUT_OF_BOUNDS;
    }

    /**
     * Computes the Euclidean distance from the configured center to {@code (x, z)}.
     *
     * @param x world X coordinate
     * @param z world Z coordinate
     * @return distance from center, or {@link Double#NaN} if either coordinate is non-finite
     */
    public double distanceFromCenter(double x, double z) {
        if (!Double.isFinite(x) || !Double.isFinite(z)) {
            return Double.NaN;
        }
        return Math.hypot(x - centerX, z - centerZ);
    }

    public double getCenterX() {
        return centerX;
    }

    public double getCenterZ() {
        return centerZ;
    }

    public double getGreenRadius() {
        return greenRadius;
    }

    public double getYellowRadius() {
        return yellowRadius;
    }

    public double getRedRadius() {
        return redRadius;
    }
}
