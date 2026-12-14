package fr.aerwyn81.headblocks.data.hunt;

public final class HuntSettings {
    public static final int MAX_DISTANCE = 64;
    public static final double MIN_MELODY_SPEED = 0.25;
    public static final double MAX_MELODY_SPEED = 4.0;

    private HuntSettings() {
    }

    public static double clampMelodySpeed(double speed) {
        return Math.max(MIN_MELODY_SPEED, Math.min(MAX_MELODY_SPEED, speed));
    }

    public static int clampDistance(int distance) {
        return Math.max(0, Math.min(MAX_DISTANCE, distance));
    }
}
