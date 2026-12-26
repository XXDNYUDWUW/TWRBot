package dev.twrbot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Small moving, expiring ticking ticket; does not force the whole search radius. */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=TwrBot.ID)
public final class BotChunkTicket {
    static final int RADIUS=3, TIMEOUT=80;
    private static final TicketType<UUID> TYPE=TicketType.m_9465_("twrbot_worker",Comparator.<UUID>naturalOrder(),TIMEOUT);
    private ServerLevel level;private ChunkPos chunk;private int ticks;
    void update(LogisticsBot bot,ServerLevel next,boolean enabled){
        if(!enabled){release(bot.m_20148_());return;}
        ChunkPos pos=new ChunkPos(bot.m_20183_());
        if(next!=level||!pos.equals(chunk)){
            release(bot.m_20148_());level=next;chunk=pos;ticks=0;
        }
        if(ticks++%20==0)level.m_7726_().m_8387_(TYPE,chunk,RADIUS,bot.m_20148_());
    }
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void onLogin(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event){
        if(!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p)||!TwrBot.KEEP_CHUNKS.get())return;
        var server=p.m_20193_() instanceof ServerLevel l?l.m_7654_():null;
        if(server==null)return;
        // Rehydrate registered bots on owner login; unknown/deleted records time out automatically.
        int limit=TwrBot.MAX_BOTS.get();
        for(var e:BotDatabase.get(server).bots(p.m_20148_()).entrySet()){
            if(limit--<=0)break;
            var record=e.getValue();
            if(record.pos()==null)continue;
            for(var dimension:server.m_129785_())if(BotDatabase.dimension(dimension).equals(record.dimension())){
                dimension.m_7726_().m_8387_(TYPE,new ChunkPos(record.pos()),RADIUS,e.getKey());break;
            }
        }
    }
    void release(UUID id){
        if(level!=null){level.m_7726_().m_8438_(TYPE,chunk,RADIUS,id);level=null;chunk=null;ticks=0;}
    }
}
