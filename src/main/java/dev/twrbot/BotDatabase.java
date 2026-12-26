package dev.twrbot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.registries.ForgeRegistries;

/** One world-wide database, isolated by owner UUID. All access on server thread. */
final class BotDatabase extends SavedData {
    record Bot(UUID owner, String name, String dimension, BlockPos pos) {
        Bot(UUID owner,String name) { this(owner,name,"",null); }
    }
    record Warehouse(UUID owner, String name, String dimension, BlockPos pos, List<String> rules, boolean input) {
        Warehouse(UUID owner,String name,String dimension,BlockPos pos,List<String> rules) {
            this(owner,name,dimension,pos,rules,false);
        }
        Warehouse { rules = List.copyOf(rules); }
        int specificity(ItemStack stack) {
            if(stack.m_41619_()) return 0;
            var id = ForgeRegistries.ITEMS.getKey(stack.m_41720_());
            Set<String> matching = new HashSet<>();
            int groupMatch=0;
            for (String rule : rules) {
                if (rule.startsWith("#") && matchesTag(stack,rule)) matching.add(rule);
                else if(rule.startsWith("@")) {
                    for(String member:ItemGroups.global().members(owner,rule.substring(1))) {
                        if(member.equals(String.valueOf(id)) || (member.startsWith("#") && matchesTag(stack,member))) {
                            groupMatch=2;break;
                        }
                    }
                }
            }
            return Math.max(groupMatch,SortPlanner.bestSpecificity(rules,String.valueOf(id),matching));
        }
        private static boolean matchesTag(ItemStack stack,String rule) {
            var tag=ResourceLocation.m_135820_(rule.substring(1));
            return tag!=null && stack.m_204117_(TagKey.m_203882_(Registries.f_256913_,tag));
        }
        boolean accepts(ItemStack stack) { return specificity(stack)>0; }
    }
    private final Map<UUID,Bot> bots = new LinkedHashMap<>();
    private final Map<UUID,UUID> retiredBots = new LinkedHashMap<>();
    private final Map<String,Warehouse> warehouses = new LinkedHashMap<>();
    static BotDatabase get(MinecraftServer server) {
        return server.m_129783_().m_8895_().m_164861_(BotDatabase::load, BotDatabase::new, "twrbot_database");
    }
    static String dimension(ServerLevel l) { return l.m_46472_().m_135782_().toString(); }
    static String name(String name) {
        if (!name.matches("[A-Za-z0-9_-]{1,32}")) throw new IllegalArgumentException("Name must be 1-32 ASCII letters, digits, _ or -");
        return name.toLowerCase(Locale.ROOT);
    }
    static List<String> warehouseRules(UUID owner,String raw) {
        var out=new LinkedHashSet<String>();
        for(String token:raw.split(",",-1)) {
            String rule=token.trim();
            if(rule.startsWith("@")) {
                String name=ItemGroups.normalize(rule.substring(1));
                if(!ItemGroups.global().list(owner).containsKey(name))throw new IllegalArgumentException("Unknown item group: @"+name);
                out.add("@"+name);
            } else out.addAll(rules(rule));
        }
        return List.copyOf(out);
    }
    static List<String> rules(String raw) {
        var out = new LinkedHashSet<String>();
        for (String input : raw.split(",", -1)) {
            String rule = input.trim();
            if (!rule.equals("*")) {
                boolean tag = rule.startsWith("#");
                var id = ResourceLocation.m_135820_(tag ? rule.substring(1) : rule);
                if (id == null || (!tag && !ForgeRegistries.ITEMS.containsKey(id)))
                    throw new IllegalArgumentException("Invalid item or tag: " + rule);
                rule = (tag ? "#" : "") + id;
            }
            out.add(rule);
        }
        return List.copyOf(out);
    }
    private static String key(UUID owner, String name) { return owner + "/" + name(name); }
    Warehouse warehouse(UUID owner, String name) { return warehouses.get(key(owner,name)); }
    List<Warehouse> warehouses(UUID owner) { return warehouses.values().stream().filter(w -> w.owner.equals(owner)).toList(); }
    void put(Warehouse w) {
        for (Warehouse old : warehouses(w.owner))
            if (!old.name.equals(w.name) && old.dimension.equals(w.dimension) && old.pos.equals(w.pos))
                throw new IllegalArgumentException("Coordinate already registered as " + old.name);
        warehouses.put(key(w.owner,w.name), w);
        m_77762_();
    }
    boolean remove(UUID owner,String name) {
        boolean removed = warehouses.remove(key(owner,name)) != null;
        if (removed) m_77762_();
        return removed;
    }
    Map<UUID,Bot> bots(UUID owner) {
        Map<UUID,Bot> result = new LinkedHashMap<>();
        bots.forEach((id,b) -> { if (b.owner.equals(owner)) result.put(id,b); });
        return result;
    }
    UUID bot(UUID owner,String name) {
        String normalized = name(name);
        return bots(owner).entrySet().stream().filter(e -> e.getValue().name.equals(normalized))
            .map(Map.Entry::getKey).findFirst().orElse(null);
    }
    Bot bot(UUID id) { return bots.get(id); }
    void register(UUID id,UUID owner,String name) { bots.put(id,new Bot(owner,name(name))); m_77762_(); }
    void remember(UUID id,String dimension,BlockPos position) {
        Bot b=bots.get(id);
        if(b!=null && (!dimension.equals(b.dimension) || !position.equals(b.pos))) {
            bots.put(id,new Bot(b.owner,b.name,dimension,position)); m_77762_();
        }
    }
    void release(UUID id) { if (bots.remove(id)!=null) m_77762_(); }
    /** Explicit owner-authorized deletion, even when the entity is not loaded. */
    void retire(UUID id,UUID owner) {
        Bot bot=bots.get(id);
        if(bot==null || !owner.equals(bot.owner))throw new IllegalArgumentException("Unknown owned bot");
        bots.remove(id);retiredBots.put(id,owner);m_77762_();
    }
    boolean retired(UUID id,UUID owner) {return owner!=null && owner.equals(retiredBots.get(id));}
    static BotDatabase load(CompoundTag tag) {
        BotDatabase db = new BotDatabase();
        var bs = tag.m_128437_("Bots",10);
        for(int i=0;i<bs.size();i++) {
            var t=bs.m_128728_(i);
            db.bots.put(t.m_128342_("Id"),new Bot(t.m_128342_("Owner"),t.m_128461_("Name"),
                t.m_128461_("Dimension"),t.m_128425_("Pos",4)?BlockPos.m_122022_(t.m_128454_("Pos")):null));
        }
        var retired=tag.m_128437_("RetiredBots",10);
        for(int i=0;i<retired.size();i++){
            var t=retired.m_128728_(i);
            db.retiredBots.put(t.m_128342_("Id"),t.m_128342_("Owner"));
        }
        var ws=tag.m_128437_("Warehouses",10);
        for(int i=0;i<ws.size();i++) {
            var t=ws.m_128728_(i);
            var w=new Warehouse(t.m_128342_("Owner"),t.m_128461_("Name"),t.m_128461_("Dimension"),
                BlockPos.m_122022_(t.m_128454_("Pos")),List.of(t.m_128461_("Rules").split(",")),t.m_128471_("Input"));
            db.warehouses.put(key(w.owner,w.name),w);
        }
        return db;
    }
    @Override public CompoundTag m_7176_(CompoundTag tag) {
        var bs=new ListTag();
        bots.forEach((id,b)->{
            var t=new CompoundTag(); t.m_128362_("Id",id); t.m_128362_("Owner",b.owner);
            t.m_128359_("Name",b.name);
            if(b.pos!=null) { t.m_128359_("Dimension",b.dimension); t.m_128356_("Pos",b.pos.m_121878_()); }
            bs.add(t);
        });
        var ws=new ListTag();
        warehouses.values().forEach(w->{
            var t=new CompoundTag(); t.m_128362_("Owner",w.owner); t.m_128359_("Name",w.name);
            t.m_128359_("Dimension",w.dimension); t.m_128356_("Pos",w.pos.m_121878_());
            t.m_128359_("Rules",String.join(",",w.rules)); t.m_128379_("Input",w.input); ws.add(t);
        });
        var retired=new ListTag();
        retiredBots.forEach((id,owner)->{
            var t=new CompoundTag();t.m_128362_("Id",id);t.m_128362_("Owner",owner);retired.add(t);
        });
        tag.m_128365_("Bots",bs);tag.m_128365_("RetiredBots",retired);tag.m_128365_("Warehouses",ws);return tag;
    }
}


