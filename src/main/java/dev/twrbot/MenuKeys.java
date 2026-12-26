package dev.twrbot;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid=TwrBot.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class MenuKeys {
    static final KeyMapping OPEN=new KeyMapping("key.twrbot.menu",GLFW.GLFW_KEY_RIGHT_SHIFT,"key.categories.twrbot");
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent e) { e.register(OPEN); }
    @Mod.EventBusSubscriber(modid=TwrBot.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
    public static final class ClientEvents {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
            if(event.phase!=TickEvent.Phase.END) return;
            Minecraft mc=Minecraft.m_91087_();
            while(OPEN.m_90859_()) {
                if(mc.f_91074_==null || mc.f_91073_==null) continue;
                if(mc.f_91080_ instanceof LogisticsScreen) { mc.m_91152_(null); continue; }
                if(mc.f_91080_!=null) continue;
                BlockPos pos=mc.f_91077_ instanceof BlockHitResult hit && hit.m_6662_()==HitResult.Type.BLOCK ? hit.m_82425_():null;
                var stack=mc.f_91074_.m_21205_();
                String held=stack.m_41619_()?"":String.valueOf(ForgeRegistries.ITEMS.getKey(stack.m_41720_()));
                MenuNetwork.latest=null; MenuNetwork.latestMessage="";
                mc.m_91152_(new LogisticsScreen(pos,held));
            }
        }
    }
}
