package net.chauvedev.woodencog.mixin.blockEnitites;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRenderer;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.chauvedev.woodencog.block.brokenbasin.BrokenBasinRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BasinRenderer.class, remap = false)
public abstract class MixinBrokenBasinRenderer {
    @Inject(method = "renderSafe(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;F"
            + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
            at = @At("HEAD"))
    private void woodencog$renderBrokenBasin(BasinBlockEntity basin, float partialTick, PoseStack poses,
                                           MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
        if (basin.getBlockState().getOptionalValue(BasinMeltdown.BROKEN).orElse(false)) {
            BrokenBasinRenderer.renderHeat(basin, partialTick, poses, buffers);
        }
    }
}
