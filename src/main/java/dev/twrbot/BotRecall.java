package dev.twrbot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Recall the existing entity, never respawn a replacement or copy its cargo. */
@Mod.EventBusSubscriber(modid=TwrBot.ID)
public final class BotRecall {
    private static final int WAIT=100, RADIUS=2;
    private static final TicketType<UUID> TICKET=TicketType.m_9465_("twrbot_recall",Comparator.<UUID>naturalOrder(),WAIT+20);
    private record Pending(UUID owner,UUID id,ServerLevel level,ChunkPos chunk,int remaining) {}
    private static final Map<MinecraftServer,Map<UUID,Pending>> pending=new WeakHashMap<>();
    static LogisticsBot find(MinecraftServer server,UUID id,UUID owner) {
        for(var l:server.m_129785_()) {
            var e=l.m_8791_(id);
            if(e instanceof LogisticsBot bot && owner.equals(bot.owner) && bot.m_6084_()) return bot;
        }
        return null;
    }
    static String request(ServerPlayer player,UUID id) {
        ServerLevel level=(ServerLevel)player.m_20193_();
        var server=level.m_7654_();
        var record=BotDatabase.get(server).bot(id);
        UUID owner=player.m_20148_();
        if(record==null || !owner.equals(record.owner())) throw new IllegalArgumentException("Unknown owned bot");
        var map=pending.computeIfAbsent(server,k->new HashMap<>());
        if(map.containsKey(owner)) throw new IllegalArgumentException("Recall already in progress");
        LogisticsBot bot=find(server,id,owner);
        if(bot!=null) return recallLoaded(player,bot);
        if(record.pos()==null) throw new IllegalArgumentException("Location unknown; load its original chunk first");
        if(!record.dimension().equals(BotDatabase.dimension(level))) throw new IllegalArgumentException("Enter bot's dimension before recall");
        var chunk=new ChunkPos(record.pos());
        // Only server-recorded coordinates; one short-lived load per owner.
        level.m_7726_().m_8387_(TICKET,chunk,RADIUS,id);
        map.put(owner,new Pending(owner,id,level,chunk,WAIT));
        return "Recall requested; loading last known chunk (up to 5 seconds)";
    }
    private static String recallLoaded(ServerPlayer player,LogisticsBot bot) {
        ServerLevel level=(ServerLevel)player.m_20193_();
        if(bot.m_20193_()!=level) throw new IllegalArgumentException("Enter bot's dimension before recall");
        if(!player.m_20148_().equals(bot.owner) || !bot.m_6084_()) throw new IllegalArgumentException("Bot unavailable");
        for(double[] offset:new double[][]{{1.2,0},{-1.2,0},{0,1.2},{0,-1.2},{1.2,1.2},{-1.2,-1.2}}) {
            double x=player.m_20185_()+offset[0],y=player.m_20186_(),z=player.m_20189_()+offset[1];
            var pos=BlockPos.m_274561_(x,y,z);
            var box=bot.m_20191_().m_82386_(x-bot.m_20185_(),y-bot.m_20186_(),z-bot.m_20189_());
            if(!level.m_46749_(pos) || !level.m_6857_().m_61935_(box) || !level.m_45756_(bot,box)) continue;
            bot.stop();
            bot.m_20334_(0,0,0); // setDeltaMovement: cancel prior velocity, not position
            bot.m_6021_(x,y,z); // server teleport updates tracking/position
            bot.remember(level);
            return "Recalled "+bot.botName+"; cargo preserved";
        }
        throw new IllegalArgumentException("Recall destination obstructed; move to open ground");
    }
    private static void remove(Pending p) { p.level.m_7726_().m_8438_(TICKET,p.chunk,RADIUS,p.id); }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        var server=event.getServer(); var map=pending.get(server);
        if(map==null)return;
        var iter=map.entrySet().iterator();
        while(iter.hasNext()) {
            var e=iter.next(); var p=e.getValue();
            var player=server.m_6846_().m_11259_(p.owner);
            var record=BotDatabase.get(server).bot(p.id);
            String feedback=null;
            if(player==null || player.m_20193_()!=p.level)feedback="Recall canceled";
            else if(record==null || !record.owner().equals(p.owner))feedback="Bot no longer registered";
            else {
                var bot=find(server,p.id,p.owner);
                if(bot!=null) {
                    try { feedback=recallLoaded(player,bot); }
                    catch(IllegalArgumentException ex) { feedback=ex.getMessage(); }
                } else if(p.remaining<=1) feedback="Recall timed out; original entity not found. No replacement created.";
            }
            if(feedback!=null) {
                remove(p); iter.remove();
                if(player!=null) MenuNetwork.feedback(player,feedback);
            } else e.setValue(new Pending(p.owner,p.id,p.level,p.chunk,p.remaining-1));
        }
        if(map.isEmpty())pending.remove(server);
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent e) {
        var map=pending.remove(e.getServer());
        if(map!=null)map.values().forEach(BotRecall::remove);
    }
}

