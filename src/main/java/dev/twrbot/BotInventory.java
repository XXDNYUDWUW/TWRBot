package dev.twrbot;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Vanilla container protocol, server owns every stack. 27 cargo + 1 dedicated tool slot. */
final class BotInventory implements Container {
    static final int TOOL=LogisticsBot.CARGO_SLOTS, SIZE=36;
    private final LogisticsBot bot;
    BotInventory(LogisticsBot bot){this.bot=bot;}
    static void open(LogisticsBot bot,ServerPlayer p){
        var inv=new BotInventory(bot);
        if(!inv.m_6542_(p))throw new IllegalArgumentException("Stand within four blocks of your bot");
        bot.m_21573_().m_26573_();
        p.m_5893_(new SimpleMenuProvider((id,playerInv,player)->new Menu(id,playerInv,inv),
            Component.m_237110_("screen.twrbot.bot_inventory",bot.botName)));
    }
    static boolean opened(LogisticsBot bot,ServerPlayer p){
        return p!=null&&p.f_36096_ instanceof Menu menu&&menu.inv.bot==bot&&menu.inv.m_6542_(p);
    }
    public int m_6643_(){return SIZE;}
    public boolean m_7983_(){return bot.empty()&&bot.tool.m_41619_();}
    public ItemStack m_8020_(int i){return i>=0&&i<TOOL?bot.cargo.getStackInSlot(i):i==TOOL?bot.tool:ItemStack.f_41583_;}
    public ItemStack m_7407_(int i,int n){
        if(n<=0)return ItemStack.f_41583_;
        if(i>=0&&i<TOOL)return bot.cargo.extractItem(i,n,false);
        if(i==TOOL){var taken=bot.tool.m_41620_(n);if(bot.tool.m_41619_())bot.tool=ItemStack.f_41583_;return taken;}
        return ItemStack.f_41583_;
    }
    public ItemStack m_8016_(int i){var s=m_8020_(i);m_6836_(i,ItemStack.f_41583_);return s;}
    public void m_6836_(int i,ItemStack s){
        if(i>=0&&i<TOOL)bot.cargo.setStackInSlot(i,s);
        else if(i==TOOL&&(s.m_41619_()||HarvestWork.isTool(s)&&s.m_41613_()==1))bot.tool=s;
    }
    public void m_6596_(){}
    public boolean m_6542_(Player p){
        return bot.m_6084_()&&bot.owner!=null&&bot.owner.equals(p.m_20148_())&&bot.m_20193_()==p.m_20193_()&&bot.m_20238_(p.m_20182_())<=16;
    }
    public boolean m_7013_(int i,ItemStack s){return i>=0&&i<TOOL||i==TOOL&&HarvestWork.isTool(s);}
    public void m_6211_(){for(int i=0;i<=TOOL;i++)m_6836_(i,ItemStack.f_41583_);}
    /** Same vanilla 4x9 layout on both ends. Server slots enforce restricted bottom row. */
    static final class Menu extends ChestMenu {
        final BotInventory inv;
        Menu(int id,Inventory player,BotInventory inv){
            super(MenuType.f_39960_,id,player,inv,4);this.inv=inv;
            for(int i=TOOL;i<SIZE;i++){
                final int slot=i;var old=f_38839_.get(i);
                var restricted=new Slot(inv,i,old.f_40220_,old.f_40221_){
                    @Override public boolean m_5857_(ItemStack s){return slot==TOOL&&HarvestWork.isTool(s);}
                    @Override public boolean m_8010_(Player p){return slot==TOOL&&inv.m_6542_(p);}
                    @Override public int m_6641_(){return slot==TOOL?1:0;}
                    @Override public int m_5866_(ItemStack s){return m_6641_();}
                };
                restricted.f_40219_=i;f_38839_.set(i,restricted);
            }
        }
        @Override public boolean m_6875_(Player p){return inv.m_6542_(p);}
    }
}
