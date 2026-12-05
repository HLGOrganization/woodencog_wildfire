package net.chauvedev.woodencog.event;

import net.chauvedev.woodencog.WoodenCog;
import net.chauvedev.woodencog.blockEntities.BasinBlockEntityExtended;
import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WoodenCog.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BasinAdhesionInteraction {
    private BasinAdhesionInteraction() {}

    @SubscribeEvent
    public static void cleanBasin(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        ItemStack chisel = event.getItemStack();
        if (!player.isShiftKeyDown() || !chisel.is(TFCTags.Items.CHISELS) || !chisel.isDamageableItem()
                || !(level.getBlockEntity(event.getPos()) instanceof BasinBlockEntityExtended basin)
                || !basin.woodencog$checkAdhesion()) {
            return;
        }

        if (!level.isClientSide) {
            chisel.hurtAndBreak(10, player, user -> user.broadcastBreakEvent(event.getHand()));
            level.playSound(null, event.getPos(), TFCSounds.ANVIL_HIT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            basin.woodencog$clearAdhesion();
            if (basin.woodencog$checkAdhesion()) {
                player.displayClientMessage(Component.translatable("woodencog.basin.still_stuck"), true);
            }
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        event.setCanceled(true);
    }
}
