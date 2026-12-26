package dev.twrbot;

import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=TwrBot.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
public final class BotRenderer extends MobRenderer<LogisticsBot,VillagerModel<LogisticsBot>> {
    public BotRenderer(EntityRendererProvider.Context context) {
        super(context,new VillagerModel<>(context.m_174023_(ModelLayers.f_171210_)),0.5f);
    }
    @Override public ResourceLocation m_5478_(LogisticsBot bot) {
        return new ResourceLocation("minecraft","textures/entity/villager/villager.png");
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(TwrBot.BOT.get(),BotRenderer::new);
    }
}
