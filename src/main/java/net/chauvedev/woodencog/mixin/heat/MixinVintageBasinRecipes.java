package net.chauvedev.woodencog.mixin.heat;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {
        "com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.PressurizingRecipe",
        "com.negodya1.vintageimprovements.content.kinetics.vacuum_chamber.VacuumizingRecipe"
}, remap = false)
public abstract class MixinVintageBasinRecipes {
    @Inject(method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;"
            + "Lnet/minecraft/world/item/crafting/Recipe;"
            + "Lcom/negodya1/vintageimprovements/content/kinetics/vacuum_chamber/VacuumChamberBlockEntity;ZI)Z",
            at = @At("HEAD"), cancellable = true)
    private static void woodencog$blockBrokenBasin(BasinBlockEntity basin, Recipe<?> recipe, @Coerce Object chamber,
                                                    boolean simulate, int heat, CallbackInfoReturnable<Boolean> ci) {
        if (BasinMeltdown.blocksProcessing(basin)) {
            ci.setReturnValue(false);
        }
    }
}
