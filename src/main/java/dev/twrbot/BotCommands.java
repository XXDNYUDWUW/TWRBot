package dev.twrbot;

import java.util.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod.EventBusSubscriber(modid=TwrBot.ID)
public final class BotCommands {
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger(BotCommands.class);
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        var root=Commands.m_82127_("twrnpc");
        for(String action:List.of("summon","recall","purge","follow","stay","dismiss","kill","haul","deliver","recover","sort","warehouse","gather","equip","unequip","queue","group","tunnel","clear","inventory")) {
            root.then(Commands.m_82127_(action).then(Commands.m_82129_("args",StringArgumentType.greedyString())
                .suggests((c,b)->suggest(c,b,action))
                .executes(c->run(c,action,StringArgumentType.getString(c,"args")))));
        }
        root.then(Commands.m_82127_("list").executes(c->run(c,"list","")));
        e.getDispatcher().register(root);
    }
    /** Brigadier completion for actual local registry IDs, tags and warehouse/bot names. */
    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggest(
        CommandContext<CommandSourceStack> context,com.mojang.brigadier.suggestion.SuggestionsBuilder builder,String action) {
        ServerPlayer p;
        try {p=context.getSource().m_81375_();}catch(com.mojang.brigadier.exceptions.CommandSyntaxException e){return builder.buildFuture();}
        var db=BotDatabase.get(p.m_20194_());var owner=p.m_20148_();
        String raw=builder.getRemaining();String[] words=raw.split("\\s+",-1);int idx=words.length-1;
        String part=words[idx];var out=builder.createOffset(builder.getStart()+raw.length()-part.length());
        Collection<String> options=List.of();
        boolean item=(action.equals("haul") && idx==3)||(action.equals("queue") && idx==5 && words[2].equals("haul"));
        boolean block=(action.equals("gather") && idx==6)||(action.equals("queue") && idx==8 && words[2].equals("gather"));
        boolean rules=action.equals("warehouse") && idx>=5 && words[0].equals("set");
        boolean groupMembers=action.equals("group") && idx>=2 && words[0].equals("set");
        if(item || block || rules || groupMembers) {
            int comma=(rules||groupMembers)?part.lastIndexOf(','):-1;
            if(comma>=0){out=out.createOffset(out.getStart()+comma+1);part=part.substring(comma+1);}
            var found=new ArrayList<String>();
            if(block) {
                ForgeRegistries.BLOCKS.getKeys().forEach(id->found.add(id.toString()));
                var tags=ForgeRegistries.BLOCKS.tags();if(tags!=null)tags.getTagNames().forEach(t->found.add("#"+t.f_203868_()));
            } else {
                ForgeRegistries.ITEMS.getKeys().forEach(id->found.add(id.toString()));
                if(rules||groupMembers){var tags=ForgeRegistries.ITEMS.tags();if(tags!=null)tags.getTagNames().forEach(t->found.add("#"+t.f_203868_()));}
                if(rules){found.add("*");try{ItemGroups.global().list(owner).keySet().forEach(n->found.add("@"+n));}catch(IllegalArgumentException ignored){}}
            }
            options=found;
        } else if(action.equals("group") && idx==0)options=List.of("set","remove","list");
        else if(action.equals("group") && idx==1){try{options=ItemGroups.global().list(owner).keySet();}catch(IllegalArgumentException ignored){}}
        else if(action.equals("warehouse") && idx==0)options=List.of("set","input","remove","list","default","clear-default","group-set","group-remove","group-list");
        else if(action.equals("warehouse") && idx==1) {
            var dim=BotDatabase.dimension((ServerLevel)p.m_20193_());
            if(words[0].equals("group-set")||words[0].equals("group-remove"))options=db.storageGroups(owner,dim).stream().map(BotDatabase.StorageGroup::name).toList();
            else {var values=new ArrayList<>(db.warehouses(owner).stream().map(BotDatabase.Warehouse::name).toList());
                if(words[0].equals("default"))db.storageGroups(owner,dim).forEach(g->values.add("@"+g.name()));
                options=values;
            }
        }
        else if(idx==0 && !action.equals("summon"))options=db.bots(owner).values().stream().map(BotDatabase.Bot::name).toList();
        else if(action.equals("queue") && idx==1)options=List.of("add","resume","pause","clear","list");
        else if(action.equals("queue") && idx==2 && words[1].equals("add"))options=List.of("gather","haul","sort","deliver","tunnel","clear");
        else if(action.equals("queue") && idx==2 && words[1].equals("clear"))options=List.of("confirm");
        else if(action.equals("tunnel") && idx==4)options=List.of("north","south","east","west");
        else if(action.equals("gather") && idx==1)options=List.of("mine","wood");
        else if((action.equals("haul") && (idx==1 || idx==2)) || ((action.equals("sort")||action.equals("deliver")) && idx==1)
            || (action.equals("queue") && idx>=3 && (words[2].equals("haul") && idx<=4 || (words[2].equals("sort")||words[2].equals("deliver")) && idx==3)))
            {
                var values=new ArrayList<>(db.warehouses(owner).stream().map(BotDatabase.Warehouse::name).toList());
                if(action.equals("deliver") || action.equals("haul")&&idx==2 || action.equals("queue")&&(words[2].equals("deliver")||words[2].equals("haul")&&idx==4))
                    db.storageGroups(owner,BotDatabase.dimension((ServerLevel)p.m_20193_())).forEach(g->values.add("@"+g.name()));
                options=values;
            }
        String q=part.toLowerCase(Locale.ROOT);
        var target=out;
        options.stream().distinct().filter(v->v.toLowerCase(Locale.ROOT).startsWith(q)||v.toLowerCase(Locale.ROOT).contains(":"+q))
            .sorted().limit(80).forEach(target::suggest);
        return out.buildFuture();
    }
    private static int run(CommandContext<CommandSourceStack> c,String action,String args) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var p=c.getSource().m_81375_();
        return runPlayer(p,action,args,msg->say(p,msg));
    }
    static int runPlayer(ServerPlayer p,String action,String args,java.util.function.Consumer<String> feedback) {
        var level=(ServerLevel)p.m_20193_();
        var db=BotDatabase.get(level.m_7654_());
        var owner=p.m_20148_();
        var a=args.trim().split("\\s+");
        try {
            switch(action) {
                case "summon" -> {
                    need(a,1,"summon NAME");
                    String name=BotDatabase.name(a[0]);
                    if(db.bot(owner,name)!=null) throw new IllegalArgumentException("Name already exists");
                    if(db.bots(owner).size()>=TwrBot.MAX_BOTS.get()) throw new IllegalArgumentException("Bot limit reached");
                    var bot=TwrBot.BOT.get().m_20615_(level);
                    if(bot==null) throw new IllegalArgumentException("Cannot create bot");
                    bot.assign(owner,name);
                    // m_20334_(DDD) is setDeltaMovement, NOT a position setter.
                    // moveTo updates position, rotation, old position and bounding box.
                    boolean positioned=false;
                    for(double[] offset:new double[][]{{1.2,0},{-1.2,0},{0,1.2},{0,-1.2},{1.2,1.2},{-1.2,-1.2}}) {
                        double x=p.m_20185_()+offset[0],y=p.m_20186_(),z=p.m_20189_()+offset[1];
                        bot.m_7678_(x,y,z,0f,0f);
                        if(!SpawnPosition.matches(bot.m_20185_(),bot.m_20186_(),bot.m_20189_(),x,y,z))
                            throw new IllegalArgumentException("Spawn position mismatch; bot not created");
                        if(level.m_46749_(bot.m_20183_()) && level.m_45756_(bot,bot.m_20191_())) {
                            positioned=true;break;
                        }
                    }
                    if(!positioned) throw new IllegalArgumentException("Spawn obstructed; move to open ground");
                    if(!level.m_7967_(bot)) throw new IllegalArgumentException("Spawn failed");
                    db.register(bot.m_20148_(),owner,name);
                    bot.remember(level);
                    LOG.info("Summoned TWR bot {} at {} in {} (entity {})",name,bot.m_20183_(),BotDatabase.dimension(level),bot.m_20148_());
                    feedback.accept("Summoned "+name+" at "+bot.m_20183_().m_123341_()+", "+bot.m_20183_().m_123342_()+", "+bot.m_20183_().m_123343_());
                }
                case "purge" -> {
                    need(a,1,"purge BOT");
                    UUID id=db.bot(owner,a[0]);
                    if(id==null)throw new IllegalArgumentException("Unknown owned bot");
                    var loaded=BotRecall.find(level.m_7654_(),id,owner);
                    db.retire(id,owner);
                    if(loaded!=null) {loaded.stop();loaded.m_142687_(net.minecraft.world.entity.Entity.RemovalReason.KILLED);}
                    feedback.accept("Removed "+a[0]+"; quota freed. Any old entity will be removed when loaded.");
                    LOG.info("Retired TWR bot {} ({}) by owner {}",a[0],id,owner);
                }
                case "recall" -> {
                    need(a,1,"recall BOT");
                    UUID id=db.bot(owner,a[0]);
                    if(id==null) throw new IllegalArgumentException("Unknown bot");
                    feedback.accept(BotRecall.request(p,id));
                }
                case "list" -> {
                    feedback.accept("Bots "+db.bots(owner).size()+"/"+TwrBot.MAX_BOTS.get());
                    db.bots(owner).forEach((id,b)->{
                        var ent=level.m_8791_(id);
                        feedback.accept(b.name()+": "+(ent instanceof LogisticsBot bot?bot.status():"unloaded or other dimension"));
                    });
                }
                case "group" -> {
                    if(a[0].equals("list")) {
                        need(a,1,"group list");
                        ItemGroups.global().list(owner).forEach((n,m)->feedback.accept("@"+n+" = "+String.join(",",m)));
                    } else if(a[0].equals("remove")) {
                        need(a,2,"group remove NAME");
                        feedback.accept(ItemGroups.global().remove(owner,a[1])?"Group removed; references no longer match":"Group not found");
                    } else if(a[0].equals("set")) {
                        if(a.length<3)throw new IllegalArgumentException("group set NAME ITEM,#TAG,...");
                        var members=BotDatabase.rules(String.join("",Arrays.copyOfRange(a,2,a.length)));
                        ItemGroups.global().put(owner,a[1],members);
                        feedback.accept("Global item group @"+ItemGroups.normalize(a[1])+" saved");
                    } else throw new IllegalArgumentException("group set|remove|list");
                }
                case "warehouse" -> {
                    String dimension=BotDatabase.dimension(level);
                    if(a[0].equals("default")){
                        if(a.length==1)feedback.accept("Default storage: "+(db.defaultTarget(owner,dimension).isBlank()?"not set":db.defaultTarget(owner,dimension)));
                        else {need(a,2,"warehouse default NAME|@GROUP");db.setDefault(owner,dimension,a[1]);feedback.accept("Default storage: "+db.defaultTarget(owner,dimension));}
                    } else if(a[0].equals("clear-default")){
                        need(a,1,"warehouse clear-default");db.clearDefault(owner,dimension);feedback.accept("Default storage cleared");
                    } else if(a[0].equals("group-set")){
                        if(a.length<3)throw new IllegalArgumentException("warehouse group-set NAME WAREHOUSE,WAREHOUSE,...");
                        db.setStorageGroup(owner,dimension,a[1],Arrays.asList(String.join("",Arrays.copyOfRange(a,2,a.length)).split(",",-1)));
                        feedback.accept("Storage group saved: @"+a[1]);
                    } else if(a[0].equals("group-remove")){
                        need(a,2,"warehouse group-remove NAME");feedback.accept(db.removeStorageGroup(owner,dimension,a[1])?"Storage group removed":"Storage group not found");
                    } else if(a[0].equals("group-list")){
                        need(a,1,"warehouse group-list");db.storageGroups(owner,dimension).forEach(g->feedback.accept("@"+g.name()+" = "+String.join(",",g.members())));
                    } else if(a[0].equals("list")) {
                        need(a,1,"warehouse list");
                        for(var w:db.warehouses(owner)) feedback.accept(w.name()+" ["+(w.input()?"INPUT":"STORAGE")+"] "+w.dimension()+" "+w.pos()+" -> "+String.join(",",w.rules()));
                    } else if(a[0].equals("remove")) {
                        need(a,2,"warehouse remove NAME"); feedback.accept(db.remove(owner,a[1])?"Removed immediately":"Not found");
                    } else {
                        boolean input=a[0].equals("input");
                        if(input) need(a,5,"warehouse input NAME X Y Z");
                        else if(!a[0].equals("set") || a.length<6) throw new IllegalArgumentException("warehouse set NAME X Y Z ITEM,#TAG,*");
                        var pos=new BlockPos(Integer.parseInt(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4]));
                        if(LogisticsBot.handler(level,p,pos)==null) throw new IllegalArgumentException("Loaded accessible chest/barrel required");
                        var rules=input?List.of("*"):BotDatabase.warehouseRules(owner,String.join("",Arrays.copyOfRange(a,5,a.length)));
                        db.put(new BotDatabase.Warehouse(owner,BotDatabase.name(a[1]),BotDatabase.dimension(level),pos,rules,input));
                        feedback.accept("Warehouse rules updated immediately: "+a[1]);
                    }
                }
                default -> {
                    int n=action.equals("gather")||action.equals("tunnel")?8:action.equals("clear")?7:action.equals("haul")?5:(action.equals("deliver") || action.equals("sort"))?2:1;
                    if(action.equals("queue")) { if(a.length<2)throw new IllegalArgumentException("queue BOT add|resume|pause|clear|list"); }
                    else need(a,n,action.equals("tunnel")?"tunnel BOT X Y Z DIRECTION LENGTH WIDTH HEIGHT":action.equals("clear")?"clear BOT X1 Y1 Z1 X2 Y2 Z2":action.equals("gather")?"gather BOT mine|wood X Y Z RADIUS BLOCK_ID_OR_TAG COUNT":action.equals("haul")?"haul BOT SOURCE TARGET ITEM COUNT":action.equals("deliver")?"deliver BOT TARGET":action.equals("sort")?"sort BOT INPUT":action+" BOT");
                    UUID id=db.bot(owner,a[0]);
                    if(id==null || !(level.m_8791_(id) instanceof LogisticsBot bot) || !owner.equals(bot.owner))
                        throw new IllegalArgumentException("Owned bot must be loaded in current dimension");
                    switch(action) {
                        case "follow" -> bot.follow();
                        case "stay" -> bot.stop();
                        case "dismiss" -> { if(!bot.empty() || !bot.tool.m_41619_()) throw new IllegalArgumentException("Recover cargo and unequip tool before dismissal"); bot.m_146870_(); }
                        case "kill" -> { bot.stop(); bot.m_142687_(net.minecraft.world.entity.Entity.RemovalReason.KILLED); }
                        case "inventory" -> BotInventory.open(bot,p);
                        case "tunnel","clear" -> {
                            var plan=excavation(action,Arrays.copyOfRange(a,1,a.length));
                            for(var pos:plan.blocks)if(level.m_151570_(pos)||!level.m_6857_().m_61937_(pos))
                                throw new IllegalArgumentException("Excavation outside world bounds");
                            bot.gather(new ExcavationWork(BotDatabase.dimension(level),plan));
                        }
                        case "equip" -> {
                            if(bot.m_20238_(p.m_20182_())>16)throw new IllegalArgumentException("Stand within four blocks");
                            var held=p.m_21205_();
                            if(!HarvestWork.isTool(held))throw new IllegalArgumentException("Hold a compatible harvesting tool");
                            if(!bot.tool.m_41619_())throw new IllegalArgumentException("Unequip existing tool first");
                            bot.tool=held.m_41620_(1);
                        }
                        case "unequip" -> {
                            if(bot.m_20238_(p.m_20182_())>16)throw new IllegalArgumentException("Stand within four blocks");
                            if(!bot.tool.m_41619_()) { bot.m_19983_(bot.tool);bot.tool=ItemStack.f_41583_; }
                        }
                        case "gather" -> {
                            boolean auto=a[2].equals("~") && a[3].equals("~") && a[4].equals("~");
                            var center=auto?bot.m_20183_():new BlockPos(Integer.parseInt(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4]));
                            if(!level.m_46749_(center) || !level.m_7966_(p,center))throw new IllegalArgumentException("Gather center unavailable");
                            bot.gather(new HarvestWork(a[1],BotDatabase.dimension(level),center,Integer.parseInt(a[5]),HarvestWork.normalizeFilter(a[6]),Integer.parseInt(a[7])));
                        }
                        case "queue" -> {
                            switch(a[1]) {
                                case "add" -> {
                                    if(a.length<4)throw new IllegalArgumentException("queue BOT add TASK ARGS");
                                    var task=new TaskQueue.Task(a[2],String.join(" ",Arrays.copyOfRange(a,3,a.length)));
                                    if(a[2].equals("tunnel")||a[2].equals("clear"))excavation(a[2],Arrays.copyOfRange(a,3,a.length));
                                    bot.queue.add(task);
                                }
                                case "resume" -> {need(a,2,"queue BOT resume");bot.resumeQueue();}
                                case "pause" -> {need(a,2,"queue BOT pause");bot.queue.pause();}
                                case "clear" -> {need(a,3,"queue BOT clear confirm");if(!a[2].equals("confirm"))throw new IllegalArgumentException("Confirm clear with queue BOT clear confirm");bot.queue.clear();}
                                case "list" -> {need(a,2,"queue BOT list");feedback.accept(bot.queue.list().toString());}
                                default -> throw new IllegalArgumentException("Unknown queue operation");
                            }
                        }
                        case "recover" -> {
                            if(bot.m_20238_(p.m_20182_())>16) throw new IllegalArgumentException("Stand within four blocks of bot");
                            bot.recoverCargo();
                        }
                        case "haul" -> {
                            var s=db.warehouse(owner,a[1]);String target=db.normalizeTarget(a[2]);
                            var dests=db.targets(owner,BotDatabase.dimension(level),target);
                            var item=ResourceLocation.m_135820_(a[3]); int count=Integer.parseInt(a[4]);
                            if(s==null || !s.dimension().equals(BotDatabase.dimension(level)) || dests.isEmpty() || item==null || !ForgeRegistries.ITEMS.containsKey(item) || count<1 || count>LogisticsBot.CARGO_SLOTS*64)
                                throw new IllegalArgumentException("Invalid warehouses, item, or count (1-1728)");
                            var stack=new ItemStack(ForgeRegistries.ITEMS.getValue(item));
                            if(dests.stream().noneMatch(w->!w.name().equals(s.name())&&w.accepts(stack)))throw new IllegalArgumentException("Destination has no storage accepting this item");
                            bot.haul(s.name(),target,item,count);
                        }
                        case "sort" -> {
                            var s=db.warehouse(owner,a[1]);
                            if(s==null || !s.input() || !s.dimension().equals(BotDatabase.dimension(level)))
                                throw new IllegalArgumentException("Register an input warehouse in this dimension first");
                            bot.sort(s.name());
                        }
                        case "deliver" -> {
                            String t=db.normalizeTarget(a[1]);if(db.targets(owner,BotDatabase.dimension(level),t).isEmpty())throw new IllegalArgumentException("Target unavailable");
                            bot.deliver(t);
                        }
                    }
                    feedback.accept(action+" accepted");
                }
            }
            return 1;
        } catch(IllegalArgumentException ex) { feedback.accept("Error: "+ex.getMessage()); return 0; }
    }
    static ExcavationPlan excavation(String action,String[] a){
        try{
            int expected=action.equals("tunnel")?7:6;
            if(a.length!=expected)throw new IllegalArgumentException("Invalid excavation arguments");
            var start=new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
            return action.equals("tunnel")?ExcavationPlan.tunnel(start,a[3],Integer.parseInt(a[4]),Integer.parseInt(a[5]),Integer.parseInt(a[6])):
                ExcavationPlan.clear(start,new BlockPos(Integer.parseInt(a[3]),Integer.parseInt(a[4]),Integer.parseInt(a[5])));
        }catch(ArithmeticException ex){throw new IllegalArgumentException("Excavation coordinate overflow");}
    }
    private static void need(String[] a,int n,String usage) {
        if(a.length!=n) throw new IllegalArgumentException("Usage: /twrnpc "+usage);
    }
    private static void say(ServerPlayer p,String msg) { p.m_213846_(Component.m_237113_("[TWRBot] "+msg)); }
}







