package dev.twrbot;

import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

/** Bounded, explicit block harvesting. Breaks via normal Forge survival interaction. */
final class HarvestWork implements GatherJob {
    static final int MAX_RADIUS=GatherScan.MAX_RADIUS, MAX_COUNT=128;
    private final boolean wood;
    private final String dimension,filter;
    private final BlockPos center;
    private final int radius,limit;
    private final TagKey<Block> filterTag, category;
    private final ResourceLocation id;
    private final Set<BlockPos> skipped=new HashSet<>();
    private final Set<UUID> pendingDrops=new LinkedHashSet<>();
    private LoadedGatherScan scan;
    private TreeChopBridge.Tree tree;
    private int treeAttempts;
    private final LongRoute longRoute=new LongRoute();
    private final ArrayList<BlockPos> candidates=new ArrayList<>();
    private boolean wrongTier;
    private ItemStack observedTool=ItemStack.f_41583_;
    private final Set<BlockPos> triedStands=new HashSet<>();
    private BlockPos stand;
    private BlockPos target;
    private int progress,approach,done;
    private BlockState previous;
    private boolean needsBetterTool;
    HarvestWork(String kind,String dimension,BlockPos center,int radius,String filter,int count) {
        if(!kind.equals("mine") && !kind.equals("wood"))throw new IllegalArgumentException("Choose mine or wood");
        if(radius<1 || radius>MAX_RADIUS || count<1 || count>MAX_COUNT)throw new IllegalArgumentException("Radius 1-512, count 1-128");
        this.wood=kind.equals("wood");this.dimension=dimension;this.center=center;this.radius=radius;this.limit=count;
        this.filter=filter;this.scan=new LoadedGatherScan(center,radius);
        boolean tag=filter.startsWith("#");
        id=ResourceLocation.m_135820_(tag?filter.substring(1):filter);
        if(id==null || (!tag && !ForgeRegistries.BLOCKS.containsKey(id)))throw new IllegalArgumentException("Invalid block ID/tag");
        filterTag=tag?TagKey.m_203882_(Registries.f_256747_,id):null;
        if(tag && (ForgeRegistries.BLOCKS.tags()==null || ForgeRegistries.BLOCKS.tags().getTagNames().noneMatch(t->t.equals(filterTag))))throw new IllegalArgumentException("Unknown block tag: "+filter);
        category=TagKey.m_203882_(Registries.f_256747_,new ResourceLocation("minecraft",wood?"logs":"mineable/pickaxe"));
    }
    static String normalizeFilter(String value) {return value.equalsIgnoreCase("logs")?"#minecraft:logs":value;}
    static boolean isTool(ItemStack s) { return !s.m_41619_() && (s.canPerformAction(ToolActions.AXE_DIG)||s.canPerformAction(ToolActions.PICKAXE_DIG)||s.canPerformAction(ToolActions.SHOVEL_DIG)||s.canPerformAction(ToolActions.HOE_DIG)||s.canPerformAction(ToolActions.SHEARS_DIG)); }
    private boolean usable(ItemStack s) { return !s.m_41619_() && s.canPerformAction(wood?ToolActions.AXE_DIG:ToolActions.PICKAXE_DIG); }
    public String status(ItemStack s) {
        return (!usable(s)||needsBetterTool?"WAIT_TOOL":target==null?"SEARCH "+scan.progress()+"/"+scan.total()+" chunks": "GATHER "+(wood?"wood":"mine"))+" "+done+"/"+limit+(wood?" trees":" blocks")+"; "+filter;
    }
    private boolean filterState(BlockState state) {
        if(wood && TreeChopBridge.chopped(state))return true;
        return !state.m_60795_()&&state.m_204336_(category)&&
            (filterTag!=null?state.m_204336_(filterTag):id.equals(ForgeRegistries.BLOCKS.getKey(state.m_60734_())));
    }
    private boolean matches(ServerLevel level,ServerPlayer player,BlockPos p,BlockState state) {
        if(state.m_60795_() || (!wood||!TreeChopBridge.chopped(state))&&level.m_7702_(p)!=null ||
            state.m_60800_(level,p)<0 || !level.m_7966_(player,p) || !level.m_6857_().m_61937_(p))return false;
        return filterState(wood?TreeChopBridge.original(level,p,state):state);
    }
    private boolean correctTool(LogisticsBot bot,ServerLevel level,BlockPos p,BlockState s){
        return bot.tool.m_41735_(wood?TreeChopBridge.original(level,p,s):s);
    }
    private boolean cargoSpace(LogisticsBot bot) {
        for(int i=0;i<bot.cargo.getSlots();i++){
            var stack=bot.cargo.getStackInSlot(i);
            if(stack.m_41619_() || CargoLayout.slotHasRoom(stack.m_41613_(),stack.m_41741_(),bot.cargo.getSlotLimit(i)))return true;
        }
        return false; // no free slots or partially filled stacks
    }
    public void suspendPath(LogisticsBot bot){
        longRoute.reset();stand=null;triedStands.clear();approach=0;bot.m_21573_().m_26573_();
    }
    private boolean recoverOverflow(LogisticsBot bot,ServerLevel l){
        var iter=pendingDrops.iterator();boolean overflow=false;
        while(iter.hasNext()){
            var entity=l.m_8791_(iter.next());
            if(!(entity instanceof ItemEntity drop)||drop.m_213877_()||bot.m_20238_(drop.m_20182_())>128*128){iter.remove();continue;}
            var rest=ItemHandlerHelper.insertItem(bot.cargo,drop.m_32055_().m_41777_(),false);
            if(rest.m_41619_()){drop.m_146870_();iter.remove();}else{drop.m_32045_(rest);overflow=true;}
        }
        return !overflow;
    }
    private void resetTarget(LogisticsBot bot) {
        longRoute.reset();target=null;tree=null;treeAttempts=0;stand=null;triedStands.clear();previous=null;progress=approach=0;bot.m_21573_().m_26573_();
    }
    public void tick(LogisticsBot bot,ServerLevel level,ServerPlayer player) {
        if(!BotDatabase.dimension(level).equals(dimension)) {bot.fail(player,"Gather area is in another dimension");return;}
        if(!pendingDrops.isEmpty()&&!recoverOverflow(bot,level)){bot.startGatherUnload(player);return;}
        if(!cargoSpace(bot)){bot.startGatherUnload(player);return;}
        if(done>=limit) {bot.finish(player,"Gather complete: "+done+(wood?" trees":" blocks"));return;}
        if(!usable(bot.tool)) {resetTarget(bot);observedTool=ItemStack.f_41583_;needsBetterTool=false;return;}
        if(observedTool!=bot.tool) {
            observedTool=bot.tool;needsBetterTool=false;wrongTier=false;
            scan=new LoadedGatherScan(center,radius);candidates.clear();resetTarget(bot);
        }
        if(needsBetterTool)return;
        if(target==null) {
            // Search closer shells first, limit reads per work tick and keep remaining candidates.
            if(candidates.isEmpty() && !scan.exhausted()) {
                var found=new ArrayList<BlockPos>();scan.batch(level,this::filterState,found);
                for(var p:found){
                    if(skipped.contains(p)||!level.m_46749_(p))continue;
                    var state=level.m_8055_(p);
                    if(!matches(level,player,p,state))continue;
                    if(!correctTool(bot,level,p,state)){wrongTier=true;continue;}
                    candidates.add(p);
                }
            }
            if(!candidates.isEmpty()) {
                candidates.sort(Comparator.comparingDouble(p->bot.m_20238_(Vec3.m_82512_(p))));
                target=candidates.remove(0);
                if(wood){
                    try{tree=TreeChopBridge.detect(level,player,bot,target);}
                    catch(RuntimeException ex){bot.fail(player,"TreeChop detection failed; see server log");org.slf4j.LoggerFactory.getLogger(HarvestWork.class).warn("Tree detection failed",ex);return;}
                    if(tree==null||!scan.contains(tree.root())){
                        skipped.add(target);resetTarget(bot);return;
                    }
                    target=tree.root();
                    if(!matches(level,player,target,level.m_8055_(target))){skipped.addAll(tree.logs());resetTarget(bot);return;}
                }
            } else {
                if(!scan.exhausted())return;
                if(wrongTier){needsBetterTool=true;return;}
                bot.finish(player,"Gather stopped: "+done+"/"+limit+(wood?" trees":" blocks")+"; no more reachable matching blocks in loaded area");return;
            }
        }
        if(!level.m_46749_(target)) {skipped.add(target);resetTarget(bot);return;}
        var state=level.m_8055_(target);
        if(!matches(level,player,target,state)) {skipped.add(target);resetTarget(bot);return;}
        if(!correctTool(bot,level,target,state)) {wrongTier=true;resetTarget(bot);return;}
        var centerVec=Vec3.m_82512_(target);
        if(bot.m_146892_().m_82557_(centerVec)>12.25 ||
            !target.equals(level.m_45547_(new ClipContext(bot.m_146892_(),centerVec,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,bot)).m_82425_())) {
            progress=0;
            if(bot.m_20238_(centerVec)>32*32){
                if(!longRoute.advance(bot,level,target)){if(wood)skipped.addAll(tree.logs());else skipped.add(target);resetTarget(bot);}
                return;
            }
            longRoute.reset();
            var nav=bot.m_21573_();
            // Keep existing route moving. Replan only when it ends or times out.
            if(stand!=null && !nav.m_26571_() && ++approach<120)return;
            if(stand!=null){triedStands.add(stand);stand=null;nav.m_26573_();}
            approach=0;
            var stands=new HashSet<BlockPos>();
            for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int dy=-2;dy<=1;dy++) {
                var p=new BlockPos(target.m_123341_()+dx,target.m_123342_()+dy,target.m_123343_()+dz);
                if(triedStands.contains(p)||!level.m_46749_(p)||p.equals(target))continue;
                var eye=new Vec3(p.m_123341_()+.5,p.m_123342_()+1.5,p.m_123343_()+.5);
                if(eye.m_82557_(centerVec)>12.25)continue;
                if(!target.equals(level.m_45547_(new ClipContext(eye,centerVec,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,bot)).m_82425_()))continue;
                stands.add(p);
            }
            var path=stands.isEmpty()?null:nav.m_26548_(stands,0);
            if(path==null || !path.m_77403_() || !nav.m_26536_(path,1)) {
                skipped.add(target);resetTarget(bot);return;
            }
            stand=path.m_77406_();
            return;
        }
        bot.m_21573_().m_26573_();
        if(previous!=state) {progress=0;previous=state;}
        double speed=Math.max(0.01,bot.tool.m_41691_(state));
        int required=Math.max(10,(int)Math.ceil(state.m_60800_(level,target)*30/speed));
        progress+=10;
        if(progress<required)return;
        // The fake player has its own identity, so Forge/claim rules can deny it.
        // It receives the real tool only for the duration of the normal survival break.
        var fake=FakePlayerFactory.get(level,new GameProfile(bot.m_20148_(),"TWRBot"));
        fake.m_7678_(bot.m_20185_(),bot.m_20186_(),bot.m_20189_(),0,0);
        if(fake.f_8941_.m_9290_()!=GameType.SURVIVAL)fake.f_8941_.m_143473_(GameType.SURVIVAL);
        if(wood && (tree==null || !tree.permitted(level,player))){bot.fail(player,"Tree contains unavailable/protected blocks");return;}
        var area=wood?tree.drops():new AABB(target).m_82377_(1.5,1.5,1.5);
        int beforeChops=wood?tree.chops(level):0,beforeLogs=wood?tree.remaining(level):0;
        Set<UUID> existing=new HashSet<>();
        for(var drop:level.m_45976_(ItemEntity.class,area))existing.add(drop.m_20148_());
        boolean broken=false;
        // Move ownership of the exact stack, rather than copying it.
        fake.m_21008_(InteractionHand.MAIN_HAND,bot.tool);
        bot.tool=ItemStack.f_41583_;
        try {broken=TreeChopBridge.breakOnce(fake,target,wood);}
        catch(RuntimeException error) {
            org.slf4j.LoggerFactory.getLogger(HarvestWork.class).warn("Harvest failed",error);
        } finally {
            bot.tool=fake.m_21205_();
            fake.m_21008_(InteractionHand.MAIN_HAND,ItemStack.f_41583_);
        }
        // A successful TreeChop action cancels the vanilla break. Collect genuine drops even when it returns false.
        boolean completed=!wood && broken && level.m_8055_(target)!=state;
        if(wood)completed=tree.allLoaded(level)&&tree.remaining(level)==0;
        if(completed)done++;
        boolean overflow=false;
        for(var drop:level.m_45976_(ItemEntity.class,area)) {
            if(existing.contains(drop.m_20148_()) || drop.m_213877_())continue;
            ItemStack stack=drop.m_32055_();
            ItemStack remainder=ItemHandlerHelper.insertItem(bot.cargo,stack.m_41777_(),false);
            if(remainder.m_41619_())drop.m_146870_();
            else {drop.m_32045_(remainder);pendingDrops.add(drop.m_20148_());overflow=true;}
        }
        // Track only actual excess drops, then collect them after the return trip.
        if(overflow || !cargoSpace(bot)){
            if(completed){if(wood)skipped.addAll(tree.logs());resetTarget(bot);}
            else {progress=0;previous=null;}
            bot.startGatherUnload(player);return;
        }
        if(wood && !completed){
            int afterChops=tree.chops(level),afterLogs=tree.remaining(level);
            if(++treeAttempts>128 || (afterChops<=beforeChops&&afterLogs>=beforeLogs&&level.m_8055_(target)==state)){
                skipped.addAll(tree.logs());resetTarget(bot);return;
            }
            if(!matches(level,player,target,level.m_8055_(target))){
                // Never claim a whole tree was felled if logs still remain.
                bot.fail(player,"Tree partially felled; remaining logs preserved");return;
            }
            progress=0;previous=null;return;
        }
        if(wood)skipped.addAll(tree.logs());else if(!completed)skipped.add(target);
        resetTarget(bot);
        if(done>=limit)bot.finish(player,"Gather complete: "+done+(wood?" trees":" blocks"));
    }
}
