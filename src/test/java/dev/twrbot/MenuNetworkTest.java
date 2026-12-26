package dev.twrbot;

import java.util.*;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public final class MenuNetworkTest {
    private static void check(boolean ok) { if(!ok) throw new AssertionError("Menu protocol check failed"); }
    public static void main(String[] args) {
        var snapshot=new MenuNetwork.Snapshot(4,"minecraft:overworld",2,
            List.of(new MenuNetwork.BotRow("sorter","SORT_LOAD; cargo loaded",true,true,"minecraft:overworld",new BlockPos(2,64,-3),18,20,
                java.util.stream.IntStream.range(0,27).mapToObj(i->i==26?new MenuNetwork.CargoSlot("minecraft:coal",27):new MenuNetwork.CargoSlot("",0)).toList(),"minecraft:iron_pickaxe",true,List.of("gather mine 1 64 2 5 minecraft:coal_ore 8","deliver fuel")),
                new MenuNetwork.BotRow("old","Unloaded",false,false,"minecraft:the_nether",null,0,0,List.of())),
            List.of(new MenuNetwork.WarehouseRow("inbox","minecraft:overworld",new BlockPos(-18,65,20),"*",true),
                new MenuNetwork.WarehouseRow("fuel","minecraft:the_nether",new BlockPos(8,64,-15),"minecraft:coal,#minecraft:logs",false)),
            List.of(new MenuNetwork.GroupRow("wood",List.of("minecraft:oak_log","#minecraft:logs"))),
            List.of(new MenuNetwork.GroupRow("bulk",List.of("fuel"))),"@bulk",
            "Warehouse rules updated immediately");
        var bytes=new FriendlyByteBuf(Unpooled.buffer());
        try {
            MenuNetwork.encode(snapshot,bytes);
            check(snapshot.equals(MenuNetwork.decode(bytes)));
            check(bytes.readableBytes()==0);
        } finally {bytes.release();}
        bytes=new FriendlyByteBuf(Unpooled.buffer());
        try {
            bytes.m_130130_(4); bytes.m_130072_("minecraft:overworld",256); bytes.m_130130_(0); bytes.m_130130_(1025);
            try {MenuNetwork.decode(bytes);throw new AssertionError("Oversized snapshot accepted");}
            catch(IllegalArgumentException expected) {}
        } finally {bytes.release();}
        System.out.println("Menu snapshot codec round-trip and bounds checks passed.");
    }
}



