package dev.twrbot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;

/** Single destination or live group routing. Never inserts remotely or into input chests. */
final class DepositSession {
    enum Result { RUNNING, COMPLETE, BLOCKED }
    private final String selector,excluded;
    private final Set<String> tried=new HashSet<>();
    private String current="";
    private BlockPos goal;
    private final LongRoute route=new LongRoute();
    private int legTicks,shortAttempts,unloadedWait;
    private String reason="";
    DepositSession(String selector,String excluded){this.selector=selector;this.excluded=excluded;}
    String selector(){return selector;}
    String status(){return current.isEmpty()?selector:selector+" -> "+current;}
    String reason(){return reason;}
    private void resetRoute(LogisticsBot bot){route.reset();bot.m_21573_().m_26573_();goal=null;legTicks=shortAttempts=unloadedWait=0;}
    private void reject(LogisticsBot bot){if(!current.isBlank())tried.add(current);current="";resetRoute(bot);}
    private Result blocked(String why){reason=why;return Result.BLOCKED;}
    private boolean acceptsAny(LogisticsBot bot,BotDatabase.Warehouse w){
        for(int i=0;i<bot.cargo.getSlots();i++)if(w.accepts(bot.cargo.getStackInSlot(i)))return true;return false;
    }
    private int capacity(LogisticsBot bot,BotDatabase.Warehouse w,net.minecraftforge.items.IItemHandler h){
        // Only need a positive simulated insertion to choose a destination.
        for(int i=0;i<bot.cargo.getSlots();i++){
            var stack=bot.cargo.getStackInSlot(i);if(!w.accepts(stack))continue;
            int n=stack.m_41613_()-ItemHandlerHelper.insertItem(h,stack.m_41777_(),true).m_41613_();
            if(n>0)return n;
        }return 0;
    }
    private BotDatabase.Warehouse choose(LogisticsBot bot,ServerLevel l,ServerPlayer p,List<BotDatabase.Warehouse> options){
        return options.stream().filter(w->!w.name().equals(excluded)&&!tried.contains(w.name())&&acceptsAny(bot,w))
            .filter(w->{if(!l.m_46749_(w.pos()))return true;var h=LogisticsBot.handler(l,p,w.pos());return h!=null&&capacity(bot,w,h)>0;})
            .min(Comparator.comparingDouble(w->bot.m_20238_(Vec3.m_82512_(w.pos())))).orElse(null);
    }
    Result tick(LogisticsBot bot,ServerLevel l,ServerPlayer p,BotDatabase db){
        if(bot.empty()){resetRoute(bot);return Result.COMPLETE;}
        var options=db.targets(bot.owner,BotDatabase.dimension(l),selector);
        if(options.isEmpty())return blocked("No available storage target: "+selector);
        var w=options.stream().filter(v->v.name().equals(current)&&!v.name().equals(excluded)).findFirst().orElse(null);
        if(w==null||!acceptsAny(bot,w)){
            if(!current.isEmpty())reject(bot);
            w=choose(bot,l,p,options);
            if(w==null)return blocked("No reachable storage accepts remaining cargo or has space: "+selector);
            current=w.name();goal=w.pos();legTicks=shortAttempts=unloadedWait=0;
        }
        if(!w.pos().equals(goal)){resetRoute(bot);goal=w.pos();}
        if(++legTicks>600){reject(bot);return Result.RUNNING;} // 300 seconds at 10-tick work interval
        var pos=w.pos();var center=Vec3.m_82512_(pos);
        double distance=bot.m_20238_(center);
        if(distance>32*32){
            if(!route.advance(bot,l,pos))reject(bot);
            return Result.RUNNING;
        }
        if(!l.m_46749_(pos)){if(++unloadedWait>10)reject(bot);return Result.RUNNING;}
        unloadedWait=0;
        var h=LogisticsBot.handler(l,p,pos);
        if(h==null||capacity(bot,w,h)==0){reject(bot);return Result.RUNNING;}
        if(distance>6.25||!pos.equals(l.m_45547_(new ClipContext(bot.m_146892_(),center,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,bot)).m_82425_())){
            route.reset();var nav=bot.m_21573_();
            if(!nav.m_26571_())return Result.RUNNING;
            if(++shortAttempts>4){reject(bot);return Result.RUNNING;}
            var path=nav.m_7864_(pos,1);
            if(path!=null&&path.m_77403_())nav.m_26536_(path,1);
            return Result.RUNNING;
        }
        resetRoute(bot);
        for(int i=0;i<bot.cargo.getSlots();i++){
            var stack=bot.cargo.getStackInSlot(i);if(!w.accepts(stack))continue;
            int n=stack.m_41613_()-ItemHandlerHelper.insertItem(h,stack.m_41777_(),true).m_41613_();
            if(n<=0)continue;
            var got=bot.cargo.extractItem(i,n,false);var rest=ItemHandlerHelper.insertItem(h,got,false);
            if(!rest.m_41619_())bot.cargo.insertItem(i,rest,false);
        }
        var be=l.m_7702_(pos);if(be!=null)be.m_6596_();
        if(bot.empty())return Result.COMPLETE;
        reject(bot);return Result.RUNNING;
    }
}
