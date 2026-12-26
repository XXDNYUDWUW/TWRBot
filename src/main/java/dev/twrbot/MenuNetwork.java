package dev.twrbot;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

/** GUI protocol: read-only owner snapshots + validated actions, never arbitrary commands. */
final class MenuNetwork {
    static final String PROTOCOL="7";
    private static final int MAX_WAREHOUSES=256;
    private static final Set<String> ACTIONS=Set.of("summon","recall","purge","follow","stay","dismiss","kill","haul","deliver","recover","sort","warehouse","gather","equip","unequip","queue","group","tunnel","clear","inventory");
    private static SimpleChannel CHANNEL;
    record Request() {}
    record Action(String name,String args) {}
    record CargoSlot(String itemId,int count) {}
    record BotRow(String name,String status,boolean local,boolean loaded,String dimension,BlockPos pos,
                  float health,float maxHealth,List<CargoSlot> cargo,String tool,boolean queuePaused,List<String> tasks) {
        BotRow(String name,String status,boolean local,boolean loaded,String dimension,BlockPos pos,float health,float maxHealth,List<CargoSlot> cargo) {
            this(name,status,local,loaded,dimension,pos,health,maxHealth,cargo,"",false,List.of());
        }
    }
    record WarehouseRow(String name,String dimension,BlockPos pos,String rules,boolean input) {}
    record GroupRow(String name,List<String> members) {}
    record Snapshot(int limit,String dimension,int totalWarehouses,List<BotRow> bots,List<WarehouseRow> warehouses,List<GroupRow> groups,List<GroupRow> storageGroups,String defaultStorage,String message) {
        Snapshot(int limit,String dimension,int totalWarehouses,List<BotRow> bots,List<WarehouseRow> warehouses,List<GroupRow> groups,String message){this(limit,dimension,totalWarehouses,bots,warehouses,groups,List.of(),"",message);}
        Snapshot(int limit,String dimension,int totalWarehouses,List<BotRow> bots,List<WarehouseRow> warehouses,String message) {
            this(limit,dimension,totalWarehouses,bots,warehouses,List.of(),message);
        }
    }
    // Only written by the PLAY_TO_CLIENT handler and used by the client screen.
    static volatile Snapshot latest;
    static volatile String latestMessage="";
    static void register() {
        CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation(TwrBot.ID,"menu"),()->PROTOCOL,PROTOCOL::equals,PROTOCOL::equals);
        CHANNEL.registerMessage(0,Request.class,(m,b)->{},b->new Request(),MenuNetwork::onRequest,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Action.class,(m,b)->{b.m_130072_(m.name,32);b.m_130072_(m.args,4096);},
            b->new Action(b.m_130136_(32),b.m_130136_(4096)),MenuNetwork::onAction,Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(2,Snapshot.class,MenuNetwork::encode,MenuNetwork::decode,MenuNetwork::onSnapshot,Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void request() { CHANNEL.sendToServer(new Request()); }
    static void action(String action,String args) { CHANNEL.sendToServer(new Action(action,args)); }
    private static void onRequest(Request msg,Supplier<NetworkEvent.Context> supplier) {
        var ctx=supplier.get(); var p=ctx.getSender();
        ctx.enqueueWork(()->{if(p!=null) send(p,"");}); ctx.setPacketHandled(true);
    }
    private static void onAction(Action m,Supplier<NetworkEvent.Context> supplier) {
        var ctx=supplier.get(); var p=ctx.getSender();
        ctx.enqueueWork(()->{
            if(p==null) return;
            if(!ACTIONS.contains(m.name) || m.args.isBlank() || m.args.indexOf('\n')>=0 || m.args.indexOf('\r')>=0) {
                send(p,"Invalid menu action"); return;
            }
            // Warehouse actions have the same owner/coordinate/rule validation as chat commands.
            StringBuilder feedback=new StringBuilder();
            BotCommands.runPlayer(p,m.name,m.args,s->{
                if(feedback.length()>0) feedback.append(" | ");
                feedback.append(s);
            });
            send(p,feedback.toString());
        });
        ctx.setPacketHandled(true);
    }
    private static void onSnapshot(Snapshot msg,Supplier<NetworkEvent.Context> supplier) {
        var ctx=supplier.get(); ctx.enqueueWork(()->{ latest=msg; if(!msg.message.isEmpty()) latestMessage=msg.message; }); ctx.setPacketHandled(true);
    }
    static void feedback(ServerPlayer p,String message) {
        p.m_213846_(net.minecraft.network.chat.Component.m_237113_("[TWRBot] "+message));
        send(p,message);
    }
    private static void send(ServerPlayer p,String message) {
        var level=(ServerLevel)p.m_20193_();
        var db=BotDatabase.get(level.m_7654_());
        var owner=p.m_20148_();
        List<BotRow> bots=new ArrayList<>();
        db.bots(owner).forEach((id,r)->{
            var bot=BotRecall.find(level.m_7654_(),id,owner);
            if(bot==null) {
                bots.add(new BotRow(r.name(),"Unloaded",false,false,r.dimension(),r.pos(),0,0,List.of()));
            } else {
                List<CargoSlot> cargo=new ArrayList<>();
                for(int i=0;i<bot.cargo.getSlots();i++) {
                    var stack=bot.cargo.getStackInSlot(i);
                    var key=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.m_41720_());
                    cargo.add(stack.m_41619_() || key==null ? new CargoSlot("",0):new CargoSlot(key.toString(),stack.m_41613_()));
                }
                var location=(ServerLevel)bot.m_20193_();
                bots.add(new BotRow(r.name(),bot.status(),location==level,true,BotDatabase.dimension(location),
                    bot.m_20183_(),bot.m_21223_(),bot.m_21233_(),List.copyOf(cargo),
                    bot.tool.m_41619_()?"":String.valueOf(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(bot.tool.m_41720_())),
                    bot.queue.paused(),bot.queue.list().stream().map(TaskQueue.Task::summary).toList()));
            }
        });
        bots.sort(Comparator.comparing(BotRow::name));
        var all=db.warehouses(owner);
        List<WarehouseRow> warehouses=all.stream().sorted(Comparator.comparing(BotDatabase.Warehouse::name)).limit(MAX_WAREHOUSES)
            .map(w->new WarehouseRow(w.name(),w.dimension(),w.pos(),String.join(",",w.rules()),w.input())).toList();
        List<GroupRow> groups=new ArrayList<>();
        try {ItemGroups.global().list(owner).forEach((n,m)->groups.add(new GroupRow(n,m)));}
        catch(IllegalArgumentException e){if(message.isBlank())message=e.getMessage();}
        CHANNEL.send(PacketDistributor.PLAYER.with(()->p),new Snapshot(TwrBot.MAX_BOTS.get(),BotDatabase.dimension(level),all.size(),bots,warehouses,List.copyOf(groups),db.storageGroups(owner,BotDatabase.dimension(level)).stream().map(g->new GroupRow(g.name(),g.members())).toList(),db.defaultTarget(owner,BotDatabase.dimension(level)),message));
    }
    static void encode(Snapshot s,FriendlyByteBuf b) {
        b.m_130130_(s.limit); b.m_130072_(s.dimension,256); b.m_130130_(s.totalWarehouses);
        b.m_130130_(s.bots.size());
        for(var r:s.bots) {
            b.m_130072_(r.name,32); b.m_130072_(r.status.length()>256?r.status.substring(0,256):r.status,256); b.writeBoolean(r.local); b.writeBoolean(r.loaded);
            b.m_130072_(r.dimension,256); b.writeBoolean(r.pos!=null); if(r.pos!=null)b.m_130064_(r.pos);
            b.writeFloat(r.health); b.writeFloat(r.maxHealth);
            b.m_130130_(r.cargo.size());
            for(var slot:r.cargo) { b.m_130072_(slot.itemId,256); b.m_130130_(slot.count); }
            b.m_130072_(r.tool,256);b.writeBoolean(r.queuePaused);b.m_130130_(r.tasks.size());
            for(var task:r.tasks)b.m_130072_(task,600);
        }
        b.m_130130_(s.warehouses.size());
        for(var r:s.warehouses) {
            b.m_130072_(r.name,32); b.m_130072_(r.dimension,256); b.m_130064_(r.pos);
            b.m_130072_(r.rules,8192); b.writeBoolean(r.input);
        }
        b.m_130130_(s.groups.size());
        for(var group:s.groups) {
            b.m_130072_(group.name,32);b.m_130130_(group.members.size());
            for(var member:group.members)b.m_130072_(member,1800);
        }
        b.m_130130_(s.storageGroups.size());
        for(var group:s.storageGroups){b.m_130072_(group.name,32);b.m_130130_(group.members.size());for(var member:group.members)b.m_130072_(member,32);}
        b.m_130072_(s.defaultStorage,33);
        b.m_130072_(s.message.length()>1024?s.message.substring(0,1024):s.message,1024);
    }
    static Snapshot decode(FriendlyByteBuf b) {
        int limit=b.m_130242_(); String dim=b.m_130136_(256); int total=b.m_130242_();
        int n=b.m_130242_();
        if(n<0 || n>1024) throw new IllegalArgumentException("Invalid bot count");
        List<BotRow> bots=new ArrayList<>();
        for(int i=0;i<n;i++) {
            String name=b.m_130136_(32),status=b.m_130136_(256);
            boolean local=b.readBoolean(),loaded=b.readBoolean();
            String dimension=b.m_130136_(256); BlockPos pos=b.readBoolean()?b.m_130135_():null;
            float health=b.readFloat(),maxHealth=b.readFloat();
            int slots=b.m_130242_();
            if(slots!=(loaded?LogisticsBot.CARGO_SLOTS:0))throw new IllegalArgumentException("Invalid cargo slot count");
            List<CargoSlot> cargo=new ArrayList<>();
            for(int j=0;j<slots;j++) {
                String item=b.m_130136_(256);int count=b.m_130242_();
                if(count<0)throw new IllegalArgumentException("Invalid item count");
                cargo.add(new CargoSlot(item,count));
            }
            String tool=b.m_130136_(256);boolean queuePaused=b.readBoolean();int taskCount=b.m_130242_();
            if(taskCount<0||taskCount>TaskQueue.MAX)throw new IllegalArgumentException("Invalid queue size");
            List<String> tasks=new ArrayList<>();
            for(int t=0;t<taskCount;t++)tasks.add(b.m_130136_(600));
            bots.add(new BotRow(name,status,local,loaded,dimension,pos,health,maxHealth,List.copyOf(cargo),tool,queuePaused,List.copyOf(tasks)));
        }
        int w=b.m_130242_();
        if(w<0 || w>MAX_WAREHOUSES) throw new IllegalArgumentException("Invalid warehouse count");
        List<WarehouseRow> warehouses=new ArrayList<>();
        for(int i=0;i<w;i++) warehouses.add(new WarehouseRow(b.m_130136_(32),b.m_130136_(256),b.m_130135_(),b.m_130136_(8192),b.readBoolean()));
        int groupCount=b.m_130242_();
        if(groupCount<0 || groupCount>ItemGroups.MAX_GROUPS)throw new IllegalArgumentException("Invalid item group count");
        List<GroupRow> groups=new ArrayList<>();
        for(int i=0;i<groupCount;i++){
            String name=b.m_130136_(32);int count=b.m_130242_();
            if(count<1 || count>ItemGroups.MAX_MEMBERS)throw new IllegalArgumentException("Invalid item group member count");
            List<String> members=new ArrayList<>();
            for(int j=0;j<count;j++)members.add(b.m_130136_(1800));
            groups.add(new GroupRow(name,ItemGroups.validateMembers(members)));
        }
        int storageCount=b.m_130242_();
        if(storageCount<0||storageCount>BotDatabase.MAX_STORAGE_GROUPS)throw new IllegalArgumentException("Invalid storage group count");
        List<GroupRow> storage=new ArrayList<>();
        for(int i=0;i<storageCount;i++){
            String storageName=b.m_130136_(32);int count=b.m_130242_();
            if(count<1||count>BotDatabase.MAX_STORAGE_MEMBERS)throw new IllegalArgumentException("Invalid storage group size");
            List<String> members=new ArrayList<>();for(int j=0;j<count;j++)members.add(BotDatabase.name(b.m_130136_(32)));
            storage.add(new GroupRow(BotDatabase.name(storageName),List.copyOf(members)));
        }
        String defaultStorage=b.m_130136_(33);
        if(!defaultStorage.isEmpty()&&!defaultStorage.matches("@?[a-z0-9_-]{1,32}"))throw new IllegalArgumentException("Invalid default storage");
        return new Snapshot(limit,dim,total,List.copyOf(bots),List.copyOf(warehouses),List.copyOf(groups),List.copyOf(storage),defaultStorage,b.m_130136_(1024));
    }
}




