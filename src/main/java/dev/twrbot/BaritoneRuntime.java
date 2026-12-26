package dev.twrbot;

import net.minecraft.core.BlockPos;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Exact adapter for the user's obfuscated Baritone standalone 1.10.5 jar.
 * Descriptors checked with javap against the installed nested jar. Return
 * types are essential: the shrinker overloads methods solely by return type.
 * No chat dispatch and no dependence on command prefix settings.
 */
final class BaritoneRuntime {
    private final Object pathing, custom, controller, settings;
    private final Class<?> goalType;
    private final java.lang.reflect.Constructor<?> goalConstructor;
    private final List<Setting> changed = new ArrayList<>();
    private record Setting(Object holder, Field value, Object old) {}

    BaritoneRuntime() {
        try {
            Class<?> api = type("baritone.c");
            Object provider = call(api, null, "a", type("baritone.api.IBaritoneProvider"));
            Object bot = call(type("baritone.api.IBaritoneProvider"), provider, "a", type("baritone.d"));
            pathing = call(type("baritone.d"), bot, "a", type("baritone.g"));
            custom = call(type("baritone.d"), bot, "a", type("baritone.ch"));
            controller = call(type("baritone.d"), bot, "a", type("baritone.bo"));
            settings = call(api, null, "a", type("baritone.e"));
            goalType = type("baritone.bp");
            goalConstructor = type("baritone.bt").getConstructor(BlockPos.class);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Incompatible Baritone standalone build", e);
        }
    }
    private static Class<?> type(String name) throws ClassNotFoundException {
        return Class.forName(name, false, BaritoneRuntime.class.getClassLoader());
    }
    private static Object call(Class<?> owner, Object receiver, String name, Class<?> returned,
                               Object... args) throws ReflectiveOperationException {
        for (Method m : owner.getMethods()) {
            if (m.getName().equals(name) && m.getReturnType() == returned
                    && m.getParameterCount() == args.length) {
                Class<?>[] params = m.getParameterTypes();
                boolean match = true;
                for (int i = 0; i < params.length; i++)
                    if (args[i] == null ? params[i].isPrimitive() : !params[i].isInstance(args[i]))
                        match = false;
                if (match) return m.invoke(receiver, args);
            }
        }
        throw new NoSuchMethodException(owner.getName() + "." + name + " -> " + returned);
    }
    boolean busy() {
        try {
            if ((boolean) call(type("baritone.g"), pathing, "a", boolean.class)
                    || (boolean) call(type("baritone.g"), pathing, "b", boolean.class)
                    || (boolean) call(type("baritone.cf"), custom, "a", boolean.class)) return true;
            Optional<?> controlling = (Optional<?>) call(type("baritone.bo"), controller, "a", Optional.class);
            return controlling.isPresent()
                    && (boolean) call(type("baritone.cf"), controlling.get(), "a", boolean.class);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    void pathTo(BlockPos pos) {
        try {
            Object goal = goalConstructor.newInstance(pos);
            call(type("baritone.ch"), custom, "b", void.class, goal); // setGoalAndPath
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    void cancel() {
        try {
            // cancelEverything; if a movement cannot be cancelled normally,
            // forceCancel so an emergency stop does not restart that process.
            if (!(boolean) call(type("baritone.g"), pathing, "c", boolean.class))
                call(type("baritone.g"), pathing, "a", void.class);
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    void configure() {
        try {
            for (String name : List.of("allowBreak", "allowPlace", "allowSprint",
                    "allowParkour", "allowParkourPlace", "allowWaterBucketFall",
                    "allowInventory")) set(name, false);
            set("allowBreakAnyway", new ArrayList<>());
        } catch (ReflectiveOperationException e) {
            restore();
            throw new IllegalStateException("Could not apply safe path settings", e);
        }
    }
    private void set(String name, Object replacement) throws ReflectiveOperationException {
        Object holder = settings.getClass().getField(name).get(settings);
        // Setting<T>.value is obfuscated to Object a, distinct from boolean a.
        for (Field field : holder.getClass().getFields()) {
            if (field.getName().equals("a") && field.getType() == Object.class) {
                changed.add(new Setting(holder, field, field.get(holder)));
                field.set(holder, replacement);
                return;
            }
        }
        throw new NoSuchFieldException(name + ".value");
    }
    void restore() {
        IllegalStateException problem = null;
        for (int i = changed.size() - 1; i >= 0; i--) {
            Setting s = changed.get(i);
            try { s.value.set(s.holder, s.old); }
            catch (IllegalAccessException e) { problem = new IllegalStateException(e); }
        }
        changed.clear();
        if (problem != null) throw problem;
    }
}
