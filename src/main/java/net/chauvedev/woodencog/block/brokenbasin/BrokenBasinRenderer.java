package net.chauvedev.woodencog.block.brokenbasin;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import net.chauvedev.woodencog.WoodenCog;
import net.chauvedev.woodencog.blockEntities.BasinBlockEntityExtended;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.pipeline.VertexConsumerWrapper;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WoodenCog.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BrokenBasinRenderer extends RenderStateShard {
    private static final ResourceLocation HOT_MODEL =
            ResourceLocation.fromNamespaceAndPath(WoodenCog.MOD_ID, "block/broken_basin_hot");
    private static final ResourceLocation COLD_MODEL =
            ResourceLocation.fromNamespaceAndPath(WoodenCog.MOD_ID, "block/broken_basin");
    private static final RenderType HOT_LAYER = RenderType.create("woodencog_basin_hot", DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS, 256, false, true, RenderType.CompositeState.builder()
                    .setShaderState(RENDERTYPE_TRANSLUCENT_MOVING_BLOCK_SHADER)
                    .setTextureState(BLOCK_SHEET)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setLayeringState(POLYGON_OFFSET_LAYERING)
                    .setOutputState(ITEM_ENTITY_TARGET)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private BrokenBasinRenderer() {
        super("woodencog_broken_basin", () -> {}, () -> {});
    }

    @SubscribeEvent
    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(HOT_MODEL);
        event.register(COLD_MODEL);
    }

    @SubscribeEvent
    public static void bakeBrokenStates(ModelEvent.ModifyBakingResult event) {
        BakedModel cold = event.getModels().get(COLD_MODEL);
        if (cold == null) {
            return;
        }
        for (BlockState state : AllBlocks.BASIN.get().getStateDefinition().getPossibleStates()) {
            if (state.getValue(BasinMeltdown.BROKEN)) {
                event.getModels().put(BlockModelShaper.stateToModelLocation(AllBlocks.BASIN.getId(), state), cold);
            }
        }
    }

    public static void renderHeat(BasinBlockEntity basin, float partialTick, PoseStack poses, MultiBufferSource buffers) {
        Level level = basin.getLevel();
        float opacity = ((BasinBlockEntityExtended) basin).woodencog$hotOpacity(partialTick);
        if (level == null || opacity <= 0.0F) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel hot = minecraft.getModelManager().getModel(HOT_MODEL);
        if (hot == minecraft.getModelManager().getMissingModel()) {
            return;
        }
        VertexConsumer transparent = new VertexConsumerWrapper(buffers.getBuffer(HOT_LAYER)) {
            @Override
            public VertexConsumer color(int red, int green, int blue, int alpha) {
                return super.color(red, green, blue, Math.round(alpha * opacity));
            }
        };
        BlockPos pos = basin.getBlockPos();
        BlockState state = basin.getBlockState();
        // Match the chunk model's directional shading and ambient occlusion on the cooling layer.
        minecraft.getBlockRenderer().getModelRenderer().tesselateBlock(level, hot, state, pos, poses, transparent,
                true, RandomSource.create(), state.getSeed(pos), OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }
}
