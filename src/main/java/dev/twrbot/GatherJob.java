package dev.twrbot;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
interface GatherJob {
    String status(ItemStack tool);
    void suspendPath(LogisticsBot bot);
    void tick(LogisticsBot bot,ServerLevel level,ServerPlayer player);
}
