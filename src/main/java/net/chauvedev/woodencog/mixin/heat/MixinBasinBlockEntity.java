package net.chauvedev.woodencog.mixin.heat;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;
import net.chauvedev.woodencog.block.electricstove.ElectricStoveBlockEntity;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.chauvedev.woodencog.compat.Compat;
import net.chauvedev.woodencog.datapack.DataPackRegistries;
import net.chauvedev.woodencog.mixin.blockEnitites.accessors.BasinBlockEntityAccessor;
import net.chauvedev.woodencog.mixin.blockEnitites.accessors.SmartBlockEntityAccessor;
import net.chauvedev.woodencog.mixin.blockEnitites.accessors.BlockEntityAccessor;
import net.chauvedev.woodencog.recipes.heatedRecipes.ItemHeatingBehaviour;
import net.chauvedev.woodencog.blockEntities.BasinBlockEntityExtended;
import net.chauvedev.woodencog.blockEntities.BlazeBurnerBlockentityExtended;
import net.chauvedev.woodencog.utils.CogUtil;
import net.dries007.tfc.common.blockentities.AbstractFirepitBlockEntity;
import net.dries007.tfc.common.blockentities.CharcoalForgeBlockEntity;
import net.dries007.tfc.common.blocks.devices.CharcoalForgeBlock;
import net.dries007.tfc.common.capabilities.heat.Heat;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Mth;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Mixin(value = BasinBlockEntity.class, remap = false)
public abstract class MixinBasinBlockEntity implements BasinBlockEntityExtended {

    @Shadow public SmartFluidTankBehaviour inputTank;
    @Shadow private boolean contentsChanged;
    @Shadow protected List<FluidStack> spoutputFluidBuffer;

    @Shadow
    private Optional<BasinOperatingBlockEntity> getOperator() {
        throw new AssertionError();
    }

    @Unique private static final int WOODENCOG_HOT_TICKS = 3 * 60 * 20;
    @Unique private static final int WOODENCOG_FADE_TICKS = 20 * 20;
    @Unique private boolean woodencog$stuck;
    @Unique private long woodencog$coolFrom = Long.MIN_VALUE;

    ScrollOptionBehaviour selectionMode;

    public MixinBasinBlockEntity() {}

    @Unique
    public ScrollOptionBehaviour getSelectionMode(){
        return this.selectionMode;
    }

    /**
     * Called on heated recipes and passive item heating on basins
     * @return temperature of the block below
     */
    @Unique
    public float getHeatSourceTemperature(){
        Level level = ((BlockEntityAccessor) this).getLevel();
        //BlockEntities
        BlockEntity source = level.getBlockEntity(((BlockEntityAccessor) this).getWorldPosition().below());
        if (source instanceof ElectricStoveBlockEntity stove) {
            return (float) stove.getCurrentTemperature();
        }
        if (source instanceof CharcoalForgeBlockEntity charcoalForgeBlockEntity) {
            return charcoalForgeBlockEntity.getTemperature();
        } else if(source instanceof BlazeBurnerBlockentityExtended blazeBurnerBlockEntity){
            return blazeBurnerBlockEntity.getTemperature();
        } else if (source instanceof AbstractFirepitBlockEntity<?> firepitBlockEntityl) {
            return firepitBlockEntityl.getTemperature() / 2.0f;
        }

        //Optional Compatibility
        float t = Compat.CCA_INSTANCE.getTFCTemperatureOf(source);
        if (t > 0) return t;
        t = Compat.CLH_INSTANCE.getTFCTemperatureOf(source);
        if (t > 0) return t;
        t = Compat.CMB_INSTANCE.getTFCTemperatureOf(source);
        if (t > 0) return t;

        //Blocks
        Block sourceBlock = level.getBlockState(((BlockEntityAccessor) this).getWorldPosition().below()).getBlock();
        RegistryAccess registry = level.registryAccess();
        Map<ResourceLocation, Integer> temperatureData = registry.registryOrThrow(DataPackRegistries.TEMPERATURE_KEY).get(DataPackRegistries.BLOCK_TEMPERATURE_LOCATION);
        ResourceLocation id = registry.registryOrThrow(Registries.BLOCK).getKey(sourceBlock);
        if(temperatureData == null) return 0.0f;
        Integer temp = temperatureData.get(id);
        return temp == null ? 0.0f : temp;
    }

