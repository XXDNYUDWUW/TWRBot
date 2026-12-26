package dev.twrbot;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Original compact two-pane logistics console; no Wurst assets or UI code. */
public final class LogisticsScreen extends Screen {
    private static final int BG=0xF018222A, PANEL=0xFF202D37, LINE=0xFF395361, TEXT=0xFFE1F0F0, MUTED=0xFF9DB2B9, ACCENT=0xFF69D8CD;
    private final BlockPos looked;
    private final String held;
    private boolean groupView=false,storageGroupView=false,groupDeleteConfirm=false;
    private String groupName="",groupMembers="",selectedGroup="";
    private EditBox gn,gm;private Button groupSave,groupRemove,defaultBtn,clearDefaultBtn;
    private boolean excavationView=false,clearArea=false,clearConfirm=false,gatherView=false,queueView=false,queueMode=false,wood=false,killConfirm=false;
    private boolean newBotView=false,warehouseTab=false, detailView=false, input=false, requested=false, compact=false;
    private int x,y,w,h,left,right,rw,page,ticks,rows,pendingSince;
    private String pendingBot="", selectedBot="", selectedWarehouse="", source="", target="";
    private String draftName="",draftX="",draftY="",draftZ="",draftRules="*",draftBot="",draftItem="",draftCount="64";
    private String message="Waiting for server...";
    private EditBox name,px,py,pz,rules,botName,item,count;
    private Button role,srcBtn,dstBtn,sortBtn,deliverBtn,haulBtn,followBtn,stayBtn,recoverBtn,dismissBtn,saveBtn,removeBtn;
    private Button excavateBtn,inventoryBtn,excavationStart,prev,next,summon,recallBtn,detailBtn,gatherBtn,queueToggle,queueListBtn,killBtn,workKind,workStart,equipBtn,unequipBtn,resumeBtn,pauseBtn,clearBtn;
    private String exX="",exY="",exZ="",exX2="",exY2="",exZ2="",exLength="16",exWidth="3",exHeight="2";
    private int exDirection=0;
    private static final String[] DIRECTIONS={"north","east","south","west"};
    private List<EditBox> excavationFields=List.of();
    private List<String> confirmedTasks=List.of();
    private String confirmedBot="";
    private String workX="",workY="",workZ="",workRadius="16",workFilter="minecraft:coal_ore",workCount="32";
    private String mineFilter="minecraft:coal_ore",woodFilter="#minecraft:logs";
    private boolean autoSearch=true;
    private java.nio.file.Path gatherPath;
    private GatherDraft.Values savedGather;
    private Button autoBtn;
    private EditBox wx,wy,wz,wr,wf,wc; private int queuePage;
    private final List<Button> rowButtons=new ArrayList<>();
    private MenuNetwork.Snapshot snapshot;
    public LogisticsScreen(BlockPos looked,String held) {
        super(Component.m_237113_("TWR Logistics"));
        this.looked=looked; this.held=held;
        draftItem=held; if(looked!=null) setDraftPosition(looked);
        var player=net.minecraft.client.Minecraft.m_91087_().f_91074_;
        if(player!=null){
            gatherPath=GatherDraft.path(player.m_20148_());
            try{
                var d=GatherDraft.load(gatherPath);savedGather=d;
                wood=d.wood();autoSearch=d.auto();workX=d.x();workY=d.y();workZ=d.z();workRadius=d.radius();
                mineFilter=d.mine();woodFilter=d.logs();workFilter=d.filter();workCount=d.count();
            }catch(java.io.IOException|RuntimeException ex){
                gatherPath=null;
                org.slf4j.LoggerFactory.getLogger(LogisticsScreen.class).warn("Cannot read gather preferences; original preserved",ex);
            }
        }
        if(looked!=null){setExcavationPosition(looked,false);setExcavationPosition(looked,true);}
        if(looked!=null && workX.isBlank() && workY.isBlank() && workZ.isBlank())setWorkPosition(looked);
    }
    private static Component c(String value) {
        String key=switch(value) {
            case "No summon response" -> "screen.twrbot.no_summon_response";
            case "Excavate" -> "screen.twrbot.excavate";
            case "Tunnel" -> "screen.twrbot.tunnel";
            case "Clear area" -> "screen.twrbot.clear_area";
            case "Inventory" -> "screen.twrbot.inventory";
            case "Confirm clear" -> "screen.twrbot.confirm_clear";
            case "Click again to clear pending tasks" -> "screen.twrbot.confirm_clear_hint";
            case "Start / corner A (X Y Z)" -> "screen.twrbot.excavation_start";
            case "Corner B (X Y Z)" -> "screen.twrbot.excavation_end";
            case "Length / width / height" -> "screen.twrbot.excavation_size";
            case "Looked A" -> "screen.twrbot.looked_a";
            case "Looked B" -> "screen.twrbot.looked_b";
            case "north" -> "screen.twrbot.north";
            case "east" -> "screen.twrbot.east";
            case "south" -> "screen.twrbot.south";
            case "west" -> "screen.twrbot.west";
            case "Clear max 32768 blocks" -> "screen.twrbot.clear_max";
            case "Tunnel L 1-128 / W 1,3,5 / H 2-4" -> "screen.twrbot.tunnel_limits";
            case "Stand within four blocks" -> "screen.twrbot.inventory_distance";
            case "New bot" -> "screen.twrbot.new_bot";
            case "[ New bot ]" -> "screen.twrbot.new_bot_active";
            case "Choose from the list" -> "screen.twrbot.choose_bot";
            case "Spawn near you" -> "screen.twrbot.spawn_near";
            case "Bot limit reached" -> "screen.twrbot.bot_limit";
            case "Name already exists" -> "screen.twrbot.duplicate_name";
            case "Bots" -> "screen.twrbot.label_0";
            case "[ Bots ]" -> "screen.twrbot.label_1";
            case "Warehouses" -> "screen.twrbot.label_2";
            case "[ Warehouses ]" -> "screen.twrbot.label_3";
            case "Refresh" -> "screen.twrbot.label_4";
            case "Close" -> "screen.twrbot.label_5";
            case "Summon" -> "screen.twrbot.label_6";
            case "New bot name" -> "screen.twrbot.label_7";
            case "Follow" -> "screen.twrbot.label_8";
            case "Stay" -> "screen.twrbot.label_9";
            case "Recover" -> "screen.twrbot.label_10";
            case "Dismiss" -> "screen.twrbot.label_11";
            case "Source" -> "screen.twrbot.label_12";
            case "Target" -> "screen.twrbot.label_13";
            case "Sort" -> "screen.twrbot.label_14";
            case "Deliver" -> "screen.twrbot.label_15";
            case "Haul" -> "screen.twrbot.label_16";
            case "Item ID" -> "screen.twrbot.label_17";
            case "Count" -> "screen.twrbot.label_18";
            case "Warehouse name" -> "screen.twrbot.label_19";
            case "New" -> "screen.twrbot.label_20";
            case "Looked block" -> "screen.twrbot.label_21";
            case "Input" -> "screen.twrbot.label_22";
            case "Storage" -> "screen.twrbot.label_23";
            case "Item IDs / #tags / *" -> "screen.twrbot.label_24";
            case "Held item" -> "screen.twrbot.label_25";
            case "Any (*)" -> "screen.twrbot.label_26";
            case "Save" -> "screen.twrbot.label_27";
            case "Remove" -> "screen.twrbot.label_28";
            case "Warehouse editor" -> "screen.twrbot.label_29";
            case "Input: source only" -> "screen.twrbot.label_30";
            case "Allow: IDs, #tags, or *" -> "screen.twrbot.label_31";
            case "Select a bot" -> "screen.twrbot.label_32";
            case "Summon or choose from the list" -> "screen.twrbot.label_33";
            case "Select" -> "screen.twrbot.label_34";
            case "TWR / LOGISTICS" -> "screen.twrbot.label_35";
            case "Increase screen size or reduce GUI scale." -> "screen.twrbot.label_36";
            case "Waiting for server..." -> "screen.twrbot.label_37";
            case "Connected to server" -> "screen.twrbot.label_38";
            case "Sending..." -> "screen.twrbot.label_39";
            case "Connecting" -> "screen.twrbot.label_40";
            case "Look at a chest before opening the menu" -> "screen.twrbot.label_41";
            case "Hold an item before opening the menu" -> "screen.twrbot.label_42";
            case "Enter X, Y and Z coordinates" -> "screen.twrbot.label_43";
            case "Enter item IDs, #tags or *" -> "screen.twrbot.label_44";
            case "Name: 1-32 letters, numbers, _ or -" -> "screen.twrbot.label_45";
            case "Select a loaded bot in this dimension" -> "screen.twrbot.label_46";
            case "Register a warehouse in this dimension first" -> "screen.twrbot.label_47";
            case "Edit this warehouse in its own dimension, or use New" -> "screen.twrbot.label_48";
            case "Recall" -> "screen.twrbot.recall";
            case "Status" -> "screen.twrbot.status";
            case "Back" -> "screen.twrbot.back";
            case "Cargo (read only)" -> "screen.twrbot.cargo";
            case "Cargo unavailable while unloaded" -> "screen.twrbot.cargo_unloaded";
            case "Unknown location" -> "screen.twrbot.unknown_location";
            case "Gather" -> "screen.twrbot.work_0";
            case "Mine" -> "screen.twrbot.work_1";
            case "Wood" -> "screen.twrbot.work_2";
            case "Give tool" -> "screen.twrbot.work_3";
            case "Take tool" -> "screen.twrbot.work_4";
            case "Start" -> "screen.twrbot.work_5";
            case "Queue: ON" -> "screen.twrbot.work_6";
            case "Queue: OFF" -> "screen.twrbot.work_7";
            case "Task queue" -> "screen.twrbot.work_8";
            case "Resume" -> "screen.twrbot.work_9";
            case "Pause" -> "screen.twrbot.work_10";
            case "Clear queue" -> "screen.twrbot.work_11";
            case "Kill bot" -> "screen.twrbot.work_12";
            case "Confirm kill" -> "screen.twrbot.work_13";
            case "Radius 1-512" -> "screen.twrbot.work_14";
            case "Auto search" -> "screen.twrbot.gather_auto";
            case "Fixed center" -> "screen.twrbot.gather_fixed";
            case "Search around bot at task start" -> "screen.twrbot.gather_auto_hint";
            case "Center coordinates" -> "screen.twrbot.gather_center";
            case "Enter valid gather fields" -> "screen.twrbot.gather_invalid";
            case "Trees 1-128" -> "screen.twrbot.tree_count";
            case "Count 1-128" -> "screen.twrbot.work_15";
            case "Block ID / #tag" -> "screen.twrbot.work_16";
            case "Click again to destroy bot and drop inventory" -> "screen.twrbot.work_17";
            case "Look at a block before opening menu" -> "screen.twrbot.work_18";
            case "Storage groups" -> "screen.twrbot.storage_groups";
            case "Storage group" -> "screen.twrbot.storage_group";
            case "Storage warehouse names" -> "screen.twrbot.storage_members";
            case "Add container" -> "screen.twrbot.add_container";
            case "Remove container" -> "screen.twrbot.remove_container";
            case "Set default" -> "screen.twrbot.set_default";
            case "Clear default" -> "screen.twrbot.clear_default";
            case "Delete this storage group? Click Remove again" -> "screen.twrbot.storage_delete";
            case "Current world and dimension" -> "screen.twrbot.storage_scope";
            case "Item groups" -> "screen.twrbot.group_0";
            case "Item group" -> "screen.twrbot.group_1";
            case "Global item groups" -> "screen.twrbot.group_2";
            case "Shared across worlds" -> "screen.twrbot.group_3";
            case "Group name" -> "screen.twrbot.group_4";
            case "Item IDs / #tags" -> "screen.twrbot.group_5";
            case "Add item" -> "screen.twrbot.group_6";
            case "Remove item" -> "screen.twrbot.group_7";
            case "Clear members" -> "screen.twrbot.group_8";
            case "Members" -> "screen.twrbot.group_9";
            case "Confirm remove" -> "screen.twrbot.group_confirm";
            case "Delete from all worlds? Click Remove again" -> "screen.twrbot.group_delete_warning";
            case "Remove record" -> "screen.twrbot.remove_record";
            default -> null;
        };
        return key==null?Component.m_237113_(value):Component.m_237115_(key);
    }
    private static String tr(String key,Object... values) { return Component.m_237110_("screen.twrbot."+key,values).getString(); }
    private Button button(String label,int bx,int by,int bw,Runnable action) {
        return m_142416_(Button.m_253074_(c(label),b->action.run()).m_252987_(bx,by,Math.max(12,bw),20).m_253136_());
    }
    private EditBox field(String hint,String value,int bx,int by,int bw,int max,java.util.function.Consumer<String> changed) {
        EditBox box=new EditBox(f_96547_,bx,by,Math.max(12,bw),20,c(hint));
        box.m_94199_(max); box.m_94144_(value); box.m_94151_(changed); box.m_257771_(c(hint));
        return m_142416_(box);
    }
    private void setDraftPosition(BlockPos pos) {
        draftX=Integer.toString(pos.m_123341_()); draftY=Integer.toString(pos.m_123342_()); draftZ=Integer.toString(pos.m_123343_());
    }
    private void fillPosition() {
        if(looked==null) { message="Look at a chest before opening the menu"; return; }
        setDraftPosition(looked); px.m_94144_(draftX); py.m_94144_(draftY); pz.m_94144_(draftZ);
    }
    @Override protected void m_7856_() {
        w=Math.min(560,f_96543_-16); h=Math.min(304,f_96544_-8);
        x=(f_96543_-w)/2; y=(f_96544_-h)/2;
        compact=w<300 || h<270;
        if(!requested) { requested=true; MenuNetwork.request(); }
        rebuild();
    }
    private void rebuild() {
        m_169413_(); rowButtons.clear();
        if(compact) { button("Close",x+8,y+40,74,()->m_7379_()); return; }
        left=Math.max(100,w*36/100); right=x+left+12; rw=w-left-20;
        int tabWidth=(w-16-60-12-18)/3;
        button(!warehouseTab&&!newBotView?"[ Bots ]":"Bots",x+8,y+23,tabWidth,()->changeTab(false));
        button(newBotView?"[ New bot ]":"New bot",x+12+tabWidth,y+23,tabWidth,this::openNewBot);
        button(warehouseTab?"[ Warehouses ]":"Warehouses",x+16+2*tabWidth,y+23,tabWidth+18,()->changeTab(true));
        button("Refresh",x+w-68,y+23,60,MenuNetwork::request);
        if(newBotView){buildNewBot();update();return;}
        rows=Math.max(1,(h-(warehouseTab?137:160))/23);
        for(int i=0;i<rows;i++) {
            final int row=i;
            rowButtons.add(button("",x+8,y+49+i*23,left-9,()->selectRow(row)));
        }
        int pw=(left-14)/2;
        prev=button("<",x+8,y+h-41,pw,()->{if(page>0)page--;update();});
        next=button(">",x+12+pw,y+h-41,pw,()->{page++;update();});
        if(warehouseTab) {
            button(groupView&&!storageGroupView?"Warehouses":"Item groups",x+8,y+h-87,left-9,()->{boolean next=!(groupView&&!storageGroupView);groupView=next;storageGroupView=false;page=0;newGroup();});
            button(groupView&&storageGroupView?"Warehouses":"Storage groups",x+8,y+h-64,left-9,()->{boolean next=!(groupView&&storageGroupView);groupView=storageGroupView=next;page=0;newGroup();});
            if(groupView)buildGroups();else buildWarehouse();
        } else {
            gatherBtn=button("Gather",x+8,y+h-110,left-9,()->{gatherView=true;detailView=queueView=excavationView=false;clearConfirm=false;rebuild();});
            queueToggle=button(queueMode?"Queue: ON":"Queue: OFF",x+8,y+h-87,left-9,()->{queueMode=!queueMode;update();});
            queueListBtn=button("Task queue",x+8,y+h-64,left-9,()->{queueView=true;gatherView=detailView=excavationView=false;clearConfirm=false;queuePage=0;rebuild();});
            if(excavationView)buildExcavation();else if(gatherView)buildGather();else if(queueView)buildQueue();else if(detailView)buildDetails();else buildBots();
        }
        update();
    }
    private void changeTab(boolean ware) {
        if(newBotView||ware!=warehouseTab){
            newBotView=false;warehouseTab=ware;groupView=storageGroupView=detailView=gatherView=queueView=excavationView=false;clearConfirm=false;page=0;rebuild();
        }
    }
    private void openNewBot(){
        if(newBotView)return;
        newBotView=true;warehouseTab=groupView=storageGroupView=detailView=gatherView=queueView=excavationView=false;clearConfirm=false;
        page=0;rebuild();
    }
    private boolean nameExists(String candidate){
        return snapshot!=null&&snapshot.bots().stream().anyMatch(b->b.name().equalsIgnoreCase(candidate));
    }
    private boolean canSummon(){
        return snapshot!=null&&snapshot.bots().size()<snapshot.limit()&&pendingBot.isEmpty()
            &&draftBot.matches("[A-Za-z0-9_-]{1,32}")&&!nameExists(draftBot);
    }
    private void buildNewBot(){
        int formWidth=Math.min(300,w-36), fx=x+(w-formWidth)/2;
        botName=field("New bot name",draftBot,fx,y+110,formWidth,32,v->{draftBot=v;update();});
        summon=button("Summon",fx,y+152,formWidth,()->{
            if(!validName(draftBot)||!canSummon())return;
            pendingBot=draftBot.toLowerCase(Locale.ROOT);pendingSince=ticks;perform("summon",draftBot);update();
        });
    }
    private void buildBots() {
        int third=(rw-8)/3;
        followBtn=button("Follow",right,y+76,third,()->botAction("follow"));
        stayBtn=button("Stay",right+third+4,y+76,third,()->botAction("stay"));
        recallBtn=button("Recall",right+2*(third+4),y+76,rw-2*(third+4),this::recall);
        recoverBtn=button("Recover",right,y+99,third,()->botAction("recover"));
        dismissBtn=button("Dismiss",right+third+4,y+99,third,()->botAction("dismiss"));
        detailBtn=button("Status",right+2*(third+4),y+99,rw-2*(third+4),()->{detailView=true;rebuild();});
        srcBtn=button("Source",right,y+122,rw-61,()->pickWarehouse(true));
        sortBtn=button("Sort",right+rw-57,y+122,57,()->{
            if(requireBot() && !source.isBlank()) performWork("sort",source);
        });
        dstBtn=button("Target",right,y+145,rw-61,()->pickWarehouse(false));
        deliverBtn=button("Deliver",right+rw-57,y+145,57,()->{
            if(requireBot() && !target.isBlank()) performWork("deliver",target);
        });
        item=field("Item ID",draftItem,right,y+168,rw-123,256,v->draftItem=v);
        button("...",right+rw-119,y+168,20,()->pickItem(false,false));
        count=field("Count",draftCount,right+rw-96,y+168,36,4,v->draftCount=v);
        haulBtn=button("Haul",right+rw-56,y+168,56,()->{
            if(requireBot() && !source.isBlank() && !target.isBlank() && !draftItem.isBlank() && !draftCount.isBlank())
                performWork("haul",source+" "+target+" "+draftItem+" "+draftCount);
        });
        int half=(rw-4)/2;
        excavateBtn=button("Excavate",right,y+191,half,()->{excavationView=true;gatherView=queueView=detailView=false;rebuild();});
        inventoryBtn=button("Inventory",right+half+4,y+191,half,()->botAction("inventory"));
    }
    private void recall() {
        if(bot()!=null) perform("recall",selectedBot);
    }
    private void buildDetails() {
        int half=(rw-4)/2;
        recallBtn=button("Recall",right,y+208,half,this::recall);
        killBtn=button(killConfirm?"Confirm kill":"Kill bot",right+half+4,y+208,half,()->{
            if(bot()==null)return;
            if(!killConfirm){killConfirm=true;update();message="Click again to destroy bot and drop inventory";return;}
            killConfirm=false;perform("purge",selectedBot);
        });
        inventoryBtn=button("Inventory",right,y+231,half,()->botAction("inventory"));
        button("Back",right+half+4,y+231,half,()->{detailView=false;killConfirm=false;rebuild();});
    }
    private void setWorkPosition(BlockPos p) {
        workX=Integer.toString(p.m_123341_());workY=Integer.toString(p.m_123342_());workZ=Integer.toString(p.m_123343_());
    }
    private GatherDraft.Values gatherValues() {
        return new GatherDraft.Values(wood,autoSearch,workX,workY,workZ,workRadius,mineFilter,woodFilter,workCount);
    }
    private void setWorkFilter(String value) {
        workFilter=value;if(wood)woodFilter=value;else mineFilter=value;
    }
    private void saveGather() {
        var d=gatherValues();
        if(gatherPath==null || d.equals(savedGather))return;
        try{GatherDraft.save(gatherPath,d);savedGather=d;}
        catch(java.io.IOException|RuntimeException ex){
            org.slf4j.LoggerFactory.getLogger(LogisticsScreen.class).warn("Cannot save gather preferences",ex);
            message="Cannot save gather preferences";
        }
    }
    @Override public void m_7861_(){saveGather();super.m_7861_();}
    private void buildGather() {
        int half=(rw-4)/2,third=(rw-8)/3;
        workKind=button(wood?"Wood":"Mine",right,y+76,third,()->{
            wood=!wood;workFilter=wood?woodFilter:mineFilter;wf.m_94144_(workFilter);rebuild();
        });
        autoBtn=button(autoSearch?"Auto search":"Fixed center",right+third+4,y+76,third,()->{autoSearch=!autoSearch;update();});
        button("Looked block",right+2*(third+4),y+76,rw-2*(third+4),()->{
            if(looked==null){message="Look at a block before opening menu";return;}
            autoSearch=false;setWorkPosition(looked);wx.m_94144_(workX);wy.m_94144_(workY);wz.m_94144_(workZ);update();
        });
        int coordWidth=third-12;
        wx=field("X",workX,right+12,y+108,coordWidth,12,v->workX=v);
        wy=field("Y",workY,right+third+16,y+108,coordWidth,12,v->workY=v);
        wz=field("Z",workZ,right+2*(third+4)+12,y+108,rw-2*(third+4)-12,12,v->workZ=v);
        wr=field("Radius 1-512",workRadius,right,y+140,half,3,v->workRadius=v);
        wc=field(wood?"Trees 1-128":"Count 1-128",workCount,right+half+4,y+140,half,3,v->workCount=v);
        wf=field("Block ID / #tag",workFilter,right,y+172,rw-24,256,this::setWorkFilter);
        button("...",right+rw-20,y+172,20,()->pickItem(false,true));
        equipBtn=button("Inventory",right,y+195,rw,()->botAction("inventory"));
        workStart=button("Start",right,y+218,half,()->{
            if(!requireBot())return;
            try {
                int r=Integer.parseInt(workRadius),n=Integer.parseInt(workCount);
                if(r<1||r>GatherScan.MAX_RADIUS||n<1||n>HarvestWork.MAX_COUNT||workFilter.isBlank()||workFilter.matches(".*\\s.*"))throw new IllegalArgumentException();
                if(!autoSearch){Integer.parseInt(workX);Integer.parseInt(workY);Integer.parseInt(workZ);}
            }catch(IllegalArgumentException e){message="Enter valid gather fields";return;}
            saveGather();
            performWork("gather",(wood?"wood":"mine")+" "+(autoSearch?"~ ~ ~":workX+" "+workY+" "+workZ)+" "+workRadius+" "+HarvestWork.normalizeFilter(workFilter)+" "+workCount);
        });
        button("Back",right+half+4,y+218,half,()->{saveGather();gatherView=false;rebuild();});
    }
    private void setExcavationPosition(BlockPos p,boolean second){
        String a=Integer.toString(p.m_123341_()),b=Integer.toString(p.m_123342_()),c=Integer.toString(p.m_123343_());
        if(second){exX2=a;exY2=b;exZ2=c;}else{exX=a;exY=b;exZ=c;}
    }
    private void buildExcavation(){
        int half=(rw-4)/2,third=(rw-8)/3;
        button(clearArea?"Clear area":"Tunnel",right,y+76,half,()->{clearArea=!clearArea;rebuild();});
        button(clearArea?"Looked B":DIRECTIONS[exDirection],right+half+4,y+76,half,()->{
            if(clearArea){if(looked!=null)setExcavationPosition(looked,true);}else exDirection=(exDirection+1)%4;rebuild();
        });
        var fields=new ArrayList<EditBox>();
        fields.add(field("X",exX,right,y+108,third,12,v->exX=v));
        fields.add(field("Y",exY,right+third+4,y+108,third,12,v->exY=v));
        fields.add(field("Z",exZ,right+2*(third+4),y+108,rw-2*(third+4),12,v->exZ=v));
        fields.add(field(clearArea?"X":"L",clearArea?exX2:exLength,right,y+140,third,12,v->{if(clearArea)exX2=v;else exLength=v;}));
        fields.add(field(clearArea?"Y":"W",clearArea?exY2:exWidth,right+third+4,y+140,third,12,v->{if(clearArea)exY2=v;else exWidth=v;}));
        fields.add(field(clearArea?"Z":"H",clearArea?exZ2:exHeight,right+2*(third+4),y+140,rw-2*(third+4),12,v->{if(clearArea)exZ2=v;else exHeight=v;}));
        excavationFields=List.copyOf(fields);
        button("Looked A",right,y+174,half,()->{if(looked!=null){setExcavationPosition(looked,false);rebuild();}});
        inventoryBtn=button("Inventory",right+half+4,y+174,half,()->botAction("inventory"));
        excavationStart=button("Start",right,y+205,half,()->{
            if(!requireBot())return;
            String action=clearArea?"clear":"tunnel";
            String args=exX+" "+exY+" "+exZ+" "+(clearArea?exX2+" "+exY2+" "+exZ2:DIRECTIONS[exDirection]+" "+exLength+" "+exWidth+" "+exHeight);
            try{BotCommands.excavation(action,args.split(" "));}catch(IllegalArgumentException e){message=e.getMessage();return;}
            performWork(action,args);
        });
        button("Back",right+half+4,y+205,half,()->{excavationView=false;rebuild();});
    }
    private void buildQueue() {
        int half=(rw-4)/2;
        button("<",right,y+145,half,()->{queuePage=Math.max(0,queuePage-1);});
        button(">",right+half+4,y+145,half,()->{var b=bot();if(b!=null && (queuePage+1)*4<b.tasks().size())queuePage++;});
        resumeBtn=button("Resume",right,y+168,half,()->perform("queue",selectedBot+" resume"));
        pauseBtn=button("Pause",right+half+4,y+168,half,()->perform("queue",selectedBot+" pause"));
        clearBtn=button("Clear queue",right,y+191,half,()->{
            var b=bot();if(b==null||b.tasks().isEmpty())return;
            if(!clearConfirm||!confirmedBot.equals(selectedBot)||!confirmedTasks.equals(b.tasks())){
                confirmedBot=selectedBot;confirmedTasks=List.copyOf(b.tasks());clearConfirm=true;
                message="Click again to clear pending tasks";update();return;
            }
            clearConfirm=false;perform("queue",selectedBot+" clear confirm");update();
        });
        button("Back",right+half+4,y+191,half,()->{queueView=false;clearConfirm=false;rebuild();});
    }
    private void performWork(String action,String args) {
        if(queueMode)perform("queue",selectedBot+" add "+action+" "+args);
        else perform(action,selectedBot+" "+args);
    }
    private void pickItem(boolean rule,boolean block) {
        String value=block?workFilter:rule?draftRules:draftItem;
        int comma=rule?value.lastIndexOf(','):-1;
        String initial=value.substring(comma+1).strip();
        if(initial.equals("*"))initial="";
        String prefix=comma<0?"":value.substring(0,comma+1);
        var choices=new ArrayList<>(RegistryPickerScreen.catalog(block,rule||block));
        if(rule && !block && snapshot!=null)for(var g:snapshot.groups())
            choices.add(new RegistryPickerScreen.Choice("@"+g.name(),c("Item group").getString()+" ("+g.members().size()+")",net.minecraft.world.item.ItemStack.f_41583_));
        f_96541_.m_91152_(new RegistryPickerScreen(this,block?"Block selector":"Item selector",initial,choices,id->{
            if(block){setWorkFilter(id);saveGather();}else if(rule)draftRules=prefix+id;else draftItem=id;
        }));
    }
    private List<RegistryPickerScreen.Choice> storageChoices(boolean includeInputs,boolean includeGroups){
        if(snapshot==null)return List.of();
        var choices=new ArrayList<RegistryPickerScreen.Choice>();
        var icon=new net.minecraft.world.item.ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("minecraft","chest")));
        for(var v:snapshot.warehouses())if(v.dimension().equals(snapshot.dimension())&&(includeInputs||!v.input()))
            choices.add(new RegistryPickerScreen.Choice(v.name(),(v.input()?"INPUT ":"STORAGE ")+v.pos().m_123341_()+", "+v.pos().m_123342_()+", "+v.pos().m_123343_(),icon));
        if(includeGroups)for(var g:snapshot.storageGroups())choices.add(new RegistryPickerScreen.Choice("@"+g.name(),c("Storage group").getString()+" ("+g.members().size()+")",icon));
        return choices;
    }
    private void pickWarehouse(boolean from) {
        if(snapshot==null)return;
        var options=storageChoices(from,!from);
        if(options.isEmpty()){message="Register a warehouse in this dimension first";return;}
        f_96541_.m_91152_(new RegistryPickerScreen(this,"Warehouse selector","",options,id->{if(from)source=id;else target=id;}));
    }
    private List<MenuNetwork.GroupRow> groupRows(){return snapshot==null?List.of():storageGroupView?snapshot.storageGroups():snapshot.groups();}
    private MenuNetwork.GroupRow group(String name) {
        return groupRows().stream().filter(g->g.name().equals(name)).findFirst().orElse(null);
    }
    private void newGroup() {
        selectedGroup="";groupName="";groupMembers="";groupDeleteConfirm=false;rebuild();
    }
    private void addGroupMember() {
        var options=storageGroupView?storageChoices(false,false):RegistryPickerScreen.catalog(false,true).stream().filter(v->!v.id().equals("*")).toList();
        f_96541_.m_91152_(new RegistryPickerScreen(this,"Item selector","",options,id->{
            var list=new LinkedHashSet<>(Arrays.asList(groupMembers.split(",")));
            list.remove("");list.add(id);
            String joined=String.join(",",list);
            if(joined.length()<=(storageGroupView?2200:1800))groupMembers=joined;else message="Group member limit reached";
        }));
    }
    private void removeGroupMember() {
        var options=Arrays.stream(groupMembers.split(",")).filter(v->!v.isBlank()).map(v->new RegistryPickerScreen.Choice(v,v,net.minecraft.world.item.ItemStack.f_41583_)).toList();
        if(options.isEmpty())return;
        f_96541_.m_91152_(new RegistryPickerScreen(this,"Item selector","",options,id->{
            groupMembers=String.join(",",Arrays.stream(groupMembers.split(",")).filter(v->!v.equals(id)).toList());
        }));
    }
    private void buildGroups() {
        int half=(rw-4)/2;
        gn=field("Group name",groupName,right,y+76,rw-49,32,v->groupName=v);
        button("New",right+rw-45,y+76,45,this::newGroup);
        gm=field(storageGroupView?"Storage warehouse names":"Item IDs / #tags",groupMembers,right,y+111,rw,storageGroupView?2200:1800,v->groupMembers=v);
        button(storageGroupView?"Add container":"Add item",right,y+134,half,this::addGroupMember);
        button(storageGroupView?"Remove container":"Remove item",right+half+4,y+134,half,this::removeGroupMember);
        if(storageGroupView)defaultBtn=button("Set default",right,y+157,half,()->{if(group(selectedGroup)!=null)perform("warehouse","default @"+selectedGroup);});
        else button("Held item",right,y+157,half,()->{
            if(held.isBlank()){message="Hold an item before opening the menu";return;}
            var set=new LinkedHashSet<>(Arrays.asList(groupMembers.split(",")));set.remove("");set.add(held);gm.m_94144_(String.join(",",set));
        });
        button("Clear members",right+half+4,y+157,half,()->gm.m_94144_(""));
        groupSave=button("Save",right,y+190,half,()->{
            if(!validName(groupName)||groupMembers.isBlank())return;
            if(storageGroupView)perform("warehouse","group-set "+groupName+" "+groupMembers);else perform("group","set "+groupName+" "+groupMembers);selectedGroup=groupName.toLowerCase(Locale.ROOT);
        });
        groupRemove=button("Remove",right+half+4,y+190,half,()->{
            if(group(selectedGroup)!=null){
                if(!groupDeleteConfirm){groupDeleteConfirm=true;message=storageGroupView?"Delete this storage group? Click Remove again":"Delete from all worlds? Click Remove again";update();return;}
                if(storageGroupView)perform("warehouse","group-remove "+selectedGroup);else perform("group","remove "+selectedGroup);newGroup();
            }
        });
    }
    private void buildWarehouse() {
        int third=(rw-8)/3, half=(rw-4)/2;
        name=field("Warehouse name",draftName,right,y+65,rw-49,32,v->draftName=v);
        button("New",right+rw-45,y+65,45,()->newWarehouse());
        px=field("X",draftX,right,y+88,third,12,v->draftX=v);
        py=field("Y",draftY,right+third+4,y+88,third,12,v->draftY=v);
        pz=field("Z",draftZ,right+2*(third+4),y+88,rw-2*(third+4),12,v->draftZ=v);
        button("Looked block",right,y+111,half,this::fillPosition);
        role=button(input?"Input":"Storage",right+half+4,y+111,half,()->{
            input=!input; update();
        });
        rules=field("Item IDs / #tags / *",draftRules,right,y+144,rw-24,1800,v->draftRules=v);
        button("...",right+rw-20,y+144,20,()->pickItem(true,false));
        button("Held item",right,y+167,half,()->{
            if(held.isBlank()) { message="Hold an item before opening the menu"; return; }
            rules.m_94144_(draftRules.isBlank() || draftRules.equals("*")?held:draftRules+","+held);
        });
        button("Any (*)",right+half+4,y+167,half,()->rules.m_94144_("*"));
        saveBtn=button("Save",right,y+190,half,()->{
            if(!validName(draftName)) return;
            if(draftX.isBlank() || draftY.isBlank() || draftZ.isBlank()) { message="Enter X, Y and Z coordinates"; return; }
            var old=warehouse(selectedWarehouse);
            if(old!=null && old.name().equalsIgnoreCase(draftName) && snapshot!=null && !old.dimension().equals(snapshot.dimension())) {
                message="Edit this warehouse in its own dimension, or use New"; return;
            }
            if(!input && draftRules.isBlank()) { message="Enter item IDs, #tags or *"; return; }
            perform("warehouse",(input?"input ":"set ")+draftName+" "+draftX+" "+draftY+" "+draftZ+(input?"":" "+draftRules));
            selectedWarehouse=draftName.toLowerCase(Locale.ROOT);
        });
        removeBtn=button("Remove",right+half+4,y+190,half,()->{
            if(!selectedWarehouse.isBlank()) { perform("warehouse","remove "+selectedWarehouse); newWarehouse(); }
        });
        defaultBtn=button("Set default",right,y+213,half,()->{if(warehouse(selectedWarehouse)!=null)perform("warehouse","default "+selectedWarehouse);});
        clearDefaultBtn=button("Clear default",right+half+4,y+213,half,()->perform("warehouse","clear-default"));
    }
    private void newWarehouse() {
        selectedWarehouse=""; draftName=""; draftRules="*"; input=false;
        draftX=draftY=draftZ=""; if(looked!=null)setDraftPosition(looked);
        rebuild();
    }
    private MenuNetwork.WarehouseRow warehouse(String n) {
        if(snapshot==null) return null;
        return snapshot.warehouses().stream().filter(v->v.name().equals(n)).findFirst().orElse(null);
    }
    private MenuNetwork.BotRow bot() {
        if(snapshot==null)return null;
        return snapshot.bots().stream().filter(v->v.name().equals(selectedBot)).findFirst().orElse(null);
    }
    private void selectRow(int index) {
        if(snapshot==null)return;
        int i=page*rows+index;
        if(warehouseTab && groupView && i<groupRows().size()) {
            var g=groupRows().get(i);selectedGroup=g.name();groupName=g.name();groupMembers=String.join(",",g.members());groupDeleteConfirm=false;rebuild();
        } else if(warehouseTab && !groupView && i<snapshot.warehouses().size()) {
            var r=snapshot.warehouses().get(i);selectedWarehouse=r.name();draftName=r.name();input=r.input();
            draftRules=r.rules();setDraftPosition(r.pos());rebuild();
        } else if(!warehouseTab && i<snapshot.bots().size()) { selectedBot=snapshot.bots().get(i).name();killConfirm=false;clearConfirm=false;queuePage=0;update(); }
    }
    private boolean validName(String value) {
        if(!value.matches("[A-Za-z0-9_-]{1,32}")) { message="Name: 1-32 letters, numbers, _ or -";return false; }
        return true;
    }
    private boolean requireBot() {
        var b=bot();
        if(b==null || !b.local()) { message="Select a loaded bot in this dimension";return false; } return true;
    }
    private void botAction(String action) { if(requireBot())perform(action,selectedBot); }
    private void perform(String action,String args) {
        message="Sending..."; MenuNetwork.latestMessage=""; MenuNetwork.action(action,args);
    }
    private void cycle(boolean from) {
        if(snapshot==null)return;
        var list=snapshot.warehouses().stream().filter(v->v.dimension().equals(snapshot.dimension())).map(MenuNetwork.WarehouseRow::name).toList();
        if(list.isEmpty()) { message="Register a warehouse in this dimension first";return; }
        int i=list.indexOf(from?source:target);
        String value=list.get((i+1)%list.size());
        if(from)source=value;else target=value;update();
    }
    private void update() {
        if(compact)return;
        if(newBotView){summon.f_93623_=canSummon();return;}
        if(!warehouseTab && snapshot!=null && bot()==null && !snapshot.bots().isEmpty()) selectedBot=snapshot.bots().get(0).name();
        int size=snapshot==null?0:(warehouseTab?(groupView?groupRows().size():snapshot.warehouses().size()):snapshot.bots().size());
        int maxPage=Math.max(0,(size-1)/rows); page=Math.min(page,maxPage);
        for(int i=0;i<rowButtons.size();i++) {
            Button button=rowButtons.get(i);int index=page*rows+i;
            button.f_93624_=index<size;button.f_93623_=index<size;
            if(index<size) {
                String n=warehouseTab?(groupView?groupRows().get(index).name():snapshot.warehouses().get(index).name()):snapshot.bots().get(index).name();
                String prefix=n.equals(warehouseTab?(groupView?selectedGroup:selectedWarehouse):selectedBot)?"> ":"";
                if(warehouseTab && !groupView && snapshot.warehouses().get(index).input())prefix+="I ";
                if(warehouseTab && groupView)prefix+="@";
                if(warehouseTab&&snapshot.defaultStorage().equals(groupView?"@"+n:n)&&(!groupView||storageGroupView))prefix+="* ";
                button.m_93666_(c(f_96547_.m_92834_(prefix+n,left-18)));
            }
        }
        prev.f_93623_=page>0;next.f_93623_=page<maxPage;
        if(warehouseTab) {
            if(groupView) {
                groupSave.f_93623_=snapshot!=null;groupRemove.f_93623_=group(selectedGroup)!=null;
                groupRemove.m_93666_(c(groupDeleteConfirm?"Confirm remove":"Remove"));
                if(storageGroupView)defaultBtn.f_93623_=group(selectedGroup)!=null;
            } else {
                role.m_93666_(c(input?"Input":"Storage"));rules.f_93623_=!input;rules.m_94190_(!input);
                saveBtn.f_93623_=snapshot!=null;removeBtn.f_93623_=warehouse(selectedWarehouse)!=null;
                var selected=warehouse(selectedWarehouse);defaultBtn.f_93623_=snapshot!=null&&selected!=null&&!selected.input()&&selected.dimension().equals(snapshot.dimension());
                clearDefaultBtn.f_93623_=snapshot!=null&&!snapshot.defaultStorage().isBlank();
            }
            return;
        }
        var b=bot();boolean local=b!=null && b.local();
        boolean recallAvailable=b!=null && snapshot!=null && b.dimension().equals(snapshot.dimension()) && (b.loaded()||b.pos()!=null);
        queueToggle.m_93666_(c(queueMode?"Queue: ON":"Queue: OFF"));
        gatherBtn.f_93623_=queueListBtn.f_93623_=b!=null;
        if(excavationView){
            excavationStart.f_93623_=local;inventoryBtn.f_93623_=local;
        }else if(gatherView) {
            workKind.m_93666_(c(wood?"Wood":"Mine"));autoBtn.m_93666_(c(autoSearch?"Auto search":"Fixed center"));
            for(EditBox box:List.of(wx,wy,wz)){box.f_93623_=!autoSearch;box.m_94190_(!autoSearch);}
            workStart.f_93623_=equipBtn.f_93623_=local;
        } else if(queueView) {
            if(b!=null)queuePage=Math.min(queuePage,Math.max(0,(b.tasks().size()-1)/4));
            if(b==null||!confirmedBot.equals(selectedBot)||!confirmedTasks.equals(b.tasks()))clearConfirm=false;
            resumeBtn.f_93623_=pauseBtn.f_93623_=local;
            clearBtn.f_93623_=local&&!b.tasks().isEmpty();
            clearBtn.m_93666_(c(clearConfirm?"Confirm clear":"Clear queue"));
        } else if(detailView) {
            recallBtn.f_93623_=recallAvailable;killBtn.f_93623_=b!=null;inventoryBtn.f_93623_=local;
            killBtn.m_93666_(c(killConfirm?"Confirm kill":b!=null && !b.local()?"Remove record":"Kill bot"));
        } else {
            followBtn.f_93623_=stayBtn.f_93623_=recoverBtn.f_93623_=dismissBtn.f_93623_=local;
            recallBtn.f_93623_=recallAvailable;detailBtn.f_93623_=b!=null;excavateBtn.f_93623_=b!=null;inventoryBtn.f_93623_=local;
            var sourceRow=warehouse(source);var targetRow=warehouse(target);
            boolean sourceOk=sourceRow!=null && sourceRow.dimension().equals(snapshot.dimension());
            boolean targetOk=snapshot!=null&&(target.startsWith("@")?snapshot.storageGroups().stream().anyMatch(g->("@"+g.name()).equals(target)):targetRow!=null&&!targetRow.input()&&targetRow.dimension().equals(snapshot.dimension()));
            srcBtn.m_93666_(c(f_96547_.m_92834_(tr("from",sourceOk?source:c("Select").getString()),rw-70)));
            dstBtn.m_93666_(c(f_96547_.m_92834_(tr("to",targetOk?target:c("Select").getString()),rw-70)));
            sortBtn.f_93623_=local && sourceOk && sourceRow.input();
            deliverBtn.f_93623_=local && targetOk;
            haulBtn.f_93623_=local && sourceOk && targetOk && !source.equals(target);
        }
    }
    @Override public void m_86600_() {
        super.m_86600_();
        if(++ticks%40==0){MenuNetwork.request();if(gatherView)saveGather();}
        if(!pendingBot.isEmpty()&&ticks-pendingSince>200){
            pendingBot="";message="No summon response";update();
        }
        if(!compact) {
            if(newBotView){botName.m_94120_();}
            else if(warehouseTab && groupView) {gn.m_94120_();gm.m_94120_();}
            else if(warehouseTab) { name.m_94120_(); px.m_94120_(); py.m_94120_(); pz.m_94120_(); rules.m_94120_(); }
            else if(excavationView){for(EditBox box:excavationFields)box.m_94120_();}
            else if(gatherView) {wx.m_94120_();wy.m_94120_();wz.m_94120_();wr.m_94120_();wf.m_94120_();wc.m_94120_();}
            else if(!detailView && !queueView) { item.m_94120_(); count.m_94120_(); }
        }
        if(MenuNetwork.latest!=snapshot) {
            snapshot=MenuNetwork.latest;
            if(!pendingBot.isEmpty()&&snapshot!=null){
                if(nameExists(pendingBot)){
                    selectedBot=pendingBot;
                    if(draftBot.equalsIgnoreCase(pendingBot)){
                        draftBot="";if(newBotView&&!compact)botName.m_94144_("");
                    }
                    pendingBot="";
                }else if(!snapshot.message().isBlank())pendingBot="";
            }
            if(!MenuNetwork.latestMessage.isBlank())message=MenuNetwork.latestMessage;
            else if(message.equals("Waiting for server..."))message="Connected to server";
            update();
        }
    }
    @Override public boolean m_7043_() { return false; }
    @Override public boolean m_7933_(int key,int scan,int modifiers) {
        if(key==GLFW.GLFW_KEY_TAB && !compact) {
            if(warehouseTab && groupView && gm.m_93696_()){addGroupMember();return true;}
            if(warehouseTab && !groupView && rules.m_93696_()){pickItem(true,false);return true;}
            if(gatherView && wf.m_93696_()){pickItem(false,true);return true;}
            if(!newBotView && !warehouseTab && !detailView && !gatherView && !queueView && !excavationView && item.m_93696_()){pickItem(false,false);return true;}
        }
        if(MenuKeys.OPEN.m_90832_(key,scan)) { m_7379_(); return true; }
        return super.m_7933_(key,scan,modifiers);
    }
    private void label(GuiGraphics g,String text,int xx,int yy,int color,int available) {
        g.m_280056_(f_96547_,f_96547_.m_92834_(c(text).getString(),Math.max(1,available)),xx,yy,color,false);
    }
    private void drawDetails(GuiGraphics g,MenuNetwork.BotRow b,int mx,int my) {
        if(b==null)return;
        String hp=b.loaded()?String.format(Locale.ROOT,"%.1f / %.1f",b.health(),b.maxHealth()):"-";
        label(g,tr("health",hp),right,y+80,TEXT,rw);
        label(g,b.dimension().isBlank()?c("Unknown location").getString():b.dimension(),right,y+93,MUTED,rw);
        if(b.pos()!=null) {
            var p=b.pos();
            label(g,tr(b.loaded()?"position":"last_position",p.m_123341_(),p.m_123342_(),p.m_123343_()),right,y+106,TEXT,rw);
        } else label(g,"Unknown location",right,y+106,MUTED,rw);
        label(g,"Cargo (read only)",right,y+122,ACCENT,rw);
        if(!b.loaded()) { label(g,"Cargo unavailable while unloaded",right,y+140,MUTED,rw);return; }
        int cell=18;
        for(int i=0;i<LogisticsBot.CARGO_SLOTS;i++) {
            int sx=right+(i%9)*cell,sy=y+136+(i/9)*cell;
            g.m_280509_(sx,sy,sx+17,sy+17,LINE);
            g.m_280509_(sx+1,sy+1,sx+16,sy+16,0xFF10191F);
            if(i>=b.cargo().size())continue;
            var slot=b.cargo().get(i);
            if(slot.count()==0 || slot.itemId().isBlank())continue;
            var id=net.minecraft.resources.ResourceLocation.m_135820_(slot.itemId());
            var item=id==null?null:net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(id);
            if(item==null)continue;
            var stack=new net.minecraft.world.item.ItemStack(item,slot.count());
            g.m_280480_(stack,sx+1,sy+1);
            g.m_280370_(f_96547_,stack,sx+1,sy+1);
            if(mx>=sx && mx<sx+18 && my>=sy && my<sy+18)
                g.m_280557_(f_96547_,c(slot.itemId()+" x"+slot.count()),mx,my);
        }
    }
    @Override public void m_88315_(GuiGraphics g,int mouseX,int mouseY,float partial) {
        g.m_280509_(0,0,f_96543_,f_96544_,0x88081118);
        g.m_280509_(x,y,x+w,y+h,BG);
        g.m_280509_(x,y,x+w,y+2,ACCENT);
        label(g,"TWR / LOGISTICS",x+8,y+9,ACCENT,w-16);
        if(compact) {
            label(g,"Increase screen size or reduce GUI scale.",x+8,y+25,TEXT,w-16);
            super.m_88315_(g,mouseX,mouseY,partial);return;
        }
        if(newBotView){
            g.m_280509_(x+5,y+46,x+w-5,y+h-18,PANEL);
            int formWidth=Math.min(300,w-36),fx=x+(w-formWidth)/2;
            label(g,"New bot",fx,y+63,ACCENT,formWidth);
            label(g,"Spawn near you",fx,y+78,MUTED,formWidth);
            label(g,"New bot name",fx,y+99,TEXT,formWidth);
            String hint=snapshot!=null&&snapshot.bots().size()>=snapshot.limit()?"Bot limit reached":
                nameExists(draftBot)?"Name already exists":"Name: 1-32 letters, numbers, _ or -";
            label(g,hint,fx,y+135,MUTED,formWidth);
        }else{
        g.m_280509_(x+5,y+46,x+left+3,y+h-18,PANEL);
        g.m_280509_(x+left+7,y+46,x+w-5,y+h-18,PANEL);
        if(warehouseTab && groupView) {
            label(g,storageGroupView?"Storage groups":"Global item groups",right,y+50,ACCENT,rw);
            label(g,storageGroupView?"Current world and dimension":"Shared across worlds",right,y+63,MUTED,rw);
            label(g,c("Members").getString()+": "+Arrays.stream(groupMembers.split(",")).filter(v->!v.isBlank()).count(),right,y+99,MUTED,rw);
        } else if(warehouseTab) {
            label(g, snapshot==null?"Warehouse editor":tr("default_storage",snapshot.defaultStorage().isBlank()?"-":snapshot.defaultStorage()),right,y+50,ACCENT,rw);
            label(g,input?"Input: source only":"Allow: IDs, #tags, or *",right,y+133,MUTED,rw);
        } else {
            var b=bot();
            label(g,b==null?"Select a bot":b.name(),right,y+50,ACCENT,rw);
            if(!gatherView)label(g,b==null?"Choose from the list":b.status(),right,y+63,MUTED,rw);
            if(excavationView){
                label(g,"Start / corner A (X Y Z)",right,y+98,MUTED,rw);
                label(g,clearArea?"Corner B (X Y Z)":"Length / width / height",right,y+130,MUTED,rw);
                label(g,clearArea?"Clear max 32768 blocks":"Tunnel L 1-128 / W 1,3,5 / H 2-4",right,y+162,MUTED,rw);
            }else if(gatherView){
                if(h>=285&&snapshot!=null)label(g,tr("default_storage",snapshot.defaultStorage().isBlank()?"-":snapshot.defaultStorage()),right,y+243,MUTED,rw);
                label(g,b==null?"Select a bot":"Tool: "+(b.tool().isBlank()?"-":b.tool())+" | "+b.status(),right,y+63,MUTED,rw);
                int third=(rw-8)/3,half=(rw-4)/2;
                label(g,autoSearch?"Search around bot at task start":"Center coordinates",right,y+98,ACCENT,rw);
                label(g,"X",right,y+114,MUTED,12);label(g,"Y",right+third+4,y+114,MUTED,12);label(g,"Z",right+2*(third+4),y+114,MUTED,12);
                label(g,"Radius 1-512",right,y+130,MUTED,half);label(g,wood?"Trees 1-128":"Count 1-128",right+half+4,y+130,MUTED,half);
                label(g,"Block ID / #tag",right,y+162,MUTED,rw);
            }
            else if(queueView && b!=null) {
                label(g,"Queue "+b.tasks().size()+(b.queuePaused()?" paused":" running"),right,y+78,ACCENT,rw);
                for(int i=0;i<4 && queuePage*4+i<b.tasks().size();i++)
                    label(g,(queuePage*4+i+1)+". "+b.tasks().get(queuePage*4+i),right,y+92+i*12,TEXT,rw);
            }
            else if(detailView) {drawDetails(g,b,mouseX,mouseY);if(b!=null)label(g,"Tool: "+(b.tool().isBlank()?"-":b.tool()),right,y+192,MUTED,rw);}
        }
        }
        String summary=snapshot==null?"Connecting":warehouseTab?(groupView?c(storageGroupView?"Storage groups":"Item groups").getString()+" "+groupRows().size():tr("warehouses",snapshot.totalWarehouses())):tr("bots",snapshot.bots().size(),snapshot.limit());
        label(g,summary,x+w-148,y+9,TEXT,140);
        g.m_280509_(x+8,y+h-17,x+w-8,y+h-16,LINE);
        label(g,message,x+8,y+h-12,TEXT,w-16);
        if(mouseY>=y+h-16 && mouseY<=y+h && mouseX>=x && mouseX<=x+w && f_96547_.m_92895_(message)>w-16)
            g.m_280557_(f_96547_,c(message),mouseX,mouseY);
        super.m_88315_(g,mouseX,mouseY,partial);
    }
}




