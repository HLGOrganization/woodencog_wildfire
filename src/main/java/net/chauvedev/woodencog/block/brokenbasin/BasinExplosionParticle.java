package net.chauvedev.woodencog.block.brokenbasin;

import net.chauvedev.woodencog.WoodenCog;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.HugeExplosionParticle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WoodenCog.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BasinExplosionParticle extends HugeExplosionParticle {
    private static final float GRAVITY = 0.50F;

    private BasinExplosionParticle(ClientLevel level, double x, double y, double z,
                                   double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, 0.0D, sprites);
        setParticleSpeed(dx, dy, dz);
        gravity = GRAVITY;
        hasPhysics = false;
    }

    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(BasinMeltdown.BASIN_EXPLOSION.get(), sprites ->
                (type, level, x, y, z, dx, dy, dz) -> new BasinExplosionParticle(level, x, y, z, dx, dy, dz, sprites));
        event.registerSpriteSet(BasinMeltdown.BASIN_FLAME.get(), sprites ->
                (type, level, x, y, z, dx, dy, dz) -> new BasinFlameParticle(level, x, y, z, dx, dy, dz, sprites));
    }

    @Override
    public void tick() {
        super.tick();
        if (isAlive()) {
            move(xd, yd, zd);
            yd -= 0.04D * gravity;
        }
    }

    private static final class BasinFlameParticle extends TextureSheetParticle {
        private BasinFlameParticle(ClientLevel level, double x, double y, double z,
                                  double dx, double dy, double dz, SpriteSet sprites) {
            super(level, x, y, z);
            // Bias the packet's symmetric spread upward while keeping a few flatter trajectories.
            double rise = Mth.clamp(0.104D + dy * 0.70D, 0.018D, 0.24D);
            setParticleSpeed(dx * 0.60D, rise, dz * 0.60D);
            gravity = GRAVITY;
            friction = 0.96F;
            lifetime = 14 + random.nextInt(8);
            pickSprite(sprites);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
        }

        @Override
        public float getQuadSize(float partialTick) {
            float progress = (age + partialTick) / lifetime;
            return quadSize * (1.0F - 0.5F * progress * progress);
        }

        @Override
        protected int getLightColor(float partialTick) {
            return LightTexture.FULL_BRIGHT;
        }
    }
}