    @Unique
    public void autoChainRecipes(){
        if (!woodencog$checkAdhesion() && this.getSelectionMode().get() == BasinBlockEntityExtended.SelectionMode.AUTO_FEED) {
            // Both tanks answer with a LazyOptional whose validity depends on the basin still having a
            // controller, and a tank that has been invalidated resolves to an empty optional - where the
            // old `.get()` here threw NoSuchElementException out of a tick. Same failure family as the
            // belt lookup in TunnelHeaterBlockEntity, which crashed for real on 2026-10-15: a capability
            // is asked for and the answer that says "there is nothing here" is thrown away.
            // Asked through the capability itself and not through resolve().map(...): resolve() widens the
            // value to a captured type that does not convert to a typed Optional, and map() would be the
            // very call that cannot be handed a nullable result.
            if (!((BasinBlockEntityAccessor) this).getOutputTank().getCapability().isPresent()
                    || !this.inputTank.getCapability().isPresent()) {
                return;
            }
            IFluidHandler ouputHandler = ((BasinBlockEntityAccessor) this).getOutputTank().getCapability().orElse(null);
            IFluidHandler inputHandler = this.inputTank.getCapability().orElse(null);
            if (ouputHandler == null || inputHandler == null) {
                return;
            }

            for(int slot = 0; slot < ouputHandler.getTanks(); ++slot) {
                FluidStack fs = ouputHandler.getFluidInTank(slot).copy();
                if (!fs.isEmpty()) {
                    int fluidTranfered = inputHandler.fill(fs, IFluidHandler.FluidAction.SIMULATE);
                    if(fluidTranfered == 0) continue;
                    fs.setAmount(fluidTranfered);
                    ouputHandler.drain(fs, IFluidHandler.FluidAction.EXECUTE);
                    inputHandler.fill(fs, IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
    }

    @Override
    public boolean woodencog$checkAdhesion() {
        BasinBlockEntity basin = (BasinBlockEntity) (Object) this;
        Level level = basin.getLevel();
        if (!BasinMeltdown.supports(basin.getBlockState())) {
            // Clear the old damage state on variants as their chunks tick.
            if (level != null && !level.isClientSide && !basin.isRemoved()
                    && basin.getBlockState().getOptionalValue(BasinMeltdown.BROKEN).orElse(false)) {
                woodencog$setAdhesion(basin, false);
            }
            return false;
        }
        if (level != null && !level.isClientSide) {
            if (woodencog$isAdhered()) {
                woodencog$setAdhesion(basin, true);
            } else if (woodencog$hasReactiveFluid(basin)) {
                woodencog$triggerMeltdown();
            }
        }
        return woodencog$isAdhered();
    }

    @Unique
    private boolean woodencog$isAdhered() {
        BasinBlockEntity basin = (BasinBlockEntity) (Object) this;
        BlockState state = basin.getBlockState();
        return BasinMeltdown.supports(state)
                && (woodencog$stuck || state.getOptionalValue(BasinMeltdown.BROKEN).orElse(false));
    }

    @Override
    public void woodencog$clearAdhesion() {
        BasinBlockEntity basin = (BasinBlockEntity) (Object) this;
        // Leave the original tanks in place. With sticky liquid still inside, the basin jams again immediately.
        if (!woodencog$hasReactiveFluid(basin)) {
            woodencog$coolFrom = Long.MIN_VALUE;
            woodencog$setAdhesion(basin, false);
        }
    }

    @Unique
    private boolean woodencog$hasReactiveFluid(BasinBlockEntity basin) {
        IFluidHandler tanks = basin.getCapability(ForgeCapabilities.FLUID_HANDLER).orElse(null);
        if (tanks != null) {
            for (int index = 0; index < tanks.getTanks(); index++) {
                if (BasinMeltdown.isReactive(tanks.getFluidInTank(index))) {
                    return true;
                }
            }
        }
        return spoutputFluidBuffer.stream().anyMatch(BasinMeltdown::isReactive);
    }

    @Override
    public void woodencog$triggerMeltdown() {
        BasinBlockEntity basin = (BasinBlockEntity) (Object) this;
        Level level = basin.getLevel();
        if (!BasinMeltdown.supports(basin.getBlockState())
                || woodencog$isAdhered() || level == null || level.isClientSide || basin.isRemoved()) {
            return;
        }
        woodencog$coolFrom = level.getGameTime() + WOODENCOG_HOT_TICKS;
        woodencog$setAdhesion(basin, true);
        BasinMeltdown.burst(basin);
    }

    @Override
    public float woodencog$hotOpacity(float partialTick) {
        Level level = ((BasinBlockEntity) (Object) this).getLevel();
        if (level == null || woodencog$coolFrom == Long.MIN_VALUE) {
            return 0.0F;
        }
        return Mth.clamp(1.0F - (level.getGameTime() - woodencog$coolFrom + partialTick)
                / WOODENCOG_FADE_TICKS, 0.0F, 1.0F);
    }

    @Unique
    private void woodencog$setAdhesion(BasinBlockEntity basin, boolean stuck) {
        BlockState state = basin.getBlockState();
        var broken = state.getOptionalValue(BasinMeltdown.BROKEN);
        boolean stateChanged = broken.isPresent() && broken.get() != stuck;
        if (woodencog$stuck == stuck && !stateChanged) {
            return;
        }
        woodencog$stuck = stuck;
        Level level = basin.getLevel();
        if (level != null && stateChanged) {
            level.setBlock(basin.getBlockPos(), state.setValue(BasinMeltdown.BROKEN, stuck), Block.UPDATE_ALL);
        }
        if (stuck) {
            getOperator().ifPresent(operator -> operator.basinRemoved = true);
        }
        basin.notifyChangeOfContents();
        basin.notifyUpdate();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void woodencog$checkForStickyFluid(CallbackInfo ci) {
        woodencog$checkAdhesion();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void woodencog$leakBrokenBasin(CallbackInfo ci) {
        if (!woodencog$isAdhered()) {
            return;
        }
        BasinBlockEntity basin = (BasinBlockEntity) (Object) this;
        Level level = basin.getLevel();
        if (level != null && !level.isClientSide && level.getGameTime() % 2L == 0L) {
            basin.getCapability(ForgeCapabilities.FLUID_HANDLER).ifPresent(tanks ->
                    tanks.drain(1, IFluidHandler.FluidAction.EXECUTE));
        }
    }

    @Inject(method = "canContinueProcessing", at = @At("HEAD"), cancellable = true)
    private void woodencog$stopBrokenBasin(CallbackInfoReturnable<Boolean> ci) {
        if (woodencog$isAdhered()) {
            ci.setReturnValue(false);
        }
    }

    @Inject(method = "acceptOutputs", at = @At("HEAD"), cancellable = true)
    private void woodencog$rejectBrokenBasinRecipeOutputs(List<ItemStack> items, List<FluidStack> fluids,
                                                          boolean simulate, CallbackInfoReturnable<Boolean> ci) {
        if (woodencog$isAdhered()) {
            ci.setReturnValue(false);
        }
    }

    @Inject(method = "tryClearingSpoutputOverflow", at = @At("HEAD"), cancellable = true)
    private void woodencog$keepOverflowInBrokenBasin(CallbackInfo ci) {
        if (!woodencog$isAdhered()) {
            return;
        }
        ci.cancel();
        IFluidHandler tanks = inputTank.getCapability().orElse(null);
        if (tanks == null || spoutputFluidBuffer.isEmpty()) {
            return;
        }
        boolean moved = false;
        for (Iterator<FluidStack> pending = spoutputFluidBuffer.iterator(); pending.hasNext();) {
            FluidStack fluid = pending.next();
            int stored = tanks.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
            if (stored > 0) {
                moved = true;
                fluid.shrink(stored);
            }
            if (fluid.isEmpty()) {
                pending.remove();
            }
        }
        if (moved) {
            ((BasinBlockEntity) (Object) this).notifyUpdate();
        }
    }

    @Inject(method = "write", at = @At("RETURN"))
    private void woodencog$writeAdhesion(CompoundTag tag, boolean clientPacket, CallbackInfo ci) {
        if (BasinMeltdown.supports(((BasinBlockEntity) (Object) this).getBlockState())) {
            tag.putBoolean("WoodenCogBasinStuck", woodencog$isAdhered());
            tag.putLong("WoodenCogBasinCoolFrom", woodencog$coolFrom);
        }
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void woodencog$readAdhesion(CompoundTag tag, boolean clientPacket, CallbackInfo ci) {
        boolean supportsMeltdown = BasinMeltdown.supports(((BasinBlockEntity) (Object) this).getBlockState());
        woodencog$stuck = supportsMeltdown && tag.getBoolean("WoodenCogBasinStuck");
        woodencog$coolFrom = supportsMeltdown && tag.contains("WoodenCogBasinCoolFrom")
                ? tag.getLong("WoodenCogBasinCoolFrom") : Long.MIN_VALUE;
    }

    /**
     * @author Manwe
     * AddHeatingBehaviour to basinBlock
     */
    @Inject(method = "<init>",at = @At("RETURN"))
    private void onInit(BlockEntityType type, BlockPos pos, BlockState state, CallbackInfo ci){
        BasinBlockEntity blockEntity = (BasinBlockEntity) (Object) this;
        Map<BehaviourType<?>, BlockEntityBehaviour> behaviours = ((SmartBlockEntityAccessor) blockEntity).getBehaviours();

        ItemHeatingBehaviour itemHeatingBehaviour = new ItemHeatingBehaviour(blockEntity,blockEntity.inputInventory);
        behaviours.put(itemHeatingBehaviour.getType(), itemHeatingBehaviour); //A little hack, directly access behaviour map and add behaviour

        this.selectionMode = new ScrollOptionBehaviour(BasinBlockEntityExtended.SelectionMode.class, Component.translatable("woodencog.recipes.chain"), (BasinBlockEntity)(Object)this, new BasinBlockEntityExtended.SelectionModeValueBox());
        behaviours.put(selectionMode.getType(), selectionMode);
    }

    /**
     * @author chauveDev
     * Change input tank Behaviour to handle 4 fluids
     */
    @Inject(method="addBehaviours", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/foundation/blockEntity/behaviour/fluid/SmartFluidTankBehaviour;forbidInsertion()Lcom/simibubi/create/foundation/blockEntity/behaviour/fluid/SmartFluidTankBehaviour;"))
    public void addBehaviours(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        this.inputTank = (new SmartFluidTankBehaviour(SmartFluidTankBehaviour.INPUT, (BasinBlockEntity)(Object)this, 4, 1000, true)).whenFluidUpdates(() -> {
            this.contentsChanged = true;
        });
    }

    /**
     *     Default Create HeatLevel
     */
    @Inject(
            method = {"getHeatLevelOf"},
            at = {@At("HEAD")},
            cancellable = true
    )
    private static void getHeatLevelOf(BlockState state, CallbackInfoReturnable<BlazeBurnerBlock.HeatLevel> cir) {
        if (state.getBlock() instanceof CharcoalForgeBlock) {
            int heat = state.getValue(CharcoalForgeBlock.HEAT);
            BlazeBurnerBlock.HeatLevel level = CogUtil.tempToHeatLevel(CogUtil.tempFromBlockstate(heat));
            cir.setReturnValue(level);
        }
    }

    @Inject(
            method = "addToGoggleTooltip",
            at = @At("TAIL"),
            cancellable = true
    )
    public void addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking, CallbackInfoReturnable<Boolean> cir){
        if (woodencog$isAdhered()) {
            CreateLang.text("").add(Component.translatable("woodencog.basin.stuck"))
                    .style(ChatFormatting.GOLD).forGoggles(tooltip, 0);
            cir.setReturnValue(true);
            return;
        }
        float temp = getHeatSourceTemperature();
        if(temp <= 0) return;
        ChatFormatting color = ChatFormatting.GRAY;
        Component displayName = Component.literal("");
        for(Heat heat :Heat.values()){
            if(temp > heat.getMin() && temp <= heat.getMax()){
                color = heat.getColor();
                displayName = heat.getDisplayName();
                break;
            }
        }
        CreateLang.text("").add(Component.literal(temp+" ºC ")).style(color).add(displayName).forGoggles(tooltip, 0);
    }
}
