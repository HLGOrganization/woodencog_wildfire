package net.chauvedev.woodencog.mixin.blockEnitites;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlock;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.chauvedev.woodencog.item.WoodencogItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(BasinBlock.class)
public abstract class MixinBasinBlockDamage extends Block {
    private MixinBasinBlockDamage(Properties properties) {
        super(properties);
    }

    @Inject(method = {"createBlockStateDefinition", "m_7926_"}, at = @At("RETURN"), remap = false, require = 1)
    private void woodencog$addBrokenState(StateDefinition.Builder<Block, BlockState> builder, CallbackInfo ci) {
        builder.add(BasinMeltdown.BROKEN);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void woodencog$setDefaultBrokenState(Properties properties, CallbackInfo ci) {
        registerDefaultState(defaultBlockState().setValue(BasinMeltdown.BROKEN, false));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        List<ItemStack> drops = super.getDrops(state, loot);
        if (!state.getValue(BasinMeltdown.BROKEN)) {
            return drops;
        }
        List<ItemStack> brokenDrops = new ArrayList<>(drops);
        brokenDrops.replaceAll(stack -> stack.is(AllBlocks.BASIN.asItem())
                ? new ItemStack(WoodencogItems.MELTED_BASIN.get(), stack.getCount()) : stack);
        return brokenDrops;
    }
}
