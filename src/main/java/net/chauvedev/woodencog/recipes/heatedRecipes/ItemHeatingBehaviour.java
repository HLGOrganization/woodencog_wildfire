package net.chauvedev.woodencog.recipes.heatedRecipes;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinInventory;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BehaviourType;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.fluid.SmartFluidTankBehaviour;
import net.chauvedev.woodencog.block.brokenbasin.BasinMeltdown;
import net.chauvedev.woodencog.blockEntities.BasinBlockEntityExtended;
import net.chauvedev.woodencog.datapack.DataPackRegistries;
import net.chauvedev.woodencog.mixin.blockEnitites.accessors.BasinOperatingBlockEntityAccessor;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.capabilities.heat.HeatCapability;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.common.recipes.inventory.ItemStackInventory;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.registries.ForgeRegistries;

public class ItemHeatingBehaviour extends BlockEntityBehaviour {
    public static final BehaviourType<ItemHeatingBehaviour> TYPE = new BehaviourType<>();
    private static final ResourceLocation FOOD_RESIDUE = ResourceLocation.fromNamespaceAndPath("kubejs", "burnt_food_residue");
    private static final float FOOD_CHAR_TEMPERATURE = 500.0F;
    private static final float BURN_TEMPERATURE = 1000.0F;
    final BasinInventory inventory;

    public ItemHeatingBehaviour(BasinBlockEntity basin, BasinInventory inventory) {
        super(basin);
        this.inventory = inventory;
    }

    @Override
    public BehaviourType<?> getType() {
        return TYPE;
    }

    @Override
    public void tick() {
        super.tick();
        Level level = blockEntity.getLevel();
        if (level == null || !(blockEntity instanceof BasinBlockEntity basin)
                || !(basin instanceof BasinBlockEntityExtended extended) || extended.woodencog$checkAdhesion()) {
            return;
        }
        float sourceTemperature = extended.getHeatSourceTemperature();
        for (int slot = 0; slot < inventory.getSlots() && !basin.isRemoved() && !extended.woodencog$checkAdhesion(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            var heat = HeatCapability.get(stack);
            if (heat == null || DataPackRegistries.isInTempBlacklist(stack, level.registryAccess())) {
                continue;
            }
            HeatCapability.addTemp(heat, sourceTemperature, 2);
            if (!level.isClientSide) {
                processHeatedItem(basin, slot, stack, heat.getTemperature());
            }
        }
    }

    private void processHeatedItem(BasinBlockEntity basin, int slot, ItemStack stack, float temperature) {
        if (stack.is(TFCTags.Items.FOODS)) {
            Item residue = ForgeRegistries.ITEMS.getValue(FOOD_RESIDUE);
            if (temperature >= FOOD_CHAR_TEMPERATURE && residue != null && !reservedByMachine(basin, stack)) {
                inventory.setStackInSlot(slot, new ItemStack(residue, stack.getCount()));
            }
            return;
        }

        var candidates = HeatingRecipe.CACHE.getAll(stack.getItem());
        boolean hasHeatingRecipe = false;
        if (!candidates.isEmpty()) {
            ItemStackInventory single = new ItemStackInventory(stack.copyWithCount(1));
            for (HeatingRecipe recipe : candidates) {
                if (!recipe.matches(single, basin.getLevel())) {
                    continue;
                }
                hasHeatingRecipe = true;
                if (!recipe.isValidTemperature(temperature)) {
                    continue;
                }
                FluidStack fluid = recipe.assembleFluid(single);
                if (BasinMeltdown.isMoltenMetal(fluid) && !reservedByMachine(basin, stack)) {
                    if (!inventory.extractItem(slot, 1, false).isEmpty()) {
                        storeMoltenMetal(basin, fluid);
                        if (BasinMeltdown.isReactive(fluid)) {
                            ((BasinBlockEntityExtended) basin).woodencog$triggerMeltdown();
                        }
                    }
                    return;
                }
            }
        }
        if (!hasHeatingRecipe && temperature >= BURN_TEMPERATURE && !reservedByMachine(basin, stack)) {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    private static boolean reservedByMachine(BasinBlockEntity basin, ItemStack stack) {
        if (!(basin.getLevel().getBlockEntity(basin.getBlockPos().above(2)) instanceof BasinOperatingBlockEntity operator)
                || operator.getSpeed() == 0.0F) {
            return false;
        }
        BasinOperatingBlockEntityAccessor accessor = (BasinOperatingBlockEntityAccessor) operator;
        if (accessor.woodencog$isRunning() && accepts(accessor.getCurrentRecipe(), stack)) {
            return true;
        }
        return accessor.woodencog$getMatchingRecipes().stream().anyMatch(recipe -> accepts(recipe, stack));
    }

    private static boolean accepts(Recipe<?> recipe, ItemStack stack) {
        if (recipe == null) {
            return false;
        }
        var ingredients = recipe instanceof HeatedProcessingRecipe<?> heated ? heated.getHeatedIngredients() : recipe.getIngredients();
        return ingredients.stream().anyMatch(ingredient -> ingredient.test(stack));
    }

    private static void storeMoltenMetal(BasinBlockEntity basin, FluidStack fluid) {
        IFluidHandler tanks = basin.getCapability(ForgeCapabilities.FLUID_HANDLER).orElse(null);
        int stored = tanks == null ? 0 : tanks.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        int remaining = fluid.getAmount() - stored;
        SmartFluidTankBehaviour output = basin.getBehaviour(SmartFluidTankBehaviour.OUTPUT);
        if (remaining > 0 && output != null) {
            output.allowInsertion();
            try {
                IFluidHandler outlet = output.getCapability().orElse(null);
                if (outlet != null) {
                    outlet.fill(new FluidStack(fluid, remaining), IFluidHandler.FluidAction.EXECUTE);
                }
            } finally {
                output.forbidInsertion();
            }
        }
    }
}
