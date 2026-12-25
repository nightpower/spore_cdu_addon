package com.Harbinger.sporeaddon.util;

import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.sporeaddon.AddonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** An explosion of snow: breaks nothing, cleans infected blocks and cures or kills infected mobs. */
public final class SnowBurst {
    private SnowBurst() {}

    public static void explode(ServerLevel level, Vec3 center, int radius) {
        double radiusSqr = radius * radius;

        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class,
                AABB.ofSize(center, radius * 2, radius * 2, radius * 2), SporeMobs::isSpore)) {
            if (entity.isAlive() && entity.getBoundingBox().distanceToSqr(center) <= radiusSqr
                    && !tryCure(level, entity)) {
                SporeMobs.purge(entity);
            }
        }

        BlockPos middle = BlockPos.containing(center);
        // From the bottom up, so that snow is laid on blocks that are already clean
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos pos = middle.offset(x, y, z);
                    double distanceSqr = pos.getCenter().distanceToSqr(center);
                    if (distanceSqr > radiusSqr || !level.isLoaded(pos)) continue;
                    InfectionCleaner.cleanFully(level, pos, true);
                    layFreshSnow(level, pos, distanceSqr < radiusSqr / 4 ? 2 : 1);
                }
            }
        }

        level.sendParticles(ParticleTypes.EXPLOSION, center.x, center.y, center.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SNOWFLAKE, center.x, center.y, center.z, 120, radius / 2.0, radius / 2.0, radius / 2.0, 0.1);
        level.sendParticles(ParticleTypes.ITEM_SNOWBALL, center.x, center.y, center.z, 40, radius / 3.0, radius / 3.0, radius / 3.0, 0.2);
        level.playSound(null, middle, SoundEvents.POWDER_SNOW_BREAK, SoundSource.BLOCKS, 2.0F, 0.7F);
        level.playSound(null, middle, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 1.0F, 0.6F);
    }

    private static void layFreshSnow(ServerLevel level, BlockPos pos, int layers) {
        if (!level.getBlockState(pos).isAir()) return;
        BlockState snow = Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers);
        if (snow.canSurvive(level, pos)) level.setBlock(pos, snow, Block.UPDATE_ALL);
    }

    /** Spore remembers what an infected mob used to be. Mobs that were never anything else cannot be cured. */
    private static boolean tryCure(ServerLevel level, LivingEntity entity) {
        if (!(entity instanceof Infected infected) || SporeMobs.isBoss(entity)) return false;
        if (level.random.nextDouble() >= AddonConfig.CURE_CHANCE.get()) return false;

        String origin = infected.getOrigin();
        ResourceLocation id = origin == null || origin.isEmpty() ? null : ResourceLocation.tryParse(origin);
        if (id == null) return false;
        Entity cured = BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(type -> type.create(level)).orElse(null);
        if (!(cured instanceof Mob mob) || SporeMobs.isSpore(cured)) return false;

        mob.moveTo(infected.getX(), infected.getY(), infected.getZ(), infected.getYRot(), infected.getXRot());
        mob.setCustomName(infected.getCustomName());
        mob.setPersistenceRequired();
        if (!level.addFreshEntity(mob)) return false;
        infected.discard();
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, mob.getX(), mob.getY(0.5), mob.getZ(), 12, 0.4, 0.6, 0.4, 0);
        return true;
    }
}
