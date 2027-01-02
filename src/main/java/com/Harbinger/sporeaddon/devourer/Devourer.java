package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.Spore.Sentities.BaseEntities.Calamity;
import com.Harbinger.sporeaddon.AddonAttachments;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.Harbinger.sporeaddon.mutation.skill.SkillConfig;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Comparator;
import java.util.List;

/** Hunger, meals and the damage bonus. The tentacles themselves are those of the absorption branch. */
public final class Devourer {
    public static final TagKey<EntityType<?>> SEED_BOSSES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "hunger_seed_bosses"));
    private static final int SECOND = 20;
    /** About 45 degrees to each side of the crosshair. */
    private static final double AIM = 0.7;

    private Devourer() {}

    public static DevourerState get(Player player) { return player.getData(AddonAttachments.DEVOURER.get()); }

    public static void set(ServerPlayer player, DevourerState state) {
        player.setData(AddonAttachments.DEVOURER.get(), state);
    }

    public static void sync(ServerPlayer player) {
        if (player.connection == null) return;
        DevourerState state = get(player);
        PacketDistributor.sendToPlayer(player, new DevourerNetwork.Sync((float) state.hunger(), (float) storedBonus(player),
                isDivine(player) ? state.nextExpiry() : 0, isFedEnough(state), (float) state.charge()));
    }

    // --- Hunger ---

    /** The burst lives on a charge of its own and the offspring is paid for each time. Both do not make the player hungrier. */
    private static boolean makesHungry(Mutation mutation) { return mutation.isDevourer() && mutation != Mutation.HUNGER_BURST && mutation != Mutation.OFFSPRING; }

    /** Levels of the whole branch, the first one included, the burst and the offspring not. */
    public static int levels(SymbiosisData data) {
        int sum = 0;
        for (Mutation mutation : Mutation.values()) if (makesHungry(mutation)) sum += data.mutationLevel(mutation.id);
        return sum;
    }

    private static int allLevels() {
        int sum = 0;
        for (Mutation mutation : Mutation.values()) if (makesHungry(mutation)) sum += mutation.maxLevel;
        return sum;
    }

    /** How fast the bar empties, 1 is normal. Power makes it faster, digestion slower. */
    public static double hungerSpeed(SymbiosisData data) {
        int levels = levels(data), all = allLevels();
        double r4 = DevourerConfig.RISK_4.get(), r8 = DevourerConfig.RISK_8.get(), rAll = DevourerConfig.RISK_ALL.get();
        double risk = levels <= 4 ? r4 * Math.max(0, levels - 1) / 3 : levels <= 8 ? r4 + (r8 - r4) * (levels - 4) / 4
                : r8 + (rAll - r8) * Math.min(1, (levels - 8.0) / (all - 8));
        int digestion = data.mutationLevel(Mutation.DIGESTION.id);
        return (1 + risk) * (digestion >= 3 ? DevourerConfig.DIGESTION_3.get() : digestion >= 1 ? DevourerConfig.DIGESTION_1.get() : 1);
    }

    static boolean isFedEnough(DevourerState state) { return state.hunger() >= DevourerConfig.LOW_HUNGER.get(); }

    /** Once a second for every living player. */
    public static void everySecond(ServerPlayer player) {
        DevourerState state = get(player);
        if (!Mutations.has(player, Mutation.DEVOURER)) {
            // Whoever is cured and infected again starts with a full stomach
            if (state != DevourerState.NONE) set(player, DevourerState.NONE);
            return;
        }
        state = state.advance(SECOND);
        if (!isDivine(player)) state = state.withFury(state.fury() - DevourerConfig.FURY_DECAY.get() / 60);
        boolean hungry = !player.isCreative()
                && (DevourerConfig.DRAIN_IN_PEACEFUL.get() || player.level().getDifficulty() != Difficulty.PEACEFUL);
        if (hungry) state = state.withHunger(state.hunger() - hungerSpeed(Symbiosis.get(player)) / (DevourerConfig.FULL_MINUTES.get() * 60));
        set(player, state);
        sync(player);
        if (!hungry) return;
        if (state.hunger() <= 0) {
            Starvation.transform(player);
        } else if (!isFedEnough(state)) {
            // The heart beats faster the closer the end is
            int pause = state.hunger() < 0.08 ? 1 : state.hunger() < 0.16 ? 2 : 4;
            if (state.clock() / SECOND % pause == 0) player.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.2F, 0.7F);
        }
    }

    // --- Grip ---

    public static double range(Player player) {
        int grip = Mutations.level(player, Mutation.GRIP);
        return DevourerConfig.RANGE.get() + (grip >= 1 ? 1 : 0) + (grip >= 3 ? 1 : 0);
    }

    /** All tentacles together, they share the mobs. */
    public static int tentacles(Player player) { return 2 + Math.max(0, Mutations.level(player, Mutation.GRIP) - 1); }

    /** Whether the mob is food at all, no matter how healthy it is. */
    public static boolean isEdible(Mob mob) {
        if (!mob.isAlive() || mob.isInvulnerable() || mob instanceof Calamity || mob.getTags().contains("boss")
                || mob.getType().is(Tags.EntityTypes.BOSSES) || mob.getType().is(SEED_BOSSES)) return false;
        if (mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null) return false;
        return !BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals(SporeAddon.MODID);
    }

    public static boolean isWeakEnough(Player player, Mob mob) {
        if (Mandara.isOwnedBy(mob, player)) return true;
        if (!Food.isHostile(mob) && mob.getMaxHealth() <= DevourerConfig.STRONG_PEACEFUL_HEALTH.get()) return true;
        return mob.getHealth() < mob.getMaxHealth() * DevourerConfig.threshold(Mutations.level(player, Mutation.GRIP));
    }

    /** Edible mobs in reach in front of the player, the one closest to the crosshair first. Healthy ones are included. */
    public static List<Mob> inReach(Player player) {
        double range = range(player);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(range),
                        mob -> isEdible(mob) && (!Mandara.isFlowered(mob) || Mandara.isOwnedBy(mob, player)) && mob.getBoundingBox().distanceToSqr(eye) <= range * range
                                && aim(eye, look, mob) > AIM && player.hasLineOfSight(mob))
                // The player's own fighters only if there is nothing else
                .stream().sorted(Comparator.<Mob, Boolean>comparing(Mandara::isFlowered).thenComparingDouble(mob -> -aim(eye, look, mob))).toList();
    }

    private static double aim(Vec3 eye, Vec3 look, Mob mob) {
        // Something that stands right in front of the player is hit even if its middle is far below the crosshair
        if (mob.getBoundingBox().clip(eye, eye.add(look.scale(16))).isPresent()) return 1;
        return mob.getBoundingBox().getCenter().subtract(eye).normalize().dot(look);
    }

    // --- Meals ---

    /** Everything a mob gives besides DNA. Called before the mob is removed. */
    public static void eat(ServerPlayer player, Mob mob) {
        Food food = Food.of(mob);
        int digestion = Mutations.level(player, Mutation.DIGESTION);
        DevourerState state = get(player);
        double share = Mandara.isFlowered(mob) ? SkillConfig.MANDARA_SATIETY.get() : 1;
        state = state.withHunger(state.hunger() + share * food.satiety() * (digestion >= 2 ? 1 + DevourerConfig.DIGESTION_SATIETY.get() : 1));
        if (isDivine(player)) {
            state = state.withStack(food.fury(), DevourerConfig.DIVINE_MINUTES.get() * 60 * SECOND);
        } else if (Mutations.has(player, Mutation.FURY)) {
            state = state.withFury(Math.min(DevourerConfig.furyCap(Mutations.level(player, Mutation.FURY)), state.fury() + food.fury()));
        }
        set(player, state);
        if (digestion >= 2) player.heal(DevourerConfig.DIGESTION_HEAL.get().floatValue());
        LivingRepair.repair(player, food);
        Symbiosis.addOverload(player, DevourerConfig.OVERLOAD.get());
        sync(player);
    }

    // --- Fury ---

    public static boolean isDivine(Player player) { return Mutations.has(player, Mutation.DIVINE_HUNGER); }

    /** The collected bonus, even while hunger keeps it from working. */
    public static double storedBonus(Player player) {
        DevourerState state = get(player);
        if (isDivine(player)) {
            double cap = DevourerConfig.DIVINE_CAP.get();
            return cap > 0 ? Math.min(cap, state.stackBonus()) : state.stackBonus();
        }
        return Math.min(state.fury(), DevourerConfig.furyCap(Mutations.level(player, Mutation.FURY)));
    }

    /** The bonus that works right now, 0.5 is half as much damage on top. */
    public static double activeBonus(Player player) {
        return Mutations.has(player, Mutation.DEVOURER) && isFedEnough(get(player)) ? storedBonus(player) : 0;
    }

    /** The bonus for what the player attacks with at the moment. */
    public static double weaponBonus(Player player) {
        double bonus = activeBonus(player);
        if (bonus <= 0) return 0;
        var weapon = player.getMainHandItem();
        boolean mutated = weapon.isEmpty() ? Mutations.isCleaverOut(player) || Mutations.has(player, Mutation.CLAWS)
                : LivingRepair.isSporeWeapon(weapon) || Infection.isInfected(weapon);
        return mutated ? bonus : 0;
    }
}
