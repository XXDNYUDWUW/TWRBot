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
    record StorageGroup(UUID owner,String dimension,String name,List<String> members) {
        StorageGroup {members=List.copyOf(members);}
    }
    private record WorldOwner(UUID owner,String dimension) {}
    private record GroupKey(UUID owner,String dimension,String name) {}
    private final Map<GroupKey,StorageGroup> storageGroups=new LinkedHashMap<>();
    private final Map<WorldOwner,String> defaults=new LinkedHashMap<>();
    static final int MAX_STORAGE_GROUPS=64,MAX_STORAGE_MEMBERS=64;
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
    List<StorageGroup> storageGroups(UUID owner,String dim){
        return storageGroups.values().stream().filter(g->g.owner.equals(owner)&&g.dimension.equals(dim)).toList();
    }
    StorageGroup storageGroup(UUID owner,String dim,String group){return storageGroups.get(new GroupKey(owner,dim,name(group)));}
    void setStorageGroup(UUID owner,String dim,String raw,Collection<String> names){
        String group=name(raw);var members=new LinkedHashSet<String>();
        for(String n:names){
            var w=warehouse(owner,n.strip());
            if(w==null||w.input||!w.dimension.equals(dim))throw new IllegalArgumentException("Not a storage warehouse in this dimension: "+n);
            members.add(w.name);
        }
        if(members.isEmpty()||members.size()>MAX_STORAGE_MEMBERS)throw new IllegalArgumentException("Storage group requires 1-64 warehouses");
        var k=new GroupKey(owner,dim,group);
        if(!storageGroups.containsKey(k)&&storageGroups(owner,dim).size()>=MAX_STORAGE_GROUPS)throw new IllegalArgumentException("Storage group limit reached");
        storageGroups.put(k,new StorageGroup(owner,dim,group,List.copyOf(members)));m_77762_();
    }
    boolean removeStorageGroup(UUID owner,String dim,String raw){
        String group=name(raw);
        boolean removed=storageGroups.remove(new GroupKey(owner,dim,group))!=null;
        if(removed){if(defaultTarget(owner,dim).equals("@"+group))clearDefault(owner,dim);m_77762_();}return removed;
    }
    String normalizeTarget(String selector){return selector.startsWith("@")?"@"+name(selector.substring(1)):name(selector);}
    List<Warehouse> targets(UUID owner,String dim,String selector){
        if(selector==null||selector.isBlank())return List.of();
        if(selector.startsWith("@")){
            var g=storageGroup(owner,dim,selector.substring(1));if(g==null)return List.of();
            return g.members.stream().map(n->warehouse(owner,n)).filter(w->w!=null&&!w.input&&w.dimension.equals(dim)).toList();
        }
        var w=warehouse(owner,selector);return w!=null&&!w.input&&w.dimension.equals(dim)?List.of(w):List.of();
    }
    String defaultTarget(UUID owner,String dim){return defaults.getOrDefault(new WorldOwner(owner,dim),"");}
    void setDefault(UUID owner,String dim,String raw){
        String target=normalizeTarget(raw);
        if(targets(owner,dim,target).isEmpty())throw new IllegalArgumentException("Choose a storage warehouse or nonempty storage group in this dimension");
        defaults.put(new WorldOwner(owner,dim),target);m_77762_();
    }
    void clearDefault(UUID owner,String dim){if(defaults.remove(new WorldOwner(owner,dim))!=null)m_77762_();}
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
        var gs=tag.m_128437_("StorageGroups",10);
        for(int i=0;i<gs.size();i++){
            var t=gs.m_128728_(i);var owner=t.m_128342_("Owner");String dim=t.m_128461_("Dimension"),n=t.m_128461_("Name");
            var members=Arrays.stream(t.m_128461_("Members").split(",")).filter(v->v.matches("[a-z0-9_-]{1,32}")).distinct().limit(MAX_STORAGE_MEMBERS).toList();
            if(!members.isEmpty()&&n.matches("[a-z0-9_-]{1,32}"))db.storageGroups.put(new GroupKey(owner,dim,n),new StorageGroup(owner,dim,n,members));
        }
        var ds=tag.m_128437_("GatherDefaults",10);
        for(int i=0;i<ds.size();i++){
            var t=ds.m_128728_(i);String target=t.m_128461_("Target");
            if(target.matches("@?[a-z0-9_-]{1,32}"))db.defaults.put(new WorldOwner(t.m_128342_("Owner"),t.m_128461_("Dimension")),target);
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
        var gs=new ListTag();
        storageGroups.values().forEach(g->{var t=new CompoundTag();t.m_128362_("Owner",g.owner);t.m_128359_("Dimension",g.dimension);t.m_128359_("Name",g.name);t.m_128359_("Members",String.join(",",g.members));gs.add(t);});
        var ds=new ListTag();
        defaults.forEach((k,v)->{var t=new CompoundTag();t.m_128362_("Owner",k.owner);t.m_128359_("Dimension",k.dimension);t.m_128359_("Target",v);ds.add(t);});
        tag.m_128365_("StorageGroups",gs);tag.m_128365_("GatherDefaults",ds);
        tag.m_128365_("Bots",bs);tag.m_128365_("RetiredBots",retired);tag.m_128365_("Warehouses",ws);return tag;
    }
}


