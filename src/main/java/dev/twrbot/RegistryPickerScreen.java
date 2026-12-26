package dev.twrbot;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

/** Searchable, visual dropdown-style picker with Minecraft registry IDs, tags and icons. */
final class RegistryPickerScreen extends Screen {
    record Choice(String id,String title,ItemStack icon) {}
    private final Screen parent;
    private final String initial;
    private final List<Choice> all;
    private final Consumer<String> choose;
    private List<Choice> matches=List.of();
    private List<Button> buttons=new ArrayList<>();
    private EditBox search;
    private int x,y,w,h,rows,page,selection;
    RegistryPickerScreen(Screen parent,String title,String initial,List<Choice> all,Consumer<String> choose) {
        super(Component.m_237115_(switch(title){case "Item selector"->"screen.twrbot.picker_item";case "Block selector"->"screen.twrbot.picker_block";default->"screen.twrbot.picker_warehouse";}));this.parent=parent;this.initial=initial;this.all=all;this.choose=choose;
    }
    static List<Choice> catalog(boolean blocks,boolean tags) {
        List<Choice> list=new ArrayList<>();
        if(blocks) {
            for(var id:ForgeRegistries.BLOCKS.getKeys()) {
                var value=ForgeRegistries.BLOCKS.getValue(id);if(value==null)continue;
                var icon=new ItemStack(value.m_5456_());
                list.add(new Choice(id.toString(),icon.m_41619_()?id.toString():icon.m_41786_().getString(),icon));
            }
            var manager=ForgeRegistries.BLOCKS.tags();
            if(tags && manager!=null)manager.getTagNames().forEach(k->list.add(new Choice("#"+k.f_203868_(),"Block tag",ItemStack.f_41583_)));
        } else {
            for(var id:ForgeRegistries.ITEMS.getKeys()) {
                var value=ForgeRegistries.ITEMS.getValue(id);if(value==null)continue;
                var icon=new ItemStack(value);if(icon.m_41619_())continue;
                list.add(new Choice(id.toString(),icon.m_41786_().getString(),icon));
            }
            var manager=ForgeRegistries.ITEMS.tags();
            if(tags && manager!=null)manager.getTagNames().forEach(k->list.add(new Choice("#"+k.f_203868_(),"Item tag",ItemStack.f_41583_)));
            if(tags)list.add(new Choice("*","Any item",ItemStack.f_41583_));
        }
        list.sort(Comparator.comparing(Choice::id));
        return List.copyOf(list);
    }
    static List<Choice> find(List<Choice> choices,String raw) {
        String q=raw.strip().toLowerCase(Locale.ROOT);
        return choices.stream().filter(c->c.id.toLowerCase(Locale.ROOT).contains(q)||c.title.toLowerCase(Locale.ROOT).contains(q))
            .sorted(Comparator.comparingInt((Choice c)->c.id.equalsIgnoreCase(q)?0:c.id.toLowerCase(Locale.ROOT).startsWith(q)?1:2).thenComparing(Choice::id))
            .toList();
    }
    private Button b(String text,int bx,int by,int bw,Runnable action) {
        return m_142416_(Button.m_253074_(Component.m_237113_(text),b->action.run()).m_252987_(bx,by,bw,20).m_253136_());
    }
    @Override protected void m_7856_() {
        w=Math.min(400,f_96543_-20);h=Math.min(270,f_96544_-12);x=(f_96543_-w)/2;y=(f_96544_-h)/2;
        rows=Math.max(1,(h-77)/25);buttons.clear();
        search=new EditBox(f_96547_,x+8,y+23,w-16,20,Component.m_237115_("screen.twrbot.picker_search"));
        search.m_94199_(256);search.m_94144_(initial);search.m_257771_(Component.m_237115_("screen.twrbot.picker_search"));search.m_94151_(v->filter(v));
        m_142416_(search);
        for(int i=0;i<rows;i++) {final int index=i;buttons.add(b("",x+8,y+47+i*25,w-16,()->pick(page*rows+index)));}
        b("<",x+8,y+h-25,48,()->{if(page>0)page--;selection=page*rows;refresh();});
        b(">",x+60,y+h-25,48,()->{if((page+1)*rows<matches.size())page++;selection=page*rows;refresh();});
        b(Component.m_237115_("screen.twrbot.picker_close").getString(),x+w-68,y+h-25,60,this::m_7379_);
        filter(initial);m_264313_(search);
    }
    private void filter(String value) {matches=find(all,value); page=0;selection=0;refresh();}
    private void refresh() {
        for(int i=0;i<buttons.size();i++){
            var b=buttons.get(i);boolean valid=page*rows+i<matches.size();
            b.f_93623_=b.f_93624_=valid;
        }
    }
    private void pick(int i) {if(i>=0 && i<matches.size()){choose.accept(matches.get(i).id);m_7379_();}}
    @Override public void m_7379_(){if(f_96541_!=null)f_96541_.m_91152_(parent);}
    @Override public boolean m_7043_(){return false;}
    @Override public void m_86600_(){super.m_86600_();search.m_94120_();}
    @Override public boolean m_7933_(int key,int scan,int modifiers) {
        if(key==GLFW.GLFW_KEY_TAB || key==GLFW.GLFW_KEY_ENTER){pick(selection);return true;}
        if(key==GLFW.GLFW_KEY_DOWN || key==GLFW.GLFW_KEY_UP) {
            if(!matches.isEmpty()) {
                selection=Math.max(0,Math.min(matches.size()-1,selection+(key==GLFW.GLFW_KEY_DOWN?1:-1)));
                page=selection/rows;refresh();
            }
            return true;
        }
        return super.m_7933_(key,scan,modifiers);
    }
    @Override public void m_88315_(GuiGraphics g,int mx,int my,float partial) {
        g.m_280509_(0,0,f_96543_,f_96544_,0xDD101820);g.m_280509_(x,y,x+w,y+h,0xFF202D37);
        g.m_280056_(f_96547_,f_96539_.getString(),x+8,y+8,0xFF69D8CD,false);
        super.m_88315_(g,mx,my,partial);
        for(int i=0;i<rows && page*rows+i<matches.size();i++){
            var v=matches.get(page*rows+i);int sy=y+47+i*25;
            if(page*rows+i==selection)g.m_280509_(x+10,sy+2,x+12,sy+18,0xFF69D8CD);
            if(!v.icon.m_41619_())g.m_280480_(v.icon,x+14,sy+2);
            g.m_280056_(f_96547_,f_96547_.m_92834_(v.title,w-47),x+34,sy+2,0xFFFFFFFF,false);
            g.m_280056_(f_96547_,f_96547_.m_92834_(v.id,w-47),x+34,sy+11,0xFF9FB7BC,false);
        }
        g.m_280056_(f_96547_,matches.size()+" | Tab / Enter",x+114,y+h-19,0xFFE1F0F0,false);
    }
}


