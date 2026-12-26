package dev.twrbot;

public final class PolicyTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Policy check failed");
    }
    public static void main(String[] args) {
        check(SafetyPolicy.reason(0, 20, 20, 20) == null);
        check(SafetyPolicy.reason(-1, 20, 20, 20) != null);
        check(SafetyPolicy.reason(1, 20, 20, 20) != null);
        check(SafetyPolicy.reason(0, 8, 20, 20) != null);
        check(SafetyPolicy.reason(0, 20, 6, 20) != null);
        check(SafetyPolicy.reason(0, 20, 20, 6) != null);
        check(SafetyPolicy.reason(Float.NaN, 20, 20, 20) != null);
        check(TransferCheck.moved(true, 0, 64, 130, 66) == 64);
        check(TransferCheck.moved(false, 64, 0, 5, 69) == 64);
        check(TransferCheck.moved(false, 64, 64, 5, 5) == 0);
        check(TransferCheck.moved(true, 0, 64, 130, 120) == -1);
        check(TransferCheck.moved(true, 64, 0, 5, 69) == -1);
        System.out.println("12 policy and transfer checks passed.");
    }
}
