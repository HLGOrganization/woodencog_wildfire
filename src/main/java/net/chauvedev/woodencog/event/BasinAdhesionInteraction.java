package net.chauvedev.woodencog.event;

import net.chauvedev.woodencog.WoodenCog;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.chauvedev.woodencog.blockEntities.BasinBlockEntityExtended;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WoodenCog.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BasinAdhesionInteraction {
    private BasinAdhesionInteraction() {}

    @SubscribeEvent
    public static void repairBasin(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        if (!player.isCreative() || !player.isShiftKeyDown() || event.getHand() != InteractionHand.MAIN_HAND
                || !event.getItemStack().isEmpty()
                || !level.getBlockState(event.getPos()).getOptionalValue(BasinMeltdown.BROKEN).orElse(false)
                || !(level.getBlockEntity(event.getPos()) instanceof BasinBlockEntityExtended basin)) {
            return;
        }
        if (!level.isClientSide) {
            basin.woodencog$clearAdhesion();
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }
}
