package dev.twrbot;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.*;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;

public final class LogisticsBot extends PathfinderMob {
    UUID owner;
    String botName="";
    static final int CARGO_SLOTS=CargoLayout.SLOTS;
    final ItemStackHandler cargo=new ItemStackHandler(CARGO_SLOTS);
    private final BotChunkTicket chunkTicket=new BotChunkTicket();
    private final LongRoute longRoute=new LongRoute();
    final TaskQueue queue=new TaskQueue();
    ItemStack tool=ItemStack.f_41583_;
    private GatherJob gather;
    private GatherService gatherService;
    private DepositSession deposit;
    private int serviceSteps,returnAttempts;
    private enum Mode { IDLE,FOLLOW,LOAD,DELIVER,SORT_LOAD,SORT_DELIVER,GATHER,GATHER_SERVICE }
    private Mode mode=Mode.IDLE;
    private String source,target;
    private ResourceLocation item;
    private int amount, ticks;
    private long sortedItems;
    private int positionTicks;
    private final Set<String> skippedTargets=new HashSet<>();
    private final Set<String> unreachableTargets=new HashSet<>();
    public LogisticsBot(EntityType<? extends PathfinderMob> type,Level level) {
        super(type,level); m_21530_();
    }
    void assign(UUID owner,String name) {
        this.owner=owner; botName=name; m_6593_(Component.m_237113_("Bot: "+name)); m_20340_(true);
    }
    @Override protected net.minecraft.world.InteractionResult m_6071_(net.minecraft.world.entity.player.Player p,net.minecraft.world.InteractionHand hand){
        if(hand==net.minecraft.world.InteractionHand.MAIN_HAND&&p instanceof ServerPlayer server&&owner!=null&&owner.equals(p.m_20148_())){
            if(m_20238_(p.m_20182_())<=16)BotInventory.open(this,server);
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return super.m_6071_(p,hand);
    }
    boolean empty() {
        for(int i=0;i<cargo.getSlots();i++) if(!cargo.getStackInSlot(i).m_41619_()) return false;
        return true;
    }
    String status() {
        String sorting=(mode==Mode.SORT_LOAD || mode==Mode.SORT_DELIVER)?" from "+source+"; sorted "+sortedItems:"";
        String route=(mode==Mode.LOAD || mode==Mode.SORT_LOAD)?" -> "+source:
            (mode==Mode.DELIVER || mode==Mode.SORT_DELIVER)?" -> "+target:"";
        String work=mode==Mode.GATHER && gather!=null?gather.status(tool):mode+sorting+route;
        if(mode==Mode.GATHER_SERVICE&&gatherService!=null&&gather!=null)
            work="GATHER "+gatherService.phase()+" "+(deposit==null?"":deposit.status())+"; "+gather.status(tool);
        if(mode==Mode.DELIVER&&deposit!=null)work="DELIVER "+deposit.status();
        return work+"; cargo "+(empty()?"empty":"loaded")+"; queue "+queue.list().size()+(queue.paused()?" (paused)":"");
    }
    void sort(String source) {
        if(!empty()) throw new IllegalArgumentException("Recover or deliver existing cargo first");
        clearMotion(); this.source=source; target=null; sortedItems=0; ticks=0; skippedTargets.clear(); unreachableTargets.clear(); mode=Mode.SORT_LOAD;
    }
    private void clearMotion() { gather=null;gatherService=null;deposit=null;longRoute.reset();mode=Mode.IDLE; m_21573_().m_26573_(); }
    void stop() { clearMotion(); queue.pause(); }
    void gather(GatherJob job) {
        // Gathering may append to existing cargo; the work loop checks remaining capacity.
        clearMotion(); gather=job; mode=Mode.GATHER; ticks=0;
    }
    void startGatherUnload(ServerPlayer player){
        if(gather==null)return;
        gather.suspendPath(this);
        gatherService=new GatherService(m_20183_());deposit=null;serviceSteps=returnAttempts=0;
        longRoute.reset();m_21573_().m_26573_();mode=Mode.GATHER_SERVICE;ticks=0;
        player.m_213846_(Component.m_237113_("[TWRBot "+botName+"] Cargo needs unloading; going to default storage"));
    }
    private void blockGather(ServerPlayer p,String reason){
        gatherService.block();queue.pause();deposit=null;longRoute.reset();m_21573_().m_26573_();
        MenuNetwork.feedback(p,"["+botName+"] "+reason+"; gather and queue paused. Fix storage and Resume.");
    }
    void resumeQueue(){
        queue.resume();
        if(mode==Mode.GATHER_SERVICE&&gatherService!=null&&gatherService.phase()==GatherService.Phase.BLOCKED){
            gatherService.resume();serviceSteps=returnAttempts=0;deposit=null;longRoute.reset();m_21573_().m_26573_();
        }
    }
    void recoverCargo(){
        if(mode==Mode.GATHER_SERVICE&&gatherService!=null){
            gatherService.block();queue.pause();deposit=null;longRoute.reset();m_21573_().m_26573_();
        }else stop();
        for(int i=0;i<cargo.getSlots();i++){var stack=cargo.extractItem(i,64,false);if(!stack.m_41619_())m_19983_(stack);}
    }
    private void tickGatherService(ServerLevel l,ServerPlayer p){
        var service=gatherService;
        if(service==null||gather==null){fail(p,"Gather service unavailable");return;}
        if(service.phase()==GatherService.Phase.BLOCKED)return;
        if(service.phase()==GatherService.Phase.UNLOAD){
            if(empty()){
                service.returning();deposit=null;longRoute.reset();m_21573_().m_26573_();serviceSteps=returnAttempts=0;return;
            }
            var db=BotDatabase.get(l.m_7654_());
            String destination=db.defaultTarget(owner,BotDatabase.dimension(l));
            if(destination.isBlank()){blockGather(p,"No default storage configured");return;}
            if(deposit==null||!deposit.selector().equals(destination)){
                m_21573_().m_26573_();deposit=new DepositSession(destination,null);
            }
            var result=deposit.tick(this,l,p,db);
            if(result==DepositSession.Result.BLOCKED){blockGather(p,deposit.reason());return;}
            if(result==DepositSession.Result.COMPLETE){
                service.returning();deposit=null;longRoute.reset();serviceSteps=returnAttempts=0;
            }
            return;
        }
        var origin=service.origin;double d=m_20238_(Vec3.m_82512_(origin));
        if(d<=9&&l.m_46749_(origin)){
            longRoute.reset();m_21573_().m_26573_();gatherService=null;deposit=null;mode=Mode.GATHER;ticks=0;
            return;
        }
        if(++serviceSteps>600){blockGather(p,"Return route timed out");return;}
        if(d>32*32){
            if(!longRoute.advance(this,l,origin))blockGather(p,"Unable to return to gathering area");
            return;
        }
        longRoute.reset();
        if(!m_21573_().m_26571_())return;
        if(++returnAttempts>5){blockGather(p,"Unable to return to gathering area");return;}
        var path=m_21573_().m_7864_(origin,1);
        if(path!=null&&path.m_77403_())m_21573_().m_26536_(path,1);
    }
    private void startQueued(ServerPlayer player) {
        var task=queue.next(); if(task==null)return;
        StringBuilder response=new StringBuilder();
        int ok=BotCommands.runPlayer(player,task.action(),botName+" "+task.args(),response::append);
        if(ok==1)queue.accepted();
        else { queue.pause(); player.m_213846_(Component.m_237113_("[TWRBot "+botName+"] Queue paused: "+response)); }
    }
    void follow() { stop(); mode=Mode.FOLLOW; }
    void haul(String source,String target,ResourceLocation item,int amount) {
        if(!empty()) throw new IllegalArgumentException("Recover or deliver existing cargo first");
        clearMotion();this.source=source; this.target=target; this.item=item; this.amount=amount;
        ticks=0; mode=Mode.LOAD; m_21573_().m_26573_();
    }
    void deliver(String target) {
        if(empty()) throw new IllegalArgumentException("Cargo is empty");
        clearMotion();this.source=null;this.target=target; ticks=0; mode=Mode.DELIVER; m_21573_().m_26573_();
    }
    static IItemHandler handler(ServerLevel level,ServerPlayer player,BlockPos pos) {
        if(!level.m_46749_(pos) || !level.m_7966_(player,pos)) return null;
        var be=level.m_7702_(pos);
        if(!(be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity)) return null;
        if(be instanceof ChestBlockEntity && level.m_8055_(pos).m_61143_(ChestBlock.f_51479_)!=ChestType.SINGLE) return null;
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
    }
    /** Routing only reads loaded, permitted containers and simulates insertion. */
    private SortPlanner.Candidate chooseTarget(ServerLevel level,ServerPlayer player,BotDatabase db,ItemStack stack) {
        var options=new ArrayList<SortPlanner.Candidate>();
        for(var w:db.warehouses(owner)) {
            if(w.input() || w.name().equals(source) || !w.dimension().equals(BotDatabase.dimension(level))
                || skippedTargets.contains(w.name()) || unreachableTargets.contains(w.name())) continue;
            int specificity=w.specificity(stack);
            if(specificity==0) continue;
            var h=handler(level,player,w.pos());
            if(h==null) continue;
            int capacity=stack.m_41613_()-ItemHandlerHelper.insertItem(h,stack.m_41777_(),true).m_41613_();
            options.add(new SortPlanner.Candidate(w.name(),specificity,
                m_20238_(Vec3.m_82512_(w.pos())),capacity));
        }
        var ranked=SortPlanner.rank(options,skippedTargets);
        return ranked.isEmpty()?null:ranked.get(0);
    }
    private ItemStack firstCargo() {
        for(int i=0;i<cargo.getSlots();i++) if(!cargo.getStackInSlot(i).m_41619_()) return cargo.getStackInSlot(i);
        return ItemStack.f_41583_;
    }
    private boolean reroute(ServerLevel level,ServerPlayer player,BotDatabase db,String why) {
        if(target!=null) skippedTargets.add(target);
        var next=chooseTarget(level,player,db,firstCargo());
        if(next==null) { fail(player,why+"; no alternative; cargo preserved (sorted "+sortedItems+")"); return false; }
        target=next.name(); ticks=0; m_21573_().m_26573_(); return true;
    }
    private void sortLoad(ServerLevel level,ServerPlayer player,BotDatabase db,IItemHandler h) {
        boolean hasItems=false;
        skippedTargets.clear();
        for(int i=0;i<h.getSlots();i++) {
            ItemStack sample=h.extractItem(i,64,true);
            if(sample.m_41619_()) {
                if(!h.getStackInSlot(i).m_41619_()) hasItems=true;
                continue;
            }
            hasItems=true;
            var next=chooseTarget(level,player,db,sample);
            if(next==null) continue;
            int accepted=sample.m_41613_()-ItemHandlerHelper.insertItem(cargo,sample.m_41777_(),true).m_41613_();
            int count=Math.min(accepted,next.capacity());
            if(count<=0) continue;
            var got=h.extractItem(i,count,false);
            if(got.m_41619_()) continue;
            var rest=ItemHandlerHelper.insertItem(cargo,got,false);
            if(!rest.m_41619_()) {
                rest=h.insertItem(i,rest,false);
                if(!rest.m_41619_()) m_19983_(rest);
            }
            if(empty()) continue;
            target=next.name(); mode=Mode.SORT_DELIVER; ticks=0; return;
        }
        if(hasItems) fail(player,"No eligible destination for remaining input; sorted "+sortedItems+" items");
        else finish(player,"Input empty; sorted "+sortedItems+" items");
    }
    private void sortDeliver(ServerLevel level,ServerPlayer player,BotDatabase db,BotDatabase.Warehouse w,IItemHandler h) {
        for(int i=0;i<cargo.getSlots();i++) {
            var stack=cargo.getStackInSlot(i);
            if(stack.m_41619_() || !w.accepts(stack)) continue;
            int can=stack.m_41613_()-ItemHandlerHelper.insertItem(h,stack.m_41777_(),true).m_41613_();
            if(can<=0) continue;
            var got=cargo.extractItem(i,can,false);
            int extracted=got.m_41613_();
            var rest=ItemHandlerHelper.insertItem(h,got,false);
            sortedItems+=extracted-rest.m_41613_();
            if(!rest.m_41619_()) cargo.insertItem(i,rest,false);
        }
        if(empty()) {
            skippedTargets.clear(); target=null; mode=Mode.SORT_LOAD; ticks=0;
        } else reroute(level,player,db,"Target full or rules changed");
    }
    void finish(ServerPlayer player,String why) { clearMotion(); player.m_213846_(Component.m_237113_("[TWRBot "+botName+"] "+why)); }
    void fail(ServerPlayer player,String why) {
        stop(); player.m_213846_(Component.m_237113_("[TWRBot "+botName+"] "+why));
    }
    @Override public void m_8119_() {
        // A manually retired legacy entity may reappear when its old chunk loads.
        // Remove the actual entity, with its cargo, rather than replacing it.
        if(m_20193_() instanceof ServerLevel l && owner!=null && BotDatabase.get(l.m_7654_()).retired(m_20148_(),owner)) {
            m_142687_(Entity.RemovalReason.KILLED);return;
        }
        super.m_8119_();
        if(!(m_20193_() instanceof ServerLevel level) || owner==null) return;
        chunkTicket.update(this,level,TwrBot.KEEP_CHUNKS.get() && level.m_7654_().m_6846_().m_11259_(owner)!=null);
        if(++positionTicks%20==0) remember(level);
        if(BotInventory.opened(this,level.m_7654_().m_6846_().m_11259_(owner))){m_21573_().m_26573_();return;}
        if(mode==Mode.IDLE) {
            if(positionTicks%10==0 && queue.next()!=null) {
                var p=level.m_7654_().m_6846_().m_11259_(owner);
                if(p!=null && p.m_20193_()==level)startQueued(p);
            }
            return;
        }
        if(++ticks%10!=0) return;
        ServerPlayer player=level.m_7654_().m_6846_().m_11259_(owner);
        if(player==null || player.m_20193_()!=level) { m_21573_().m_26573_(); ticks=0; return; }
        if(mode==Mode.GATHER) {
            gather.tick(this,level,player);
            return;
        }
        if(mode==Mode.GATHER_SERVICE){tickGatherService(level,player);return;}
        if(mode==Mode.DELIVER){
            if(deposit==null)deposit=new DepositSession(target,source);
            var result=deposit.tick(this,level,player,BotDatabase.get(level.m_7654_()));
            if(result==DepositSession.Result.COMPLETE)finish(player,"Delivery complete");
            else if(result==DepositSession.Result.BLOCKED)fail(player,deposit.reason()+"; remaining cargo preserved");
            return;
        }
        if(mode==Mode.FOLLOW) {
            if(m_20238_(player.m_20182_())>9) m_21573_().m_5624_(player,1);
            else m_21573_().m_26573_();
            return;
        }
        var db=BotDatabase.get(level.m_7654_());
        if(ticks>1200) {
            if(mode==Mode.SORT_DELIVER) {
                unreachableTargets.add(target);
                reroute(level,player,db,"Destination path timed out");
            }
            else fail(player,"Task timeout; cargo preserved");
            return;
        }
        boolean sortingDelivery=mode==Mode.SORT_DELIVER;
        var w=db.warehouse(owner,(mode==Mode.LOAD || mode==Mode.SORT_LOAD)?source:target);
        if(w==null || !w.dimension().equals(BotDatabase.dimension(level))
            || (mode==Mode.SORT_LOAD && !w.input())
            || (sortingDelivery && (w.input() || w.name().equals(source) || !w.accepts(firstCargo())))) {
            if(sortingDelivery) reroute(level,player,db,"Warehouse missing or rule changed");
            else fail(player,"Warehouse missing, wrong dimension or input role changed");
            return;
        }
        var h=handler(level,player,w.pos());
        if(h==null) {
            if(sortingDelivery) reroute(level,player,db,"Warehouse unavailable or chunk unloaded");
            else fail(player,"Warehouse unavailable or chunk unloaded");
            return;
        }
        if(sortingDelivery) {
            ItemStack sample=firstCargo();
            if(ItemHandlerHelper.insertItem(h,sample.m_41777_(),true).m_41613_()==sample.m_41613_()) {
                reroute(level,player,db,"Warehouse full"); return;
            }
        }
        var center=Vec3.m_82512_(w.pos());
        var hit=level.m_45547_(new ClipContext(m_146892_(),center,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,this));
        if(m_20238_(center)>6.25 || !w.pos().equals(hit.m_82425_())) {
            if(m_20238_(center)>32*32){longRoute.advance(this,level,w.pos());return;}
            longRoute.reset();
            var path=m_21573_().m_7864_(w.pos(),1);
            if(path!=null) m_21573_().m_26536_(path,1);
            return;
        }
        m_21573_().m_26573_();
        if(mode==Mode.SORT_LOAD) {
            sortLoad(level,player,db,h);
        } else if(mode==Mode.SORT_DELIVER) {
            sortDeliver(level,player,db,w,h);
        } else if(mode==Mode.LOAD) {
            var dests=db.targets(owner,BotDatabase.dimension(level),target);
            var sampleItem=new ItemStack(ForgeRegistries.ITEMS.getValue(item));
            if(dests.stream().noneMatch(dest->!dest.name().equals(source)&&dest.accepts(sampleItem))) {
                fail(player,"Target rule changed or destination unavailable"); return;
            }
            int remaining=amount;
            for(int i=0;i<h.getSlots() && remaining>0;i++) {
                ItemStack sample=h.extractItem(i,remaining,true);
                if(sample.m_41619_() || !item.equals(ForgeRegistries.ITEMS.getKey(sample.m_41720_()))) continue;
                int can=sample.m_41613_()-ItemHandlerHelper.insertItem(cargo,sample,true).m_41613_();
                if(can<=0) continue;
                ItemStack got=h.extractItem(i,can,false);
                ItemStack rest=ItemHandlerHelper.insertItem(cargo,got,false);
                remaining-=got.m_41613_()-rest.m_41613_();
                if(!rest.m_41619_()) { rest=h.insertItem(i,rest,false); if(!rest.m_41619_()) m_19983_(rest); }
            }
            if(empty()) { fail(player,"No requested items available"); return; }
            mode=Mode.DELIVER; ticks=0;
        }
        var be=level.m_7702_(w.pos()); if(be!=null) be.m_6596_();
    }
    @Override public void m_7380_(CompoundTag tag) {
        super.m_7380_(tag); if(owner!=null) tag.m_128362_("BotOwner",owner);
        tag.m_128359_("BotName",botName); tag.m_128365_("Cargo",cargo.serializeNBT());
        tag.m_128365_("WorkTool",tool.m_41739_(new CompoundTag()));
        var tasks=new net.minecraft.nbt.ListTag();
        for(var task:queue.list()) { var t=new CompoundTag();t.m_128359_("Action",task.action());t.m_128359_("Args",task.args());tasks.add(t); }
        tag.m_128365_("WorkQueue",tasks);
    }
    void loadCargo(CompoundTag tag) {
        // Forge deserializeNBT sizes the handler from the old Size field.
        // Keep all existing slots by copying the tag and setting the expanded size before loading.
        cargo.deserializeNBT(CargoLayout.expand(tag));
    }
    @Override public void m_7378_(CompoundTag tag) {
        super.m_7378_(tag); if(tag.m_128403_("BotOwner")) owner=tag.m_128342_("BotOwner");
        botName=tag.m_128461_("BotName"); loadCargo(tag.m_128469_("Cargo")); mode=Mode.IDLE;
        tool=ItemStack.m_41712_(tag.m_128469_("WorkTool"));
        queue.clear();var tasks=tag.m_128437_("WorkQueue",10);
        for(int i=0;i<Math.min(tasks.size(),TaskQueue.MAX);i++) {
            var t=tasks.m_128728_(i);
            try {queue.add(new TaskQueue.Task(t.m_128461_("Action"),t.m_128461_("Args")));}catch(IllegalArgumentException ignored){}
        }
        if(!queue.list().isEmpty())queue.pause();
    }
    void remember(ServerLevel level) {
        var db=BotDatabase.get(level.m_7654_());
        var record=db.bot(m_20148_());
        if(record!=null && owner!=null && owner.equals(record.owner()))
            db.remember(m_20148_(),BotDatabase.dimension(level),m_20183_());
    }
    @Override public void m_142687_(Entity.RemovalReason reason) {
        chunkTicket.release(m_20148_());
        if(m_20193_() instanceof ServerLevel l && owner!=null &&
            (reason==Entity.RemovalReason.KILLED || reason==Entity.RemovalReason.DISCARDED)) {
            if(reason==Entity.RemovalReason.KILLED) {
                if(!tool.m_41619_()) { m_19983_(tool);tool=ItemStack.f_41583_; }
                for(int i=0;i<cargo.getSlots();i++) {
                    var s=cargo.extractItem(i,64,false); if(!s.m_41619_()) m_19983_(s);
                }
            }
            BotDatabase.get(l.m_7654_()).release(m_20148_());
        }
        if(m_20193_() instanceof ServerLevel l && owner!=null &&
            reason==Entity.RemovalReason.UNLOADED_TO_CHUNK) remember(l);
        super.m_142687_(reason);
    }
    @Override public Packet<ClientGamePacketListener> m_5654_() { return NetworkHooks.getEntitySpawningPacket(this); }
}





