package net.chauvedev.woodencog.mixin.heat;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BasinRecipe.class, remap = false)
public abstract class MixinBasinRecipe {
    @Inject(method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;"
            + "Lnet/minecraft/world/item/crafting/Recipe;Z)Z", at = @At("HEAD"), cancellable = true)
    private static void woodencog$blockBrokenBasin(BasinBlockEntity basin, Recipe<?> recipe, boolean simulate,
                                                    CallbackInfoReturnable<Boolean> ci) {
        if (BasinMeltdown.blocksProcessing(basin)) {
            ci.setReturnValue(false);
        }
    }
}
