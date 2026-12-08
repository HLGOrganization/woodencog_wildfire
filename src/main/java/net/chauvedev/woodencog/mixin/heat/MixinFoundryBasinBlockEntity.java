package net.chauvedev.woodencog.mixin.heat;

import net.chauvedev.woodencog.blockEntities.BasinBlockEntityExtended;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Pseudo
@Mixin(targets = "fr.lucreeper74.createmetallurgy.content.blocks.foundry_basin.FoundryBasinBlockEntity", remap = false)
public abstract class MixinFoundryBasinBlockEntity {
    @Inject(method = "addToGoggleTooltip", at = @At("RETURN"), cancellable = true)
    private void woodencog$showSourceTemperature(List<Component> tooltip, boolean sneaking,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (((Object) this) instanceof BasinBlockEntityExtended extended && extended.woodencog$addHeatTooltip(tooltip)) {
            cir.setReturnValue(true);
        }
    }
}
