package com.Harbinger.sporeaddon.protection;

import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

import java.util.List;

/** What the protective building blocks of every shape have in common. */
public interface Protective {
    ResourceKey<DamageType> PURIFIED =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "purified"));
    int HURT_INTERVAL = 20;

    enum Tier {
        STERILE(0), REINFORCED(30), PURIFYING(50);

        /** Hardness for a player with the right pickaxe. For everything else the block cannot be broken. 0 means an ordinary block. */
        private final float hardness;

        Tier(float hardness) { this.hardness = hardness; }

        public boolean unbreakable() { return hardness > 0; }
    }

    Tier tier();

    static BlockBehaviour.Properties properties(Tier tier) {
        BlockBehaviour.Properties properties = BlockBehaviour.Properties.of().requiresCorrectToolForDrops();
        if (!tier.unbreakable()) return properties.strength(2, 6).sound(SoundType.DEEPSLATE_TILES);
        // Mobs, drills and cannons ask for the hardness, and a negative one means bedrock to them
        properties.strength(-1, 3_600_000).pushReaction(PushReaction.BLOCK).sound(SoundType.NETHERITE_BLOCK);
        return tier == Tier.PURIFYING ? properties.lightLevel(state -> 7) : properties;
    }

    /** How fast a player takes an unbreakable block back, only with the right pickaxe. */
    default float strongDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return player.hasCorrectToolForDrops(state, player.level(), pos) ? player.getDigSpeed(state, pos) / tier().hardness / 30 : 0;
    }

    /** Call every tick for whatever stands on the block. */
    default void burn(Level level, Entity entity) {
        if (tier() == Tier.PURIFYING && level instanceof ServerLevel server && entity instanceof LivingEntity mob
                && (level.getGameTime() + mob.getId()) % HURT_INTERVAL == 0 && SporeMobs.isSpore(mob)) {
            purify(server, mob);
        }
    }

    static void purify(ServerLevel level, LivingEntity mob) {
        double part = SporeMobs.isBoss(mob) ? ProtectionConfig.BOSS_DAMAGE.get() : ProtectionConfig.DAMAGE.get();
        if (part <= 0) return;
        mob.hurt(level.damageSources().source(PURIFIED), (float) Math.max(1, mob.getMaxHealth() * part));
        level.sendParticles(ParticleTypes.WHITE_ASH, mob.getX(), mob.getY(0.5), mob.getZ(), 12, mob.getBbWidth() / 2, mob.getBbHeight() / 3, mob.getBbWidth() / 2, 0);
        level.sendParticles(ParticleTypes.SMALL_FLAME, mob.getX(), mob.getY() + 0.1, mob.getZ(), 6, mob.getBbWidth() / 2, 0.05, mob.getBbWidth() / 2, 0.01);
    }

    /** @param walkable whether a mob can stand on this shape */
    default void describe(List<Component> lines, boolean walkable) {
        if (AddonConfig.SPEC.isLoaded()) {
            lines.add(Component.translatable("tooltip.sporeaddon.protective.area", ProtectionConfig.side(tier()), ProtectionConfig.up(tier()))
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable(tier().unbreakable() ? "tooltip.sporeaddon.protective.unbreakable" : "tooltip.sporeaddon.protective.weak")
                .withStyle(ChatFormatting.GRAY));
        if (walkable && tier() == Tier.PURIFYING) {
            lines.add(Component.translatable("tooltip.sporeaddon.protective.purifying").withStyle(ChatFormatting.RED));
        }
    }
}
