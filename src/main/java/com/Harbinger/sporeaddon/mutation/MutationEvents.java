package com.Harbinger.sporeaddon.mutation;

import com.Harbinger.Spore.Sentities.BaseEntities.Calamity;
import com.Harbinger.Spore.Sentities.BaseEntities.Hyper;
import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.SweepAttackEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Passive effects of the mutations. */
public final class MutationEvents {
    /** Mobs the vibration sense warns about, on top of Spore's hypers, calamities and bosses. */
    public static final TagKey<EntityType<?>> ELITE = TagKey.create(Registries.ENTITY_TYPE, id("elite"));

    private static final ResourceLocation WEAPON = id("mutated_arm");
    private static final ResourceLocation FURY = id("fury");
    private static final ResourceLocation CHITIN = id("chitin");
    private static final ResourceLocation SINEWS = id("sinews");
    private static final int SECOND = 20;
    private static final int NIGHT_VISION_TICKS = 300;

    private static final Map<ServerPlayer, MutationNetwork.Appearance> LAST_LOOK = new WeakHashMap<>();
    private static final Map<ServerPlayer, Map<UUID, Long>> FELT = new WeakHashMap<>();

    private MutationEvents() {}

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, path); }

    /** After everyone who changes loot. */
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onAbsorbedLoot(net.neoforged.neoforge.event.entity.living.LivingDropsEvent event) { Tentacle.onDrops(event); }

    /** The blast leaves its prey weak. Killed by an infected mob on the way, it would come back as one instead of being eaten. */
    @SubscribeEvent
    public static void onPreyHurt(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (!event.getEntity().level().isClientSide && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                && Tentacle.isDraggedByBurst(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        refreshAttributes(player);
        Tentacle.tick(player);
        com.Harbinger.sporeaddon.devourer.HungerBurst.tick(player);
        com.Harbinger.sporeaddon.mutation.skill.SkillEvents.tick(player);

        int phase = (player.tickCount + player.getId()) % SECOND;
        if (phase % 5 == 0) syncLook(player);
        if (phase != 0 || !player.isAlive() || player.isSpectator()) return;
        nightVision(player);
        regenerate(player);
        com.Harbinger.sporeaddon.devourer.Devourer.everySecond(player);
        feelVibrations(player);
    }

    /** Brings all attribute bonuses in line with the current mutations. Cheap when nothing changed. */
    public static void refreshAttributes(ServerPlayer player) {
        boolean cleaver = Mutations.isCleaverOut(player);
        int claws = player.getMainHandItem().isEmpty() ? Mutations.level(player, Mutation.CLAWS) : 0;
        double damage = 0;
        double speed = 0;
        if (cleaver) {
            damage = Cleaver.damage(Mutations.level(player, Mutation.CLEAVER_ARM), player.getHealth() / player.getMaxHealth())
                    - player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
            speed = MutationConfig.CLEAVER_SPEED.get() - player.getAttributeBaseValue(Attributes.ATTACK_SPEED);
        } else if (claws > 0) {
            damage = clawsBonus(claws, player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
            speed = MutationConfig.CLAWS_SPEED.get() - player.getAttributeBaseValue(Attributes.ATTACK_SPEED);
        }
        modify(player, Attributes.ATTACK_DAMAGE, WEAPON, damage, AttributeModifier.Operation.ADD_VALUE);
        modify(player, Attributes.ATTACK_SPEED, WEAPON, speed, AttributeModifier.Operation.ADD_VALUE);
        modify(player, Attributes.ENTITY_INTERACTION_RANGE, WEAPON, cleaver ? MutationConfig.CLEAVER_REACH.get() : 0, AttributeModifier.Operation.ADD_VALUE);

        // On top of everything else, the arm above included
        modify(player, Attributes.ATTACK_DAMAGE, FURY, com.Harbinger.sporeaddon.devourer.Devourer.weaponBonus(player),
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

        boolean chitin = !MutationConfig.CHITIN_NEEDS_NO_ARMOR.get() || !wearsArmor(player);
        modify(player, Attributes.ARMOR, CHITIN, chitin ? Mutations.level(player, Mutation.CHITIN) * MutationConfig.CHITIN_ARMOR.get() : 0,
                AttributeModifier.Operation.ADD_VALUE);

        boolean sinews = Mutations.has(player, Mutation.SINEWS);
        double height = MutationConfig.SINEWS_JUMP.get();
        modify(player, Attributes.MOVEMENT_SPEED, SINEWS, sinews ? MutationConfig.SINEWS_SPEED.get() : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        modify(player, Attributes.JUMP_STRENGTH, SINEWS, sinews ? jumpBonus(height) : 0, AttributeModifier.Operation.ADD_VALUE);
        modify(player, Attributes.SAFE_FALL_DISTANCE, SINEWS, sinews ? height : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    /** What the claws add to a bare hand: the configured bonus at level 1, the configured total at the last level. */
    public static double clawsBonus(int level, double bareHand) {
        return Cleaver.scale(level, Mutation.CLAWS.maxLevel, MutationConfig.CLAWS_BONUS.get(), MutationConfig.CLAWS_MAX_DAMAGE.get() - bareHand);
    }

    private static boolean wearsArmor(Player player) {
        for (var stack : player.getArmorSlots()) if (!stack.isEmpty()) return true;
        return false;
    }

    private static void modify(Player player, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier current = instance.getModifier(id);
        if (amount == 0) {
            if (current != null) instance.removeModifier(id);
        } else if (current == null || current.amount() != amount) {
            instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }

    private static double cachedHeight = -1;
    private static double cachedBonus;

    /** Extra take-off speed for the wanted extra height, found by trying it out against vanilla gravity and drag. */
    static double jumpBonus(double extraHeight) {
        if (extraHeight == cachedHeight) return cachedBonus;
        double base = Attributes.JUMP_STRENGTH.value().getDefaultValue();
        double wanted = jumpHeight(base) + extraHeight;
        double low = 0;
        double high = 10;
        for (int i = 0; i < 40; i++) {
            double middle = (low + high) / 2;
            if (jumpHeight(base + middle) < wanted) low = middle;
            else high = middle;
        }
        cachedBonus = high;
        cachedHeight = extraHeight;
        return high;
    }

    static double jumpHeight(double speed) {
        double height = 0;
        while (speed > 0) {
            height += speed;
            speed = (speed - 0.08) * 0.98;
        }
        return height;
    }

    private static void nightVision(ServerPlayer player) {
        MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
        // Ours is ambient, without particles and short. Anything else was drunk or given and stays untouched
        boolean ours = current != null && current.isAmbient() && !current.isVisible() && current.getDuration() <= NIGHT_VISION_TICKS;
        if (Mutations.has(player, Mutation.FACET_VISION)) {
            // Below ten seconds the screen starts to flicker
            if (current == null || ours && current.getDuration() < NIGHT_VISION_TICKS - 40) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, NIGHT_VISION_TICKS, 0, true, false, false));
            }
        } else if (ours) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    public static void regenerate(ServerPlayer player) {
        if (!Mutations.has(player, Mutation.REGENERATION) || player.getHealth() >= player.getMaxHealth()
                || player.getFoodData().getFoodLevel() <= MutationConfig.REGENERATION_MIN_FOOD.get()) return;
        float amount = MutationConfig.REGENERATION_PER_SECOND.get().floatValue();
        player.heal(amount);
        player.causeFoodExhaustion(amount * MutationConfig.REGENERATION_EXHAUSTION.get().floatValue());
    }

    public static boolean isElite(Mob mob) {
        return mob instanceof Hyper || mob instanceof Calamity || mob.getType().is(ELITE) || SporeMobs.isSpore(mob) && SporeMobs.isBoss(mob);
    }

    private static void feelVibrations(ServerPlayer player) {
        if (!Mutations.has(player, Mutation.VIBRATION_SENSE)) return;
        long now = player.level().getGameTime();
        Map<UUID, Long> felt = FELT.computeIfAbsent(player, key -> new HashMap<>());
        felt.values().removeIf(until -> until <= now);

        double radius = MutationConfig.VIBRATION_RADIUS.get();
        Mob nearest = null;
        for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(radius),
                mob -> mob.isAlive() && isElite(mob) && mob.distanceTo(player) <= radius && !felt.containsKey(mob.getUUID()))) {
            felt.put(mob.getUUID(), now + MutationConfig.VIBRATION_REPEAT.get());
            if (nearest == null || mob.distanceToSqr(player) < nearest.distanceToSqr(player)) nearest = mob;
        }
        if (nearest == null) return;
        player.displayClientMessage(Component.translatable("message.sporeaddon.vibration",
                nearest.getDisplayName(), Math.round(nearest.distanceTo(player)), arrow(player, nearest)), true);
        player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 0.8F);
    }

    /** Direction to the mob relative to where the player looks. */
    private static String arrow(Player player, LivingEntity target) {
        double yaw = Math.toDegrees(Math.atan2(player.getX() - target.getX(), target.getZ() - player.getZ()));
        int side = Math.floorMod(Math.round(Mth.wrapDegrees((float) yaw - player.getYRot()) / 45), 8);
        return String.valueOf("↑↗→↘↓↙←↖".charAt(side));
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        // Health may have changed since the last tick and the cleaver depends on it
        if (event.getEntity() instanceof ServerPlayer player) refreshAttributes(player);
    }

    @SubscribeEvent
    public static void onSweep(SweepAttackEvent event) {
        Player player = event.getEntity();
        // The same rules as for a sword, only without a sword in the hand
        if (Mutations.isCleaverOut(player) && player.getAttackStrengthScale(0.5F) > 0.9F && player.onGround() && !player.isSprinting()) {
            event.setSweeping(true);
        }
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) return;
        LivingEntity victim = event.getEntity();
        DamageSource source = event.getSource();
        if (source.is(DamageTypes.PLAYER_ATTACK) && source.getDirectEntity() instanceof ServerPlayer player && player != victim) {
            if (Mutations.has(player, Mutation.ACID_GLANDS)) {
                victim.addEffect(new MobEffectInstance(Seffects.CORROSION, MutationConfig.ACID_DURATION.get(), MutationConfig.ACID_AMPLIFIER.get()), player);
            }
            if (Mutations.has(player, Mutation.VAMPIRIC_TENDRILS)) {
                player.heal((float) Math.min(MutationConfig.VAMPIRIC_CAP.get(), event.getNewDamage() * MutationConfig.VAMPIRIC_SHARE.get()));
            }
        }
        if (victim instanceof ServerPlayer player && Mutations.has(player, Mutation.SPINES)) prick(player, source);
    }

    /** Answers a melee hit. Thorns do not answer thorns, or two spined players would never stop. */
    private static void prick(ServerPlayer player, DamageSource source) {
        if (source.is(DamageTypes.THORNS) || source.getDirectEntity() != source.getEntity()
                || !(source.getEntity() instanceof LivingEntity attacker) || attacker == player || !attacker.isAlive()) return;
        attacker.hurt(player.damageSources().thorns(player), MutationConfig.SPINES_DAMAGE.get().floatValue());
        poison(attacker, player, MutationConfig.SPINES_DURATION.get(), MutationConfig.SPINES_AMPLIFIER.get());
    }

    /** Poison, or decay for those that poison does not work on. */
    private static void poison(LivingEntity target, ServerPlayer by, int duration, int amplifier) {
        if (duration <= 0) return;
        MobEffectInstance effect = new MobEffectInstance(MobEffects.POISON, duration, amplifier);
        target.addEffect(target.canBeAffected(effect) ? effect : new MobEffectInstance(MobEffects.WITHER, duration, amplifier), by);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !MutationAbilities.isReady(player, Mutation.SPORE_SHIELD)) return;
        event.setCanceled(true);
        player.setHealth(1);
        Mutations.setState(player, Mutations.state(player)
                .withReadyAt(Mutation.SPORE_SHIELD.id, player.level().getGameTime() + MutationConfig.SHIELD_COOLDOWN.get()));
        releaseCloud(player);
        player.displayClientMessage(Component.translatable("message.sporeaddon.spore_shield"), true);
    }

    private static void releaseCloud(ServerPlayer player) {
        double radius = MutationConfig.SHIELD_RADIUS.get();
        for (LivingEntity near : player.serverLevel().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                near -> near != player && near.isAlive() && near.distanceTo(player) <= radius && !player.isAlliedTo(near))) {
            poison(near, player, MutationConfig.SHIELD_DURATION.get(), MutationConfig.SHIELD_AMPLIFIER.get());
        }
        if (radius >= 0.5) {
            // Without effects of its own: a real one would poison the player it has just saved
            AreaEffectCloud cloud = new AreaEffectCloud(player.level(), player.getX(), player.getY(), player.getZ());
            cloud.setOwner(player);
            cloud.setParticle(ParticleTypes.CRIMSON_SPORE);
            cloud.setRadius((float) radius);
            cloud.setWaitTime(0);
            cloud.setDuration(60);
            player.level().addFreshEntity(cloud);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 1.5F, 0.5F);
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !Mutations.has(player, Mutation.SPORE_SHIELD)) return;
        int cooldown = MutationConfig.SHIELD_COOLDOWN.get();
        long left = Mutations.state(player).remaining(Mutation.SPORE_SHIELD.id, player.level().getGameTime());
        if (left > 0 && cooldown - left < MutationConfig.SHIELD_GRACE.get()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && Mutations.has(player, Mutation.WINGS)) {
            event.setDamageMultiplier((float) (event.getDamageMultiplier() * (1 - MutationConfig.WINGS_FALL_REDUCTION.get())));
        }
    }

    private static void syncLook(ServerPlayer player) {
        MutationNetwork.Appearance look = MutationNetwork.Appearance.of(player);
        if (look.equals(LAST_LOOK.put(player, look)) || player.connection == null) return;
        PacketDistributor.sendToPlayersTrackingEntity(player, look);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer seen && event.getEntity() instanceof ServerPlayer viewer && viewer.connection != null) {
            PacketDistributor.sendToPlayer(viewer, MutationNetwork.Appearance.of(seen));
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && !AddonConfig.KEEP_ON_DEATH.get() && event.getEntity() instanceof ServerPlayer player) {
            Mutations.setState(player, MutationState.NONE);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { resync(event); }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) { resync(event); }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) { resync(event); }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Tentacle.forget(player);
        com.Harbinger.sporeaddon.devourer.HungerBurst.forget(player);
        com.Harbinger.sporeaddon.mutation.skill.SkillEvents.forget(player);
    }

    private static void resync(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Mutations.syncState(player);
    }
}
