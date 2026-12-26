package dev.twrbot;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.core.BlockPos;

/** Validate the actual standalone jar descriptors without starting Minecraft. */
public final class RuntimeShapeTest {
    private static Class<?> type(String name) throws Exception {
        return Class.forName(name, false, RuntimeShapeTest.class.getClassLoader());
    }
    private static void method(String owner, String name, Class<?> result, Class<?>... params) throws Exception {
        for (Method m : type(owner).getMethods())
            if (m.getName().equals(name) && m.getReturnType() == result
                    && Arrays.equals(params, m.getParameterTypes())) return;
        throw new AssertionError("Missing runtime signature: " + owner + "." + name);
    }
    public static void main(String[] args) throws Exception {
        method("baritone.c", "a", type("baritone.api.IBaritoneProvider"));
        method("baritone.c", "a", type("baritone.e"));
        method("baritone.api.IBaritoneProvider", "a", type("baritone.d"));
        method("baritone.d", "a", type("baritone.g"));
        method("baritone.d", "a", type("baritone.ch"));
        method("baritone.d", "a", type("baritone.bo"));
        method("baritone.g", "a", boolean.class);
        method("baritone.g", "b", boolean.class);
        method("baritone.g", "c", boolean.class);
        method("baritone.g", "a", void.class);
        method("baritone.cf", "a", boolean.class);
        method("baritone.bo", "a", Optional.class);
        method("baritone.ch", "b", void.class, type("baritone.bp"));
        type("baritone.bt").getConstructor(BlockPos.class);
        for (String name : new String[]{"allowBreak", "allowPlace", "allowSprint",
                "allowParkour", "allowParkourPlace", "allowWaterBucketFall", "allowInventory", "allowBreakAnyway"})
            type("baritone.e").getField(name);
        if (Arrays.stream(type("baritone.e$b").getFields()).noneMatch(
                f -> f.getName().equals("a") && f.getType() == Object.class))
            throw new AssertionError("Missing Setting.value");
        method("net.minecraft.client.player.LocalPlayer", "m_6915_", void.class);
        method("com.teammoeg.frostedheart.content.climate.player.PlayerTemperatureData", "getCoreBodyTemp", float.class);
        method("com.teammoeg.frostedheart.content.water.capability.WaterLevelCapability", "getWaterLevel", int.class);
        System.out.println("Installed Baritone, Minecraft and FrostedHeart runtime signatures verified.");
    }
}
