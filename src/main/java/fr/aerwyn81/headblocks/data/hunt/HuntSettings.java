package fr.aerwyn81.headblocks.data.hunt;

public record HuntSettings(boolean spin, int revealDistance, double melodySpeed, int hintDistance) {
    public static final int MAX_DISTANCE = 64;
    public static final double MIN_MELODY_SPEED = 0.25;
    public static final double MAX_MELODY_SPEED = 4.0;

    public HuntSettings {
        revealDistance = clamp(revealDistance);
        hintDistance = clamp(hintDistance);
        melodySpeed = Math.round(clampMelodySpeed(melodySpeed) * 100) / 100.0;
    }

    public static double clampMelodySpeed(double speed) {
        return Math.max(MIN_MELODY_SPEED, Math.min(MAX_MELODY_SPEED, speed));
    }

    public static int clampDistance(int distance) {
        return clamp(distance);
    }

    public static HuntSettings of(HuntConfig config) {
        return new HuntSettings(config.isSpinEnabled(), config.getRevealDistance(), config.getHeadClickMelodySpeed(),
                config.isHintsEnabled() ? config.getHintDistance() : 0);
    }

    public HuntSettings withSpin(boolean value) {
        return new HuntSettings(value, revealDistance, melodySpeed, hintDistance);
    }

    public HuntSettings withRevealDistance(int value) {
        return new HuntSettings(spin, value, melodySpeed, hintDistance);
    }

    public HuntSettings withMelodySpeed(double value) {
        return new HuntSettings(spin, revealDistance, value, hintDistance);
    }

    public HuntSettings withHintDistance(int value) {
        return new HuntSettings(spin, revealDistance, melodySpeed, value);
    }

    public void applyTo(HuntConfig config) {
        config.setSpinEnabled(spin);
        config.setRevealDistance(revealDistance);
        config.setHeadClickMelodySpeed(melodySpeed);
        config.setHintsEnabled(hintDistance > 0);
        if (hintDistance > 0) {
            config.setHintDistance(hintDistance);
        }
    }

    private static int clamp(int distance) {
        return Math.max(0, Math.min(MAX_DISTANCE, distance));
    }
}
