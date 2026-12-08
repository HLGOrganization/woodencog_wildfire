package net.chauvedev.woodencog.block.brokenbasin;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import net.chauvedev.woodencog.WoodenCog;
import net.chauvedev.woodencog.blockEntities.BasinBlockEntityExtended;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class BasinMeltdown {
    public static final BooleanProperty BROKEN = BooleanProperty.create("woodencog_broken");
    private static final TagKey<Fluid> REACTIVE_FLUIDS = TagKey.create(Registries.FLUID,
            ResourceLocation.fromNamespaceAndPath(WoodenCog.MOD_ID, "basin_sticky_fluids"));
    private static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(WoodenCog.MOD_ID, "basin_meltdown"));
    private static final double RADIUS = 3.0D;
    private static final float FIRE_DAMAGE = 20.0F;
    private static final int IGNITE_SECONDS = 10;

    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, WoodenCog.MOD_ID);
    static final RegistryObject<SimpleParticleType> BASIN_EXPLOSION =
            PARTICLES.register("basin_explosion", () -> new SimpleParticleType(false));
    static final RegistryObject<SimpleParticleType> BASIN_FLAME =
            PARTICLES.register("basin_flame", () -> new SimpleParticleType(false));

    private BasinMeltdown() {}

    public static void registerParticles(IEventBus modBus) {
        PARTICLES.register(modBus);
    }

    public static boolean supports(BlockState state) {
        return state.is(AllBlocks.BASIN.get());
    }

    public static boolean isBroken(BlockState state) {
        return supports(state) && state.getOptionalValue(BROKEN).orElse(false);
    }

    public static boolean blocksProcessing(BasinBlockEntity basin) {
        return basin instanceof BasinBlockEntityExtended extended && extended.woodencog$checkAdhesion();
    }

    public static boolean isReactive(FluidStack fluid) {
        return !fluid.isEmpty() && fluid.getFluid().is(REACTIVE_FLUIDS);
    }

    public static boolean isMoltenMetal(FluidStack fluid) {
        ResourceLocation id = ForgeRegistries.FLUIDS.getKey(fluid.getFluid());
        return !fluid.isEmpty() && id != null && id.getPath().startsWith("metal/");
    }

    public static void burst(BasinBlockEntity basin) {
        if (!(basin.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = basin.getBlockPos();
        Vec3 spill = Vec3.atCenterOf(pos).add(0.0D, 0.40D, 0.0D);
        Vec3 rim = Vec3.atBottomCenterOf(pos.above());
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 1.0F, 0.86F);
        double speedMultiplier = 1.30D;
        for (int puff = 0; puff < 2; puff++) {
            double angle = level.random.nextDouble() * 2.0D * Math.PI;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            // Count zero transmits one particle with the supplied velocity vector.
            level.sendParticles(BASIN_EXPLOSION.get(), rim.x + dx * 0.14D, rim.y, rim.z + dz * 0.14D,
                    0, dx * 0.025D, 0.06D, dz * 0.025D, speedMultiplier);
        }
        level.sendParticles(BASIN_FLAME.get(), rim.x, rim.y, rim.z, 30, 0.16D, 0.0D, 0.16D, 0.085D * speedMultiplier);
        var type = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DAMAGE);
        DamageSource source = new DamageSource(type, spill);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(spill, spill).inflate(RADIUS),
                entity -> entity.isAlive() && entity.getBoundingBox().distanceToSqr(spill) <= RADIUS * RADIUS)) {
            target.hurt(source, FIRE_DAMAGE);
            if (target.isAlive() && !target.fireImmune()) {
                target.setSecondsOnFire(IGNITE_SECONDS);
            }
        }
    }
}
