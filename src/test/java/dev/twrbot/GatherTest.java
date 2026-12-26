package dev.twrbot;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;

public final class GatherTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError("Gather regression");}
    public static void main(String[] args)throws Exception {
        var center=new BlockPos(123,71,-89);
        var service=new GatherService(center);
        check(service.phase()==GatherService.Phase.UNLOAD);service.block();check(service.phase()==GatherService.Phase.BLOCKED);
        service.block();service.resume();check(service.phase()==GatherService.Phase.UNLOAD);
        service.returning();service.block();service.resume();check(service.phase()==GatherService.Phase.RETURN);check(service.origin.equals(center));
        var tunnel=ExcavationPlan.tunnel(new BlockPos(0,64,0),"east",10,3,2);
        check(tunnel.blocks.size()==60&&new HashSet<>(tunnel.blocks).size()==60);
        check(tunnel.blocks.contains(new BlockPos(9,65,-1))&&!tunnel.blocks.contains(new BlockPos(10,65,-1)));
        for(String dir:List.of("north","east","south","west"))check(ExcavationPlan.tunnel(center,dir,128,5,4).blocks.size()==2560);
        var clear=ExcavationPlan.clear(new BlockPos(4,65,6),new BlockPos(2,64,4));
        check(clear.blocks.size()==18&&clear.blocks.get(0).m_123342_()==65&&clear.blocks.get(17).m_123342_()==64);
        check(new HashSet<>(clear.blocks).size()==18);
        try{ExcavationPlan.clear(new BlockPos(0,0,0),new BlockPos(128,128,128));throw new AssertionError("Oversize clear");}catch(IllegalArgumentException expected){}
        try{ExcavationPlan.tunnel(center,"east",5,2,2);throw new AssertionError("Even width");}catch(IllegalArgumentException expected){}
        check(BotInventory.TOOL==27&&BotInventory.SIZE==36);
        for(int r:new int[]{1,8,16,32}){
            var scan=new GatherScan(center,r);
            Set<BlockPos> seen=new HashSet<>();
            int last=0;BlockPos p;
            while((p=scan.next())!=null){
                int d=Math.max(Math.abs(p.m_123341_()-123),Math.max(Math.abs(p.m_123342_()-71),Math.abs(p.m_123343_()+89)));
                check(d>=last && d<=r);last=d;check(seen.add(p));
            }
            check(seen.size()==(2*r+1)*(2*r+1)*(2*r+1));check(scan.exhausted());
            check(seen.contains(new BlockPos(123,71+r,-89)));
        }
        var large=new LoadedGatherScan(center,512);
        check(large.contains(new BlockPos(635,583,-601)));
        check(!large.contains(new BlockPos(636,71,-89)));
        check(large.total()==65*65);
        var oldCargo=new net.minecraft.nbt.CompoundTag();oldCargo.m_128405_("Size",9);
        var item=new net.minecraft.nbt.CompoundTag();item.m_128405_("Slot",8);item.m_128359_("id","minecraft:oak_log");
        var items=new net.minecraft.nbt.ListTag();items.add(item);oldCargo.m_128365_("Items",items);
        var migrated=CargoLayout.expand(oldCargo);
        check(oldCargo.m_128451_("Size")==9 && migrated.m_128451_("Size")==27);
        check(migrated.m_128437_("Items",10).equals(items));
        check(CargoLayout.slotHasRoom(23,64,64));
        check(!CargoLayout.slotHasRoom(64,64,64));
        check(!CargoLayout.slotHasRoom(1,1,64));
        check(!CargoLayout.slotHasRoom(16,64,16));
        check(CargoLayout.slotHasRoom(15,16,64));
        check(BotChunkTicket.RADIUS==3 && BotChunkTicket.TIMEOUT>=40);
        Path root=Files.createTempDirectory(Path.of("build").toAbsolutePath(),"twrbot-gather-test-");
        Path a=root.resolve("a.properties"),b=root.resolve("b.properties");
        try{
            check(GatherDraft.load(a).auto());
            var d=new GatherDraft.Values(true,false,"-52","72","90","28","minecraft:iron_ore","#minecraft:logs","64");
            GatherDraft.save(a,d);
            check(GatherDraft.load(a).equals(d));check(GatherDraft.load(a).filter().equals("#minecraft:logs"));
            check(GatherDraft.load(b).equals(GatherDraft.Values.defaults()));
            var switched=new GatherDraft.Values(false,true,d.x(),d.y(),d.z(),d.radius(),d.mine(),d.logs(),d.count());
            GatherDraft.save(a,switched);check(GatherDraft.load(a).filter().equals("minecraft:iron_ore"));
            check(GatherDraft.load(a).logs().equals("#minecraft:logs"));
        }finally{Files.deleteIfExists(a);Files.deleteIfExists(b);Files.deleteIfExists(root);}
        check(new TaskQueue.Task("gather","wood ~ ~ ~ 16 #minecraft:logs 32").action().equals("gather"));
        check(HarvestWork.normalizeFilter("logs").equals("#minecraft:logs"));
        check(HarvestWork.normalizeFilter("minecraft:coal_ore").equals("minecraft:coal_ore"));
        System.out.println("Gather scan coverage/order, vertical range, saved form, separate modes, isolation, auto queue and shorthand checks passed.");
    }
}
