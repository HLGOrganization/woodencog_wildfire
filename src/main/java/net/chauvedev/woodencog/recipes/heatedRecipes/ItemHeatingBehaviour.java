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
import net.dries007.tfc.config.TFCConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.registries.ForgeRegistries;

public class ItemHeatingBehaviour extends BlockEntityBehaviour {
    public static final BehaviourType<ItemHeatingBehaviour> TYPE = new BehaviourType<>();
    private static final ResourceLocation FOUNDRY_BASIN = ResourceLocation.fromNamespaceAndPath("createmetallurgy", "foundry_basin");
    private static final ResourceLocation FOUNDRY_LID = ResourceLocation.fromNamespaceAndPath("createmetallurgy", "foundry_lid");
    private static final ResourceLocation FOOD_RESIDUE = ResourceLocation.fromNamespaceAndPath("kubejs", "burnt_food_residue");
    private static final float FOOD_CHAR_TEMPERATURE = 500.0F;
    private static final float BURN_TEMPERATURE = 1000.0F;
    private static final double DEFAULT_CORUNDUM_MULTIPLIER = 2.5D;

    public ItemHeatingBehaviour(BasinBlockEntity basin) {
        super(basin);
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
        boolean foundry = FOUNDRY_BASIN.equals(ForgeRegistries.BLOCKS.getKey(basin.getBlockState().getBlock()));
        boolean hasLid = foundry && FOUNDRY_LID.equals(
                ForgeRegistries.BLOCKS.getKey(level.getBlockState(basin.getBlockPos().above()).getBlock()));
        float heatingRate = 2.0F;
        if (foundry) {
            heatingRate = foundryItemHeatingRate(sourceTemperature, hasLid);
        } else if (BasinMeltdown.supports(basin.getBlockState())) {
            heatingRate = scaleItemHeatingRate(heatingRate, 2.0D);
        }
        BasinInventory inventory = basin.inputInventory;
        for (int slot = 0; slot < inventory.getSlots() && !basin.isRemoved() && !extended.woodencog$checkAdhesion(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            var heat = HeatCapability.get(stack);
            if (heat == null || DataPackRegistries.isInTempBlacklist(stack, level.registryAccess())) {
                continue;
            }
            HeatCapability.addTemp(heat, sourceTemperature, heatingRate);
            if (!level.isClientSide) {
                processHeatedItem(basin, inventory, slot, stack, heat.getTemperature(), foundry);
            }
        }
    }

    private static float foundryItemHeatingRate(float sourceTemperature, boolean hasLid) {
        // Match TFC's crucible for the same source temperature and use Wildfires' live corundum multiplier.
        float baseRate = 2.0F + 0.0025F * sourceTemperature;
        var config = ConfigTracker.INSTANCE.fileMap().get("wildfires-tfc-heat.toml");
        var data = config == null ? null : config.getConfigData();
        Object value = data == null ? null : data.get("tfcDeviceHeatSpeed.corundumCrucibleMultiplier");
        double multiplier = value instanceof Number number ? number.doubleValue() : DEFAULT_CORUNDUM_MULTIPLIER;
        if (hasLid) {
            multiplier *= 2.0D;
        }

        return scaleItemHeatingRate(baseRate, multiplier);
    }

    private static float scaleItemHeatingRate(float baseRate, double multiplier) {
        // Scale the actual temperature gain, including the cooling term in TFC's addTemp.
        double heating = TFCConfig.SERVER.itemHeatingModifier.get();
        double cooling = TFCConfig.SERVER.itemCoolingModifier.get() - 1.0D;
        double rate = (multiplier * (cooling + baseRate * heating) - cooling) / heating;
        return heating > 0.0D && Double.isFinite(rate) && rate >= 0.0D ? (float) rate : baseRate;
    }

    private void processHeatedItem(BasinBlockEntity basin, BasinInventory inventory, int slot, ItemStack stack,
                                   float temperature, boolean foundry) {
        if (stack.is(TFCTags.Items.FOODS)) {
            if (foundry) {
                return;
            }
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
                        storeMoltenMetal(basin, fluid, foundry);
                        if (BasinMeltdown.isReactive(fluid)) {
                            ((BasinBlockEntityExtended) basin).woodencog$triggerMeltdown();
                        }
                    }
                    return;
                }
            }
        }
        if (!foundry && !hasHeatingRecipe && temperature >= BURN_TEMPERATURE && !reservedByMachine(basin, stack)) {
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

    private static void storeMoltenMetal(BasinBlockEntity basin, FluidStack fluid, boolean foundry) {
        // The foundry spout only drains the output tanks.
        IFluidHandler tanks = basin.getCapability(ForgeCapabilities.FLUID_HANDLER).orElse(null);
        SmartFluidTankBehaviour output = basin.getBehaviour(SmartFluidTankBehaviour.OUTPUT);
        int outputStored = foundry ? fillOutput(output, fluid) : 0;
        int remaining = fluid.getAmount() - outputStored;
        if (remaining <= 0) {
            return;
        }
        int stored = tanks == null ? 0
                : tanks.fill(new FluidStack(fluid, remaining), IFluidHandler.FluidAction.EXECUTE);
        if (!foundry && stored < remaining) {
            fillOutput(output, new FluidStack(fluid, remaining - stored));
        }
    }

    private static int fillOutput(SmartFluidTankBehaviour output, FluidStack fluid) {
        if (output == null) {
            return 0;
        }
        output.allowInsertion();
        try {
            IFluidHandler outlet = output.getCapability().orElse(null);
            return outlet == null ? 0 : outlet.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        } finally {
            output.forbidInsertion();
        }
    }
}
