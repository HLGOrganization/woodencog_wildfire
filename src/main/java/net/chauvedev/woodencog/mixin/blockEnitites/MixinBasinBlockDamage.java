package net.chauvedev.woodencog.mixin.blockEnitites;

import com.simibubi.create.content.processing.basin.BasinBlock;
import net.chauvedev.woodencog.WoodenCog;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(BasinBlock.class)
public abstract class MixinBasinBlockDamage extends Block {
    @Unique private static final ResourceLocation WOODENCOG_MELTED_BASIN_LOOT =
            ResourceLocation.fromNamespaceAndPath(WoodenCog.MOD_ID, "blocks/melted_basin");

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
        if (!state.getValue(BasinMeltdown.BROKEN)) {
            return super.getDrops(state, loot);
        }
        LootParams params = loot.withParameter(LootContextParams.BLOCK_STATE, state).create(LootContextParamSets.BLOCK);
        return params.getLevel().getServer().getLootData().getLootTable(WOODENCOG_MELTED_BASIN_LOOT).getRandomItems(params);
    }
}
