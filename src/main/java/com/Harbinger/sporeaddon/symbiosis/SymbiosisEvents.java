package com.Harbinger.sporeaddon.symbiosis;

import com.Harbinger.Spore.Sentities.BaseEntities.UtilityEntity;
import com.Harbinger.Spore.Sentities.FoliageSpread;
import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class SymbiosisEvents {
    private static final TagKey<Block> FUNGAL_BLOCKS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("spore", "fungal_blocks"));
    private static final FoliageSpread SPREADER = new FoliageSpread() {};

    private static final int SECOND = 20;
    private static final double MAX_AGGRO_DISTANCE = 96;
    private static final double SPREAD_DISTANCE = 16;
    private static final int AREA_SAMPLES = 16;
    private static final int AREA_SAMPLES_NEEDED = 4;

    private SymbiosisEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        // Once a second, and not for every player on the same tick
        if ((player.tickCount + player.getId()) % SECOND != 0) return;
        if (!player.isAlive() || player.isCreative() || player.isSpectator()) return;

        if (Symbiosis.isSymbiote(player)) {
            if (AddonConfig.OVERLOAD_PER_SECOND.get() > 0 && isInInfectedArea(player)) {
                Symbiosis.addOverload(player, AddonConfig.OVERLOAD_PER_SECOND.get());
            }
            attractSporeMobs(player);
        } else {
            tickContact(player);
        }
    }

    private static void tickContact(ServerPlayer player) {
        int needed = AddonConfig.CONTACT_INFECTION_SECONDS.get() * SECOND;
        if (needed == 0) return;

        int before = Symbiosis.get(player).contactTicks();
        boolean touching = isTouchingBiomass(player);
        if (!touching && before == 0) return;

        int after = Math.max(0, touching ? before + SECOND : before - SECOND * 2);
        if (after >= needed) {
            Symbiosis.infect(player);
            return;
        }
        Symbiosis.setContactTicks(player, after);
        if (touching && after >= needed / 2) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.symbiosis.contact")
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
        }
    }

    private static boolean isTouchingBiomass(ServerPlayer player) {
        return player.level().getBlockState(player.getOnPos()).is(FUNGAL_BLOCKS)
                || player.level().getBlockState(player.blockPosition()).is(FUNGAL_BLOCKS);
    }

    private static boolean isInInfectedArea(ServerPlayer player) {
        if (isTouchingBiomass(player)) return true;
        RandomSource random = player.getRandom();
        int found = 0;
        for (int i = 0; i < AREA_SAMPLES; i++) {
            BlockPos pos = player.blockPosition().offset(
                    random.nextInt(13) - 6, random.nextInt(4) - 3, random.nextInt(13) - 6);
            if (player.level().isLoaded(pos) && player.level().getBlockState(pos).is(FUNGAL_BLOCKS)
                    && ++found >= AREA_SAMPLES_NEEDED) return true;
        }
        return false;
    }

    /** Idle Spore mobs notice a symbiote from beyond their normal follow range. */
    public static void attractSporeMobs(ServerPlayer player) {
        double multiplier = AddonConfig.AGGRO_RANGE_MULTIPLIER.get();
        if (multiplier <= 1 || !player.canBeSeenAsEnemy()) return;
        if (com.Harbinger.sporeaddon.mutation.Mutations.isMasked(player)) return;

        for (UtilityEntity mob : player.serverLevel().getEntitiesOfClass(UtilityEntity.class,
                player.getBoundingBox().inflate(MAX_AGGRO_DISTANCE))) {
            LivingEntity target = mob.getTarget();
            if (target != null && target.isAlive()) continue;
            if (mob.isNoAi() || mob.getAttribute(Attributes.FOLLOW_RANGE) == null) continue;
            double range = Math.min(MAX_AGGRO_DISTANCE, mob.getAttributeValue(Attributes.FOLLOW_RANGE) * multiplier);
            if (mob.distanceToSqr(player) > range * range) continue;
            if (AddonConfig.AGGRO_NEEDS_SIGHT.get() && !mob.getSensing().hasLineOfSight(player)) continue;
            mob.setTarget(player);
        }
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getSource().getEntity() == null || !SporeMobs.isSpore(event.getSource().getEntity())) return;
        SymbiosisData data = Symbiosis.get(player);
        if (!data.symbiote()) return;

        double bonus = Mth.lerp(data.overload() / SymbiosisData.MAX_OVERLOAD,
                AddonConfig.DAMAGE_BONUS_MIN.get(), AddonConfig.DAMAGE_BONUS_MAX.get());
        event.setAmount((float) (event.getAmount() * (1 + bonus)));
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0) {
            Symbiosis.addOverload(player, AddonConfig.OVERLOAD_PER_HIT.get());
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead instanceof Player || !(dead.level() instanceof ServerLevel level)) return;
        if (event.getSource().getEntity() == null || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        if (level.random.nextDouble() >= AddonConfig.SPREAD_CHANCE.get()) return;

        for (ServerPlayer player : level.players()) {
            if (Symbiosis.isSymbiote(player) && player.distanceToSqr(dead) <= SPREAD_DISTANCE * SPREAD_DISTANCE) {
                SPREADER.SpreadInfection(level, AddonConfig.SPREAD_RADIUS.get(), dead.blockPosition());
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getEntity() instanceof ServerPlayer player)) return;
        SymbiosisData data = Symbiosis.get(event.getOriginal());
        Symbiosis.set(player, AddonConfig.KEEP_ON_DEATH.get() ? data.withOverload(0).withContactTicks(0) : SymbiosisData.NONE);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { resync(event); }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) { resync(event); }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) { resync(event); }

    private static void resync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Symbiosis.sync(player);
    }
}
