package dev.twrbot;

/** Thresholds are for Minecraft gameplay, not real-world body temperatures. */
final class SafetyPolicy {
    static String reason(float coreOffset, float health, int food, int water) {
        if (!Float.isFinite(coreOffset) || Math.abs(coreOffset) > 60)
            return "Temperature unavailable";
        if (coreOffset <= -1.0f) return "Body temperature too low";
        if (coreOffset >= 1.0f) return "Body temperature too high";
        if (health <= 8) return "Health too low";
        if (food <= 6) return "Hunger too low";
        if (water <= 6) return "Water too low";
        return null;
    }
}
