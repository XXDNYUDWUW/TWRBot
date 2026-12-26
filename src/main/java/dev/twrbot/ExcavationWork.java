package dev.twrbot;
import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.items.ItemHandlerHelper;

/** Explicit excavation with normal survival breaks and bounded native navigation. */
final class ExcavationWork implements GatherJob {
    private final ExcavationPlan plan;
    private final String dimension;
    private final LongRoute route=new LongRoute();
    private final Set<BlockPos> tried=new HashSet<>();
    private final Set<UUID> pendingDrops=new HashSet<>();
    private BlockPos stand;
    private BlockState previous;
    private ItemStack previousTool=ItemStack.f_41583_;
    private int index,broken,progress,approach,unloaded,replacements;
    private boolean waitTool;
    ExcavationWork(String dimension,ExcavationPlan plan){this.dimension=dimension;this.plan=plan;}
    public String status(ItemStack tool){return plan.kind.toUpperCase(Locale.ROOT)+" "+index+"/"+plan.blocks.size()+"; broken "+broken+(waitTool||!HarvestWork.isTool(tool)?"; WAIT_TOOL":"");}
    public void suspendPath(LogisticsBot bot){route.reset();stand=null;tried.clear();approach=unloaded=0;bot.m_21573_().m_26573_();}
    private void advance(LogisticsBot bot){index++;previous=null;progress=replacements=0;suspendPath(bot);}
    private boolean room(LogisticsBot bot){
        for(int i=0;i<bot.cargo.getSlots();i++){var s=bot.cargo.getStackInSlot(i);if(s.m_41619_()||CargoLayout.slotHasRoom(s.m_41613_(),s.m_41741_(),bot.cargo.getSlotLimit(i)))return true;}return false;
    }
    private boolean collect(LogisticsBot bot,ItemEntity drop){
        var rest=ItemHandlerHelper.insertItem(bot.cargo,drop.m_32055_().m_41777_(),false);
        if(rest.m_41619_()){drop.m_146870_();return true;}drop.m_32045_(rest);return false;
    }
    private boolean visible(LogisticsBot bot,ServerLevel l,BlockPos target,Vec3 eye){
        var center=Vec3.m_82512_(target);
        return eye.m_82557_(center)<=12.25&&target.equals(l.m_45547_(new ClipContext(eye,center,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,bot)).m_82425_());
    }
    private boolean approach(LogisticsBot bot,ServerLevel l,BlockPos target){
        if(bot.m_20238_(Vec3.m_82512_(target))>32*32)return route.advance(bot,l,target);
        route.reset();var nav=bot.m_21573_();
        if(stand!=null&&!nav.m_26571_()&&++approach<120)return true;
        if(stand!=null){tried.add(stand);stand=null;nav.m_26573_();}
        approach=0;var options=new HashSet<BlockPos>();
        for(int dx=-3;dx<=3;dx++)for(int dy=-3;dy<=2;dy++)for(int dz=-3;dz<=3;dz++){
            var p=new BlockPos(target.m_123341_()+dx,target.m_123342_()+dy,target.m_123343_()+dz);
            if(p.equals(target)||tried.contains(p)||!l.m_46749_(p))continue;
            if(visible(bot,l,target,new Vec3(p.m_123341_()+.5,p.m_123342_()+1.5,p.m_123343_()+.5)))options.add(p);
        }
        var path=options.isEmpty()?null:nav.m_26548_(options,0);
        if(path==null||!path.m_77403_()||!nav.m_26536_(path,1))return false;
        stand=path.m_77406_();return true;
    }
    public void tick(LogisticsBot bot,ServerLevel l,ServerPlayer player){
        if(!BotDatabase.dimension(l).equals(dimension)){bot.fail(player,"Excavation dimension changed");return;}
        boolean overflow=false;
        for(var it=pendingDrops.iterator();it.hasNext();){
            var ent=l.m_8791_(it.next());if(!(ent instanceof ItemEntity drop)||drop.m_213877_()){it.remove();continue;}
            if(bot.m_20238_(drop.m_20182_())>128*128){it.remove();continue;}
            if(collect(bot,drop))it.remove();else overflow=true;
        }
        if(overflow||!room(bot)){bot.startGatherUnload(player);return;}
        for(int n=0;n<64&&index<plan.blocks.size();n++){
            var pos=plan.blocks.get(index);
            if(l.m_151570_(pos)||!l.m_6857_().m_61937_(pos)){bot.fail(player,"Excavation outside world bounds at "+pos);return;}
            if(!l.m_46749_(pos)){
                if(bot.m_20238_(Vec3.m_82512_(pos))>32*32){if(!route.advance(bot,l,pos))bot.fail(player,"Cannot reach excavation region");}
                else if(++unloaded>20)bot.fail(player,"Excavation chunk unavailable");
                return;
            }
            unloaded=0;var state=l.m_8055_(pos);
            if(state.m_60795_()){advance(bot);continue;}
            if(!l.m_7966_(player,pos)||l.m_7702_(pos)!=null||state.m_60800_(l,pos)<0){
                bot.fail(player,"Excavation blocked by protected/unbreakable block or block entity at "+pos);return;
            }
            if(!HarvestWork.isTool(bot.tool)||state.m_60834_()&&!bot.tool.m_41735_(state)){
                waitTool=true;progress=0;previous=null;bot.m_21573_().m_26573_();return;
            }
            waitTool=false;
            if(!visible(bot,l,pos,bot.m_146892_())){
                progress=0;if(!approach(bot,l,pos))bot.fail(player,"Cannot reach excavation block "+pos);return;
            }
            bot.m_21573_().m_26573_();
            if(previous!=state||previousTool!=bot.tool){previous=state;previousTool=bot.tool;progress=0;}
            int required=Math.max(10,(int)Math.ceil(state.m_60800_(l,pos)*30/Math.max(.01,bot.tool.m_41691_(state))));
            progress+=10;if(progress<required)return;
            var fake=FakePlayerFactory.get(l,new GameProfile(bot.m_20148_(),"TWRBot"));
            fake.m_7678_(bot.m_20185_(),bot.m_20186_(),bot.m_20189_(),0,0);
            if(fake.f_8941_.m_9290_()!=GameType.SURVIVAL)fake.f_8941_.m_143473_(GameType.SURVIVAL);
            var area=new AABB(pos).m_82377_(1.5,1.5,1.5);var existing=new HashSet<UUID>();
            for(var drop:l.m_45976_(ItemEntity.class,area))existing.add(drop.m_20148_());
            fake.m_21008_(InteractionHand.MAIN_HAND,bot.tool);bot.tool=ItemStack.f_41583_;
            boolean ok=false;
            try{ok=TreeChopBridge.breakSingle(fake,pos);}
            catch(RuntimeException ex){org.slf4j.LoggerFactory.getLogger(ExcavationWork.class).warn("Excavation break failed",ex);}
            finally{bot.tool=fake.m_21205_();fake.m_21008_(InteractionHand.MAIN_HAND,ItemStack.f_41583_);}
            for(var drop:l.m_45976_(ItemEntity.class,area))if(!existing.contains(drop.m_20148_())&&!drop.m_213877_()&&!collect(bot,drop))pendingDrops.add(drop.m_20148_());
            if(!ok||l.m_8055_(pos)==state){bot.fail(player,"Excavation break denied at "+pos);return;}
            broken++;previous=null;progress=0;
            if(l.m_8055_(pos).m_60795_())advance(bot);
            else if(++replacements>32){bot.fail(player,"Excavation block repeatedly replaced at "+pos);return;}
            if(!pendingDrops.isEmpty()||!room(bot))bot.startGatherUnload(player);
            return;
        }
        if(index>=plan.blocks.size())bot.finish(player,plan.kind+" complete: "+broken+" blocks broken");
    }
}
