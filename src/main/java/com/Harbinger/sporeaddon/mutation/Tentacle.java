package com.Harbinger.sporeaddon.mutation;

import com.Harbinger.sporeaddon.devourer.Devourer;
import com.Harbinger.sporeaddon.devourer.DevourerConfig;
import com.Harbinger.sporeaddon.devourer.Food;
import com.Harbinger.sporeaddon.devourer.HungerBurst;
import com.Harbinger.sporeaddon.mutation.mixin.DeathLootInvoker;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The absorbing tentacles: grab the mob in front of a player with empty hands, drag it in and turn it into DNA. */
public final class Tentacle {
    /** Set while the loot of an absorbed mob is worked out. */
    @Nullable
    private static ServerPlayer eater;
    @Nullable
    private static LivingEntity eaten;

    private static final class Grab {
        final Mob target;
        /** Food of a devourer instead of a source of DNA only. */
        final boolean devour;
        /** The tick at which the mob tears itself free, 0 if it does not. */
        final int escapeAt;
        /** Farther away than this from the player the tentacle tears, 0 for the usual reach. */
        double tearsAt;
        int ticksLeft;

        Grab(Mob target, int ticks, boolean devour, int escapeAt) {
            this.target = target;
            this.ticksLeft = ticks;
            this.devour = devour;
            this.escapeAt = escapeAt;
        }
    }

    private static final int TENTACLES = 6;
    private static final Map<ServerPlayer, List<Grab>> GRABS = new WeakHashMap<>();

    private Tentacle() {}

