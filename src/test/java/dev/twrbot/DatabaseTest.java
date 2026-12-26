package dev.twrbot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

public final class DatabaseTest {
    private static void check(boolean ok) { if(!ok) throw new AssertionError("Database check failed"); }
    public static void main(String[] args) {
        UUID player=UUID.randomUUID(), other=UUID.randomUUID(), id=UUID.randomUUID();
        var db=new BotDatabase();
        var pos=new BlockPos(10,64,-12);
        db.register(id,player,"Worker");
        db.remember(id,"minecraft:overworld",new BlockPos(-12,64,34));
        db.put(new BotDatabase.Warehouse(player,"fuel","minecraft:overworld",pos,List.of("minecraft:coal")));
        check(db.bot(player,"WORKER").equals(id)); check(db.bots(other).isEmpty());
        check(db.warehouse(other,"fuel")==null);
        check(db.warehouse(player,"fuel").rules().equals(List.of("minecraft:coal")));
        db.put(new BotDatabase.Warehouse(player,"fuel","minecraft:overworld",pos,List.of("#minecraft:logs")));
        check(db.warehouse(player,"fuel").rules().equals(List.of("#minecraft:logs")));
        try {
            db.put(new BotDatabase.Warehouse(player,"duplicate","minecraft:overworld",pos,List.of("*")));
            throw new AssertionError("Duplicate coordinate accepted");
        } catch(IllegalArgumentException expected) {}
        db.put(new BotDatabase.Warehouse(other,"fuel","minecraft:overworld",pos,List.of("*")));
        db.put(new BotDatabase.Warehouse(player,"inbox","minecraft:overworld",new BlockPos(11,64,-12),List.of("*"),true));
        String dim="minecraft:overworld";
        db.put(new BotDatabase.Warehouse(player,"extra",dim,new BlockPos(15,64,16),List.of("*")));
        db.setStorageGroup(player,dim,"overflow",List.of("fuel","extra","fuel"));
        db.setDefault(player,dim,"@overflow");
        check(db.targets(player,dim,"@overflow").size()==2);
        check(db.targets(other,dim,"@overflow").isEmpty());
        check(db.targets(player,"minecraft:the_nether","@overflow").isEmpty());
        try{db.setStorageGroup(player,dim,"bad",List.of("inbox"));throw new AssertionError("Input accepted");}catch(IllegalArgumentException expected){}
        var restored=BotDatabase.load(db.m_7176_(new CompoundTag()));
        check(restored.defaultTarget(player,dim).equals("@overflow"));
        check(restored.defaultTarget(other,dim).isEmpty());
        check(restored.storageGroup(player,dim,"overflow").members().equals(List.of("fuel","extra")));
        check(restored.targets(player,dim,"@overflow").size()==2);
        check(restored.warehouse(player,"inbox").input());
        check(!restored.warehouse(player,"fuel").input());
        // Older saved data lacks the Input boolean; it must default to storage.
        var oldTag=db.m_7176_(new CompoundTag());
        var oldList=oldTag.m_128437_("Warehouses",10);
        for(int i=0;i<oldList.size();i++) oldList.m_128728_(i).m_128473_("Input");
        check(!BotDatabase.load(oldTag).warehouse(player,"inbox").input());
        var oldBots=oldTag.m_128437_("Bots",10);
        for(int i=0;i<oldBots.size();i++) {
            oldBots.m_128728_(i).m_128473_("Pos"); oldBots.m_128728_(i).m_128473_("Dimension");
        }
        check(BotDatabase.load(oldTag).bot(id).pos()==null);
        check(restored.warehouse(player,"fuel").pos().equals(pos));
        check(restored.warehouse(player,"fuel").rules().equals(List.of("#minecraft:logs")));
        check(restored.warehouse(other,"fuel").rules().equals(List.of("*")));
        check(restored.bots(player).size()==1);
        check(restored.bot(id).pos().equals(new BlockPos(-12,64,34)));
        check(restored.bot(id).dimension().equals("minecraft:overworld"));
        check(restored.remove(player,"fuel")); check(restored.warehouse(player,"fuel")==null);
        check(restored.targets(player,dim,"@overflow").size()==1);
        check(restored.removeStorageGroup(player,dim,"overflow"));check(restored.defaultTarget(player,dim).isEmpty());
        check(BotDatabase.load(oldTag).storageGroups(other,dim).isEmpty());
        restored.release(id); check(restored.bots(player).isEmpty());
        var legacy=UUID.randomUUID();
        restored.register(legacy,player,"jester");
        check(restored.bot(legacy).pos()==null);
        try {restored.retire(legacy,other);throw new AssertionError("Wrong owner purge");}catch(IllegalArgumentException expected) {}
        restored.retire(legacy,player);
        check(restored.bot(player,"jester")==null);
        check(restored.retired(legacy,player));
        check(!restored.retired(legacy,other));
        var savedRetired=BotDatabase.load(restored.m_7176_(new CompoundTag()));
        check(savedRetired.retired(legacy,player));
        System.out.println("Database live update, isolation, NBT round-trip and legacy purge checks passed.");
    }
}




