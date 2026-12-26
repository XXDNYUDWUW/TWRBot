package dev.twrbot;

/** Guard against incorrect SRG method mappings placing a new entity at origin. */
final class SpawnPosition {
    static boolean matches(double x,double y,double z,double expectedX,double expectedY,double expectedZ) {
        return Math.abs(x-expectedX)<1e-5 && Math.abs(y-expectedY)<1e-5 && Math.abs(z-expectedZ)<1e-5;
    }
}
