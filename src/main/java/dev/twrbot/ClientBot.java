package dev.twrbot;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.teammoeg.frostedheart.content.climate.player.PlayerTemperatureData;
import com.teammoeg.frostedheart.content.water.capability.WaterLevelCapability;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

/**
 * Uses the installed production SRG namespace (m_/f_ names), so the offline
 * build can compile against the exact bundled Forge and Minecraft jars.
 * Never changes server inventories directly: all movement uses Baritone and
 * all transfers use ordinary client container-click packets.
 */
@Mod.EventBusSubscriber(modid = TwrBot.ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientBot {
    private enum Phase { IDLE, WALK_SOURCE, OPEN_SOURCE, LOAD,
                         WALK_TARGET, OPEN_TARGET, UNLOAD }
    private static final int PATH_TIMEOUT = 20 * 120;
    private static final int OPEN_TIMEOUT = 20 * 5;
    private static final int SETTLE = 10;
    private static final int MAX_STACKS = 27;
    private static ClientLevel world;
    private static LocalPlayer taskPlayer;
    private static BlockPos source, target;
    private static ResourceLocation item;
    private static Phase phase = Phase.IDLE;
    private static BaritoneRuntime baritone;
    private static boolean pathOwned;
    private static int elapsed, delay, requested, loadedStacks, loaded, delivered;
    private static int menuId = -1;
    private static boolean pending;
    private static boolean stopRequested;
    private static int beforePlayer, beforeContainer;
    private static String last = "Idle";
    private static int originalHotbar = -1;

    private ClientBot() {}

    private static Minecraft mc() { return Minecraft.m_91087_(); }
    private static LocalPlayer player() { return mc().f_91074_; }
    private static boolean active() { return phase != Phase.IDLE; }
    private static void say(String message) {
        if (player() != null) player().m_5661_(Component.m_237113_("[TWR Bot] " + message), false);
    }
    private static LiteralArgumentBuilder<CommandSourceStack> cmd(String name) {
        return LiteralArgumentBuilder.literal(name);
    }
    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(cmd("twrbot")
            .executes(c -> { help(); return 1; })
            .then(cmd("help").executes(c -> { help(); return 1; }))
            .then(warehouseCommand("source", true))
            .then(warehouseCommand("target", false))
            .then(cmd("status").executes(c -> { status(); return 1; }))
            .then(cmd("stop").executes(c -> { stop("Stopped by player"); return 1; }))
            .then(cmd("haul").then(RequiredArgumentBuilder
                .<CommandSourceStack, String>argument("spec", StringArgumentType.greedyString())
                .executes(c -> parseHaul(StringArgumentType.getString(c, "spec"))))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> warehouseCommand(String name, boolean isSource) {
        return cmd(name).executes(c -> mark(isSource)).then(RequiredArgumentBuilder
                .<CommandSourceStack, Integer>argument("x", IntegerArgumentType.integer())
                .then(RequiredArgumentBuilder.<CommandSourceStack, Integer>argument("y", IntegerArgumentType.integer())
                .then(RequiredArgumentBuilder.<CommandSourceStack, Integer>argument("z", IntegerArgumentType.integer())
                    .executes(c -> markAt(isSource, new BlockPos(
                            IntegerArgumentType.getInteger(c, "x"),
                            IntegerArgumentType.getInteger(c, "y"),
                            IntegerArgumentType.getInteger(c, "z")))))));
    }
    private static void help() {
        say("/twrbot source | target [x y z]: look at a single chest/barrel or specify coordinates.");
        say("/twrbot haul minecraft:coal 3: move up to 3 source stacks in one trip.");
        say("/twrbot status | stop; F8 emergency stop (also in chest screens).");
    }
    private static boolean inGame() {
        return player() != null && mc().f_91073_ != null && mc().f_91072_ != null;
    }
    private static void checkWorld() {
        ClientLevel now = mc().f_91073_;
        if (now != world || (active() && player() != taskPlayer)) {
            if (active()) stop("World or player changed");
            if (now != world) {
                source = target = null;
                world = now;
            }
        }
    }
    private static boolean warehouse(BlockPos pos) {
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(
                mc().f_91073_.m_8055_(pos).m_60734_());
        return id != null && (id.toString().equals("minecraft:chest")
                || id.toString().equals("minecraft:trapped_chest")
                || id.toString().equals("minecraft:barrel"));
    }
    private static int mark(boolean isSource) {
        checkWorld();
        if (!inGame() || active()) { say("Stop the task first; enter a world."); return 0; }
        if (!(mc().f_91077_ instanceof BlockHitResult hit)
                || hit.m_6662_() != HitResult.Type.BLOCK || !warehouse(hit.m_82425_())) {
            say("Look directly at a vanilla chest or barrel first."); return 0;
        }
        return markAt(isSource, hit.m_82425_().m_7949_());
    }
    private static int markAt(boolean isSource, BlockPos pos) {
        checkWorld();
        if (!inGame() || active()) { say("Stop the task first; enter a world."); return 0; }
        if (!warehouse(pos)) { say("No loaded vanilla chest/barrel at " + pos); return 0; }
        if (pos.equals(isSource ? target : source)) {
            say("Source and destination must differ."); return 0;
        }
        if (isSource) source = pos; else target = pos;
        say((isSource ? "Source: " : "Target: ") + pos);
        return 1;
    }

    private static String safety() {
        LocalPlayer p = player();
        if (p == null || !p.m_6084_()) return "Player unavailable/dead";
        PlayerTemperatureData temp = PlayerTemperatureData.getCapability(p).orElse(null);
        WaterLevelCapability water = WaterLevelCapability.getCapability(p).orElse(null);
        if (temp == null || water == null) return "FrostedHeart telemetry unavailable";
        return SafetyPolicy.reason(temp.getCoreBodyTemp(), p.m_21223_(),
                p.m_36324_().m_38702_(), water.getWaterLevel());
    }
    private static int parseHaul(String spec) {
        String[] parts = spec.trim().split("\\s+");
        if (parts.length == 2) {
            try {
                int count = Integer.parseInt(parts[1]);
                if (count >= 1 && count <= MAX_STACKS) return start(parts[0], count);
            } catch (NumberFormatException ignored) {}
        }
        say("Usage: /twrbot haul <namespace:item> <1-27 source stacks>");
        return 0;
    }
    private static int start(String name, int stacks) {
        checkWorld();
        if (!inGame() || active()) { say("Already running or not in a world."); return 0; }
        if (source == null || target == null || source.equals(target)) {
            say("Mark different source and target warehouses first."); return 0;
        }
        ResourceLocation id = ResourceLocation.m_135820_(name);
        if (id == null || !ForgeRegistries.ITEMS.containsKey(id)
                || id.toString().equals("minecraft:air")) { say("Unknown item: " + name); return 0; }
        if (player().f_36096_ != player().f_36095_) {
            say("Close any open inventory first."); return 0;
        }
        String reason = safety();
        if (reason != null) { say(reason); return 0; }
        item = id;
        if (playerCount() != 0) {
            say("Empty this item's stacks from your main inventory first (avoids mixing personal stock).");
            return 0;
        }
        try {
            baritone = new BaritoneRuntime();
            if (baritone.busy()) {
                say("Stop the existing Baritone task first."); baritone = null; return 0;
            }
            baritone.configure();
            originalHotbar = player().m_150109_().f_35977_;
            taskPlayer = player();
            requested = stacks;
            loadedStacks = loaded = delivered = 0;
            last = "Running";
            transition(Phase.WALK_SOURCE);
            delay = 5; // let command chat close before pathing
            say("Starting haul: " + id + ", up to " + stacks + " source stacks.");
            return 1;
        } catch (RuntimeException | LinkageError e) {
            stop("Baritone unavailable: " + e.getMessage());
            return 0;
        }
    }
    private static void status() {
        checkWorld();
        say("Phase=" + phase + "; " + last + "; source=" + source + "; target=" + target
                + "; loaded=" + loaded + "; delivered=" + delivered);
        if (inGame()) {
            PlayerTemperatureData t = PlayerTemperatureData.getCapability(player()).orElse(null);
            WaterLevelCapability w = WaterLevelCapability.getCapability(player()).orElse(null);
            if (t != null && w != null)
                say(String.format(java.util.Locale.ROOT,
                    "Core %.2f C | health %.1f | food %d | water %d",
                    37.0 + t.getCoreBodyTemp(), player().m_21223_(),
                    player().m_36324_().m_38702_(), w.getWaterLevel()));
        }
    }
    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        if (active() && event.getKey() == GLFW.GLFW_KEY_F8 && event.getAction() == GLFW.GLFW_PRESS)
            stopRequested = true;
    }
    @SubscribeEvent
    public static void screenKey(ScreenEvent.KeyPressed.Pre event) {
        if (active() && event.getKeyCode() == GLFW.GLFW_KEY_F8) {
            stopRequested = true;
            event.setCanceled(true);
        }
    }
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        checkWorld();
        if (!active()) return;
        try {
            if (stopRequested) { stop("Emergency stop (F8)"); return; }
            if (!inGame()) { stop("Disconnected"); return; }
            if (mc().f_91080_ != null && !(mc().f_91080_ instanceof ChatScreen)
                    && (phase == Phase.WALK_SOURCE || phase == Phase.WALK_TARGET)) {
                stop("Unexpected screen opened"); return;
            }
            String reason = safety();
            if (reason != null) { stop(reason); return; }
            elapsed++;
            if (delay > 0) { delay--; return; }
            switch (phase) {
                case WALK_SOURCE -> walk(source, Phase.OPEN_SOURCE);
                case WALK_TARGET -> walk(target, Phase.OPEN_TARGET);
                case OPEN_SOURCE -> open(Phase.LOAD);
                case OPEN_TARGET -> open(Phase.UNLOAD);
                case LOAD -> transfer(true);
                case UNLOAD -> transfer(false);
                default -> {}
            }
        } catch (RuntimeException | LinkageError e) {
            stop("Error: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static void transition(Phase next) {
        phase = next;
        elapsed = 0;
        delay = 0;
        pending = false;
        menuId = -1;
    }
    private static BlockHitResult reachable(BlockPos pos) {
        LocalPlayer p = player();
        Vec3 eye = p.m_146892_();
        Vec3 center = Vec3.m_82512_(pos);
        // Conservative interaction reach; a real ray must hit the chosen block.
        if (eye.m_82557_(center) > 3.9 * 3.9) return null;
        BlockHitResult hit = mc().f_91073_.m_45547_(new ClipContext(
                eye, center, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        return hit.m_6662_() == HitResult.Type.BLOCK && pos.equals(hit.m_82425_()) ? hit : null;
    }
    private static void walk(BlockPos pos, Phase opening) {
        if (elapsed > PATH_TIMEOUT) { stop("Path timeout"); return; }
        if (player().f_36096_ != player().f_36095_) { stop("Unexpected container"); return; }
        BlockHitResult hit = reachable(pos);
        if (hit != null) {
            if (!warehouse(pos)) { stop("Warehouse block missing or changed"); return; }
            cancelPath();
            if (player().m_6144_()) { stop("Release sneak before opening warehouse"); return; }
            InteractionHand hand = emptyHand();
            if (hand == null) { stop("Leave an empty hand or hotbar slot for safe interaction"); return; }
            transition(opening);
            mc().f_91072_.m_233732_(player(), hand, hit);
            delay = 5;
            return;
        }
        if (!pathOwned) {
            pathOwned = true;
            baritone.pathTo(pos);
        }
        // No re-issuing goals indefinitely: impossible paths are bounded by PATH_TIMEOUT.
    }
    private static InteractionHand emptyHand() {
        LocalPlayer p = player();
        if (p.m_21205_().m_41619_()) return InteractionHand.MAIN_HAND;
        if (p.m_21206_().m_41619_()) return InteractionHand.OFF_HAND;
        for (int i = 0; i < 9; i++) {
            if (p.m_150109_().f_35974_.get(i).m_41619_()) {
                p.m_150109_().f_35977_ = i;
                return InteractionHand.MAIN_HAND;
            }
        }
        return null;
    }
    private static void open(Phase next) {
        if (elapsed > OPEN_TIMEOUT) { stop("Warehouse did not open"); return; }
        if (player().f_36096_ == player().f_36095_) return;
        if (!(player().f_36096_ instanceof ChestMenu menu) || menu.m_39265_() != 3
                || menu.f_38839_.size() != 63) {
            stop("Only single vanilla chests/barrels supported; no items moved"); return;
        }
        transition(next);
        menuId = menu.f_38840_;
        delay = SETTLE;
    }
    private static boolean matches(ItemStack stack) {
        return !stack.m_41619_() && item.equals(ForgeRegistries.ITEMS.getKey(stack.m_41720_()));
    }
    private static int playerCount() {
        int total = 0;
        for (ItemStack stack : player().m_150109_().f_35974_)
            if (matches(stack)) total += stack.m_41613_();
        return total;
    }
    private static int containerCount(ChestMenu menu) {
        int count = 0;
        for (int i = 0; i < 27; i++) {
            ItemStack s = menu.m_38853_(i).m_7993_();
            if (matches(s)) count += s.m_41613_();
        }
        return count;
    }
    private static void transfer(boolean loading) {
        if (!(player().f_36096_ instanceof ChestMenu menu)
                || menu.f_38840_ != menuId || !menu.m_142621_().m_41619_()) {
            stop("Container changed or cursor is holding an item"); return;
        }
        int carried = playerCount();
        if (pending) {
            int moved = TransferCheck.moved(loading, beforePlayer, carried,
                    beforeContainer, containerCount(menu));
            pending = false;
            if (moved < 0) { stop("Inventory changed unexpectedly; inspect manually"); return; }
            if (moved == 0) {
                if (loading && loaded > 0) depart();
                else stop(loading ? "No room to load item" : "Destination full; remaining cargo kept");
                return;
            }
            if (loading) { loaded += moved; loadedStacks++; } else delivered += moved;
        }
        if (carried != loaded - delivered) {
            stop("Cargo count changed externally; inspect inventory"); return;
        }
        if (loading && loadedStacks >= requested) { depart(); return; }
        if (!loading && carried == 0) { stop("Delivered " + delivered + " items"); return; }
        int start = loading ? 0 : 27;
        int end = loading ? 27 : 63;
        for (int i = start; i < end; i++) {
            if (!matches(menu.m_38853_(i).m_7993_())) continue;
            beforePlayer = carried;
            beforeContainer = containerCount(menu);
            pending = true;
            mc().f_91072_.m_171799_(menuId, i, 0, ClickType.QUICK_MOVE, player());
            delay = SETTLE;
            return;
        }
        if (loading && loaded > 0) depart();
        else stop(loading ? "Source has no matching stock" : "Cargo not found in menu");
    }
    private static void depart() {
        closeOwnedMenu();
        transition(Phase.WALK_TARGET);
        delay = 5;
        say("Loaded " + loaded + " items; heading to destination.");
    }
    private static void closeOwnedMenu() {
        if (player() != null && player() == taskPlayer && mc().f_91073_ == world
                && menuId >= 0 && player().f_36096_.f_38840_ == menuId
                && player().f_36096_.m_142621_().m_41619_()) player().m_6915_();
        menuId = -1;
    }
    private static void cancelPath() {
        if (pathOwned && baritone != null) {
            baritone.cancel();
            pathOwned = false;
        }
    }
    private static void stop(String why) {
        try { cancelPath(); } catch (RuntimeException | LinkageError ignored) {}
        try { closeOwnedMenu(); } catch (RuntimeException | LinkageError ignored) {}
        if (baritone != null) {
            try { baritone.restore(); } catch (RuntimeException | LinkageError ignored) {}
        }
        if (originalHotbar >= 0 && player() != null && player() == taskPlayer)
            player().m_150109_().f_35977_ = originalHotbar;
        originalHotbar = -1;
        baritone = null;
        taskPlayer = null;
        pathOwned = false;
        stopRequested = false;
        transition(Phase.IDLE);
        last = why;
        say(why + " | verified loaded=" + loaded + ", delivered=" + delivered
                + ". If interrupted mid-click, inspect inventory before restarting.");
    }

}
