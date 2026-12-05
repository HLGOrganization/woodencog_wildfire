package net.chauvedev.woodencog;

import com.mojang.logging.LogUtils;
import com.simibubi.create.AllCreativeModeTabs;
import com.simibubi.create.foundation.data.CreateRegistrate;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.chauvedev.woodencog.block.generator.WoodenGeneratorRenderer;
import net.chauvedev.woodencog.block.transformer.CTTransformerRenderer;
import net.chauvedev.woodencog.block.WoodencogBlockEntityTypes;
import net.chauvedev.woodencog.compat.Compat;
import net.chauvedev.woodencog.config.WoodenCogCommonConfigs;
import net.chauvedev.woodencog.datagen.DataGenerators;
import net.chauvedev.woodencog.datapack.DataPackRegistries;
import net.chauvedev.woodencog.interaction.CustomArmInteractionPointTypes;
import net.chauvedev.woodencog.item.WoodencogItems;
import net.chauvedev.woodencog.ponder.WoodenCogPonderPlugin;
import net.chauvedev.woodencog.recipes.advancedProcessingRecipe.AllAdvancedRecipeTypes;
import net.chauvedev.woodencog.recipes.heatedRecipes.AllHeatedRecipeTypes;
import net.chauvedev.woodencog.block.WoodencogBlocks;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.*;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.RegisterEvent;
import org.slf4j.Logger;

@Mod(WoodenCog.MOD_ID)
public class WoodenCog {
    public static final String MOD_ID = "woodencog";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static final CreateRegistrate REGISTRATE = CreateRegistrate.create(WoodenCog.MOD_ID);

    public WoodenCog() {
        Compat.init(); //Load addon compatibility

        FMLJavaModLoadingContext ctx = FMLJavaModLoadingContext.get();

        IEventBus modEventBus = ctx.getModEventBus();
        modEventBus.addListener(this::setup);
        modEventBus.addListener(this::onClientSetup);
        MinecraftForge.EVENT_BUS.register(this);
        REGISTRATE.registerEventListeners(modEventBus);

        WoodenCogCommonConfigs.register(ctx);

        WoodencogItems.register(modEventBus);
        BasinMeltdown.registerParticles(modEventBus);
        // 弓的全套（网络包 / 配方序列化器 / 物品）已于 2026-11-17 迁到野火核心 Wildfires。
        WoodencogBlocks.register();
        WoodencogBlockEntityTypes.register();

        AllAdvancedRecipeTypes.register(modEventBus);
        AllHeatedRecipeTypes.register(modEventBus);

        modEventBus.addListener(WoodenCog::onRegister);
        modEventBus.addListener(DataGenerators::gatherData);
        modEventBus.addListener(DataPackRegistries::register);
        modEventBus.addListener(this::addCreative);
    }

    public static CreateRegistrate registrate() {
        return REGISTRATE;
    }

    private void setup(final FMLCommonSetupEvent event) {
        DataGenerators.registerSerializers();
    }

    public static void onRegister(final RegisterEvent event) {
        CustomArmInteractionPointTypes.init();
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey() == AllCreativeModeTabs.BASE_CREATIVE_TAB.getKey()){
            event.accept(WoodencogBlocks.CT_TRANSFORMER.get());
            event.accept(WoodencogBlocks.WOODEN_GENERATOR.get());
            event.accept(WoodencogBlocks.HOT_AIR_CHAMBER.get());
            event.accept(WoodencogBlocks.TUNNEL_HEATER.get());
            event.accept(WoodencogBlocks.TUNNEL_HEATER_CORUNDUM.get());
        }
    }

    public void onClientSetup(final FMLClientSetupEvent event) {
        BlockEntityRenderers.register(WoodencogBlockEntityTypes.CT_TRANSFORMER.get(), CTTransformerRenderer::new);
        BlockEntityRenderers.register(WoodencogBlockEntityTypes.WOODEN_GENERATOR.get(), WoodenGeneratorRenderer::new);

        PonderIndex.addPlugin(new WoodenCogPonderPlugin());

        // 弓臂的贴图切换谓词已随弓全套迁到野火核心（Wildfires），见那边的 ClientModEvent。
    }

    public static ResourceLocation asResource(String path) {
        WoodenCog.LOGGER.info("ResourceLocation created: "+ ResourceLocation.tryBuild(WoodenCog.MOD_ID, path));
        return ResourceLocation.tryBuild(WoodenCog.MOD_ID, path);
    }

}