    /** The mob the tentacle would take. Runs on both sides: on the client only to decide whether to ask the server. */
    @Nullable
    public static Mob findTarget(Player player) {
        if (!Mutations.has(player, Mutation.TENTACLE) || Mutations.isCleaverOut(player)
                || !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty()) return null;
        double range = MutationConfig.TENTACLE_RANGE.get();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        HitResult wall = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                entity -> !entity.isSpectator() && entity.isPickable(), range * range);
        return hit != null && hit.getEntity() instanceof Mob mob && canAbsorb(player, mob) ? mob : null;
    }

    public static boolean canAbsorb(Player player, Mob mob) {
        if (!mob.isAlive() || mob.isInvulnerable() || mob.getHealth() > MutationConfig.TENTACLE_MAX_HEALTH.get()) return false;
        if (SporeMobs.isBoss(mob) || mob.getType().is(Tags.EntityTypes.BOSSES)) return false;
        if (mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null || Mandara.isFlowered(mob)) return false;
        return mob instanceof Enemy || SporeMobs.isSpore(mob) || player.isShiftKeyDown() || !MutationConfig.TENTACLE_SNEAK_FOR_PEACEFUL.get();
    }

    public static boolean grab(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.TENTACLE) || GRABS.containsKey(player)) return false;
        Mob target = findTarget(player);
        // Lets protection mods forbid it the way they forbid a hit
        if (target == null || !CommonHooks.onPlayerAttackTarget(player, target)) return false;
        int ticks = MutationConfig.TENTACLE_PULL.get();
        MutationAbilities.spend(player, Mutation.TENTACLE, MutationConfig.TENTACLE_COOLDOWN.get());
        start(player, List.of(new Grab(target, ticks, false, 0)), ticks, TENTACLES);
        return true;
    }

    /** Asked for again and again while the key is held. */
    public static boolean devour(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.DEVOURER) || GRABS.containsKey(player)) return false;
        int grip = Mutations.level(player, Mutation.GRIP);
        List<Mob> near = Devourer.inReach(player);
        List<Mob> prey = near.stream().filter(mob -> Devourer.isWeakEnough(player, mob)).limit(grip >= 3 ? 2 : 1)
                .filter(mob -> CommonHooks.onPlayerAttackTarget(player, mob)).toList();
        if (prey.isEmpty()) {
            if (!near.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.sporeaddon.devourer.too_healthy",
                        Math.round(DevourerConfig.threshold(grip) * 100)), true);
            }
            return false;
        }
        int ticks = DevourerConfig.PULL.get();
        List<Grab> grabs = new ArrayList<>();
        for (Mob mob : prey) {
            boolean escapes = grip < 2 && Food.of(mob).ordinal() >= Food.HOSTILE.ordinal()
                    && player.getRandom().nextDouble() < DevourerConfig.ESCAPE_CHANCE.get();
            grabs.add(new Grab(mob, ticks, true, escapes ? Math.max(1, ticks / 3) : 0));
        }
        start(player, grabs, ticks, Devourer.tentacles(player) / prey.size());
        return true;
    }

    /** On the way into the mouth after a burst. */
    static boolean isDraggedByBurst(LivingEntity mob) {
        for (List<Grab> grabs : GRABS.values()) for (Grab grab : grabs) if (grab.target == mob && grab.tearsAt > 0) return true;
        return false;
    }

    public static boolean isGrabbing(ServerPlayer player) { return GRABS.containsKey(player); }

    /** Tentacles to all sides at once. The nearest mobs are eaten first, one after another. */
    public static void burst(ServerPlayer player, List<Mob> prey, double radius) {
        if (prey.isEmpty()) return;
        List<Grab> grabs = new ArrayList<>();
        for (Mob mob : prey) {
            int ticks = DevourerConfig.PULL.get() + (int) mob.distanceTo(player) + grabs.size() / 2;
            Grab grab = new Grab(mob, ticks, true, 0);
            grab.tearsAt = radius * 2;
            grabs.add(grab);
            show(player, mob, ticks, prey.size() > 8 ? 1 : 2, true);
        }
        GRABS.put(player, grabs);
    }

    private static void start(ServerPlayer player, List<Grab> grabs, int ticks, int tentacles) {
        GRABS.put(player, new ArrayList<>(grabs));
        for (Grab grab : grabs) show(player, grab.target, ticks, tentacles);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.PLAYERS, 1, 0.5F);
    }

    /** The key was released before the mob was eaten. */
    public static void letGo(ServerPlayer player) {
        List<Grab> grabs = GRABS.get(player);
        // A burst does not wait for a key
        if (grabs == null || !grabs.getFirst().devour || grabs.getFirst().tearsAt > 0) return;
        GRABS.remove(player);
        for (Grab grab : grabs) show(player, grab.target, 0, 0);
    }

    public static void tick(ServerPlayer player) {
        List<Grab> grabs = GRABS.get(player);
        if (grabs == null) return;
        boolean devour = grabs.getFirst().devour;
        grabs.removeIf(grab -> !pull(player, grab));
        if (!grabs.isEmpty()) return;
        GRABS.remove(player);
        // Counted from the end, so that a held key goes on to the next mob after a moment
        if (devour) MutationAbilities.startCooldown(player, Mutation.DEVOURER, DevourerConfig.COOLDOWN.get());
    }

    /** False once the mob is eaten, lost or free. */
    private static boolean pull(ServerPlayer player, Grab grab) {
        Mob target = grab.target;
        double limit = grab.tearsAt > 0 ? grab.tearsAt : (grab.devour ? Devourer.range(player) : MutationConfig.TENTACLE_RANGE.get()) * 2;
        boolean free = grab.escapeAt > 0 && grab.ticksLeft <= grab.escapeAt;
        if (free || !target.isAlive() || !player.isAlive() || target.level() != player.level() || target.distanceToSqr(player) > limit * limit) {
            show(player, target, 0, 0);
            if (free) {
                target.setDeltaMovement(target.position().subtract(player.position()).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.3, 0));
                target.hurtMarked = true;
                player.displayClientMessage(Component.translatable("message.sporeaddon.devourer.escaped", target.getDisplayName()), true);
            }
            return false;
        }
        Vec3 way = player.position().add(0, 0.5, 0).subtract(target.position());
        target.setDeltaMovement(way.scale(1.0 / Math.max(2, grab.ticksLeft)));
        target.hurtMarked = true;
        target.resetFallDistance();
        if (--grab.ticksLeft > 0) return true;
        // It may have healed on the way
        if (grab.devour && !Devourer.isWeakEnough(player, target)) {
            show(player, target, 0, 0);
            return false;
        }
        if (grab.devour) {
            // A burst must not pay for the next one
            if (grab.tearsAt == 0) HungerBurst.charge(player, target);
            swallow(player, target, player.getRandom());
        }
        else {
            HungerBurst.charge(player, target);
            absorb(player, target, player.getRandom());
        }
        return false;
    }

    private static void show(ServerPlayer player, Mob target, int ticks, int tentacles) { show(player, target, ticks, tentacles, false); }

    private static void show(ServerPlayer player, Mob target, int ticks, int tentacles, boolean burst) {
        if (player.connection == null) return;
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new MutationNetwork.TentacleShot(player.getId(), target.getId(), ticks, tentacles, burst));
    }

    static void forget(ServerPlayer player) { GRABS.remove(player); }

    /** Removes the mob, gives what it would have dropped and rolls for DNA. */
    public static void absorb(ServerPlayer player, LivingEntity target, RandomSource random) {
        if (Mutations.level(player, Mutation.TENTACLE) >= MutationConfig.TENTACLE_LOOT_LEVEL.get()) loot(player, target);
        com.Harbinger.sporeaddon.mutation.skill.FleshMemory.remember(player, target);
        remove(player, target);
        reward(player, random, MutationConfig.TENTACLE_BRANCH_CHANCE.get(), MutationConfig.TENTACLE_DNA_CHANCE.get());
    }

    private static void loot(ServerPlayer player, LivingEntity target) {
        // Experience and some of the loot are only for a mob that a player has killed
        target.setLastHurtByPlayer(player);
        eater = player;
        eaten = target;
        try {
            ((DeathLootInvoker) target).sporeaddon$dropAllDeathLoot(player.serverLevel(), player.damageSources().playerAttack(player));
        } finally {
            eater = null;
            eaten = null;
        }
    }

    /** The loot of an absorbed mob goes right into the inventory. What does not fit falls to the ground. */
    static void onDrops(LivingDropsEvent event) {
        ServerPlayer player = eater;
        if (player == null || event.getEntity() != eaten) return;
        event.getDrops().removeIf(drop -> {
            ItemStack stack = drop.getItem();
            store(player.getInventory(), stack);
            return stack.isEmpty();
        });
    }

    /** Never into the hand: the tentacles need it empty for the next mob. */
    private static void store(Inventory inventory, ItemStack stack) {
        while (!stack.isEmpty()) {
            int slot = inventory.getSlotWithRemainingSpace(stack);
            for (int i = 0; slot < 0 && i < inventory.items.size(); i++) {
                if (i != inventory.selected && inventory.items.get(i).isEmpty()) slot = i;
            }
            if (slot < 0 || !inventory.add(slot, stack)) return;
        }
    }

    /** A meal of a devourer: it feeds and may give DNA, but the mob is gone with everything it had. */
    public static void swallow(ServerPlayer player, Mob target, RandomSource random) {
        // Grown on the player's own flower, there is nothing new to learn from it
        boolean flowered = Mandara.isFlowered(target);
        Devourer.eat(player, target);
        if (flowered) {
            remove(player, target);
            return;
        }
        com.Harbinger.sporeaddon.mutation.skill.FleshMemory.remember(player, target);
        remove(player, target);
        double luck = Mutations.level(player, Mutation.DIGESTION) >= 3 ? DevourerConfig.DNA_BONUS.get() : 1;
        reward(player, random, DevourerConfig.ABSORPTION_CHANCE.get() * luck, DevourerConfig.DNA_CHANCE.get() * luck);
    }

    private static void remove(ServerPlayer player, LivingEntity target) {
        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE, target.getX(), target.getY(0.5), target.getZ(), 30, 0.4, 0.5, 0.4, 0.02);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1, 0.6F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 0.7F, 0.7F);
        // Whoever rode on it or was led by it stays behind
        target.ejectPassengers();
        target.discard();
    }

    private static void reward(ServerPlayer player, RandomSource random, double branchChance, double dnaChance) {
        double roll = random.nextDouble();
        if (roll < branchChance) {
            give(player, DnaBranch.ABSORPTION, 1);
        } else if (roll < branchChance + dnaChance) {
            if (Mutations.has(player, Mutation.ABSORPTION_CONTROL)) {
                MutationState state = Mutations.state(player);
                Mutations.setState(player, state.withChoices(state.choices() + 1));
                player.displayClientMessage(Component.translatable("message.sporeaddon.absorbed.choice"), true);
            } else {
                // Absorption is the last branch, the other four come before it
                give(player, DnaBranch.values()[random.nextInt(DnaBranch.values().length - 1)], MutationConfig.TENTACLE_DNA.get());
            }
        }
    }

    private static void give(ServerPlayer player, DnaBranch branch, int amount) {
        SymbiosisData data = Symbiosis.get(player);
        Symbiosis.set(player, data.withDna(branch, data.dna(branch) + amount));
        player.displayClientMessage(Component.translatable("message.sporeaddon.absorbed.dna",
                Component.translatable("branch.sporeaddon." + branch.getSerializedName()), amount), true);
    }
}
