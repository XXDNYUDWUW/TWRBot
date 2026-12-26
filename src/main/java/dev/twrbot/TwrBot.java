package dev.twrbot;

import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(TwrBot.ID)
public final class TwrBot {
    public static final String ID = "twrbot";
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final RegistryObject<EntityType<LogisticsBot>> BOT = ENTITIES.register("logistics_bot",
        () -> EntityType.Builder.<LogisticsBot>m_20704_(LogisticsBot::new, MobCategory.MISC)
            .m_20699_(0.6f, 1.8f).m_20712_("twrbot:logistics_bot"));
    public static final ForgeConfigSpec.IntValue MAX_BOTS;
    public static final ForgeConfigSpec.BooleanValue KEEP_CHUNKS;
    private static final ForgeConfigSpec SERVER;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MAX_BOTS = b.comment("Maximum persistent bots per owner, including unloaded bots.")
            .defineInRange("maxBotsPerPlayer", 4, 0, 64);
        KEEP_CHUNKS=b.comment("Keep a small ticking region around each loaded bot while its owner is online.").define("keepBotChunksLoaded",true);
        SERVER = b.build();
    }
    public TwrBot() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        MenuNetwork.register();
        bus.addListener(this::attributes);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SERVER);
    }
    private void attributes(EntityAttributeCreationEvent event) {
        event.put(BOT.get(), Mob.m_21552_().m_22268_(Attributes.f_22276_,20)
            .m_22268_(Attributes.f_22279_,0.28).m_22268_(Attributes.f_22277_,48).m_22265_());
    }
}

