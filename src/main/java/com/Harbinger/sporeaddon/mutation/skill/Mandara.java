package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.sporeaddon.AddonAttachments;
import com.Harbinger.sporeaddon.AddonParticles;
import com.Harbinger.sporeaddon.devourer.Devourer;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * A spider lily opens on the back of the player and lets its spores out. Infected mobs that walk in them grow such a flower
 * themselves and fight for the player until it withers. They leave nothing behind.
 */
public final class Mandara {
    /** Let go before it was open. */
    private static final int SHORT_COOLDOWN = 20;
    private static final double GUARD_RANGE = 14, SPREAD_RANGE = 5;
    private static final int GRUDGE = 100;
    /** How far the player can point, and how far from its place a guard goes after somebody. */
    private static final double ORDER_RANGE = 32, LEASH = 18;

    /** The players whose flower is out. Without an entry here every mob of that player falls apart. */
    private static final Map<UUID, ServerPlayer> BLOOMING = new HashMap<>();

    /**
     * What the player told the pack to do. Without an entry it stays with the player.
     *
     * @param spot   the place to hold, null for the player
     * @param victim whom to fight first, whatever the distance. Afterwards the rest of the order counts again
     */
    private record Order(ResourceKey<Level> world, @Nullable Vec3 spot, @Nullable LivingEntity victim) {}

    private static final Map<UUID, Order> ORDERS = new HashMap<>();

    public enum Command { ATTACK, HOLD, FOLLOW, NOBODY, REFUSED }

    private Mandara() {}

    public static double radius(int level) { return SkillConfig.grow(SkillConfig.MANDARA_RADIUS, SkillConfig.MANDARA_RADIUS_PER_LEVEL, level); }

    public static int limit(int level) { return SkillConfig.MANDARA_MOBS.get() + SkillConfig.MANDARA_MOBS_PER_LEVEL.get() * Math.max(0, level - 1); }

    public static int ticks(int level) { return SkillConfig.MANDARA_TIME.get() + SkillConfig.MANDARA_TIME_PER_LEVEL.get() * Math.max(0, level - 1); }

    // ---- The flower of the player ----

    /** Null without a flower. Works on both sides. */
    @Nullable
    public static Bloom bloom(Player player) {
        if (!player.hasData(AddonAttachments.BLOOM.get())) return null;
        Bloom bloom = player.getData(AddonAttachments.BLOOM.get());
        return bloom.isGone(player.level().getGameTime()) ? null : bloom;
    }

    /** The spores are out. */
    public static boolean isOpen(Player player) {
        Bloom bloom = bloom(player);
        return bloom != null && bloom.open() && !bloom.isOver(player.level().getGameTime());
    }

    /** The key went down. */
    public static boolean start(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.MANDARA) || BLOOMING.containsKey(player.getUUID())) return false;
        int level = Mutations.level(player, Mutation.MANDARA);
        long now = player.level().getGameTime(), full = now + SkillConfig.MANDARA_OPENING.get();
        player.setData(AddonAttachments.BLOOM.get(), new Bloom(now, full, full + ticks(level), level, false));
        BLOOMING.put(player.getUUID(), player);
        player.level().playSound(null, player.blockPosition(), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.PLAYERS, 1.5F, 0.6F);
        return true;
    }

    /** The key was released. An open flower stays. */
    public static void stop(ServerPlayer player) {
        Bloom bloom = bloom(player);
        if (bloom == null || bloom.open() || bloom.isOver(player.level().getGameTime())) return;
        close(player);
        MutationAbilities.startCooldown(player, Mutation.MANDARA, SHORT_COOLDOWN);
    }

    private static void close(ServerPlayer player) {
        forget(player);
        Bloom bloom = bloom(player);
        long now = player.level().getGameTime();
        // It may end early, then the rest of its time does not count
        if (bloom != null && bloom.open()) MutationAbilities.startCooldown(player, Mutation.MANDARA, SkillConfig.MANDARA_COOLDOWN.get());
        if (bloom != null && !bloom.isOver(now)) player.setData(AddonAttachments.BLOOM.get(), bloom.endingAt(now));
        player.level().playSound(null, player.blockPosition(), SoundEvents.SPORE_BLOSSOM_BREAK, SoundSource.PLAYERS, 1, 0.6F);
    }

    static void forget(ServerPlayer player) {
        BLOOMING.remove(player.getUUID());
        ORDERS.remove(player.getUUID());
    }

    // ---- Orders ----

    /** The key again while the flower is open: fight the mob or hold the place the player looks at. Sneaking or the sky calls the pack back. */
    public static Command command(ServerPlayer player) {
        Command command = player.isShiftKeyDown() ? follow(player) : point(player);
        player.displayClientMessage(Component.translatable("message.sporeaddon.mandara." + command.name().toLowerCase(Locale.ROOT)), true);
        if (command != Command.NOBODY && command != Command.REFUSED) {
            player.level().playSound(null, player.blockPosition(), SoundEvents.SPORE_BLOSSOM_HIT, SoundSource.PLAYERS, 1.5F, 0.7F);
            // At once, not with the next look around
            for (Infected mob : of(player)) mob.setTarget(pickTarget(mob, player));
        }
        return command;
    }

    private static Command follow(ServerPlayer player) {
        ORDERS.remove(player.getUUID());
        for (Infected mob : of(player)) mob.setTarget(null);
        return of(player).isEmpty() ? Command.NOBODY : Command.FOLLOW;
    }

    private static Command point(ServerPlayer player) {
        if (of(player).isEmpty()) return Command.NOBODY;
        Vec3 from = player.getEyePosition(), to = from.add(player.getLookAngle().scale(ORDER_RANGE));
        BlockHitResult ground = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean missed = ground.getType() == HitResult.Type.MISS;
        // The pack itself is not in the way
        EntityHitResult seen = ProjectileUtil.getEntityHitResult(player.level(), player, from, missed ? to : ground.getLocation(),
                player.getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                entity -> entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator() && !isOwnedBy(entity, player), 0.4F);
        ResourceKey<Level> world = player.level().dimension();
        Order old = order(player);
        if (seen != null) {
            LivingEntity victim = (LivingEntity) seen.getEntity();
            if (!mayFight(null, victim)) return Command.REFUSED;
            ORDERS.put(player.getUUID(), new Order(world, old == null ? null : old.spot, victim));
            mark(player, victim.position().add(0, victim.getBbHeight() * 0.6, 0), victim.getBbWidth() / 2);
            return Command.ATTACK;
        }
        if (missed) return follow(player);
        Vec3 spot = ground.getLocation().add(Vec3.atLowerCornerOf(ground.getDirection().getNormal()).scale(ground.getDirection() == Direction.UP ? 0 : 0.6));
        ORDERS.put(player.getUUID(), new Order(world, spot, null));
        mark(player, spot.add(0, 0.2, 0), 0.6);
        return Command.HOLD;
    }

    private static void mark(ServerPlayer player, Vec3 at, double width) {
        player.serverLevel().sendParticles(AddonParticles.MANDARA.get(), at.x, at.y, at.z, 30, width, 0.2, width, 0.03);
    }

    /** Null if the pack just stays with the player. */
    @Nullable
    private static Order order(ServerPlayer player) {
        Order order = ORDERS.get(player.getUUID());
        if (order == null) return null;
        if (order.world != player.level().dimension()) {
            ORDERS.remove(player.getUUID());
            return null;
        }
        if (order.victim == null || mayFight(null, order.victim) && order.victim.level() == player.level()) return order;
        // Done. Back to the place, or to the player
        if (order.spot == null) ORDERS.remove(player.getUUID());
        else ORDERS.put(player.getUUID(), new Order(order.world, order.spot, null));
        return ORDERS.get(player.getUUID());
    }

    static void tick(ServerPlayer player) {
        if (BLOOMING.get(player.getUUID()) != player) return;
        Bloom bloom = bloom(player);
        long now = player.level().getGameTime();
        if (bloom == null || bloom.isOver(now) || !player.isAlive() || player.isSpectator() || !Mutations.has(player, Mutation.MANDARA)) {
            close(player);
            return;
        }
        if (!bloom.open()) {
            if (now >= bloom.full()) open(player, bloom);
        } else if ((now - bloom.full()) % SkillConfig.MANDARA_PAUSE.get() == 0) {
            recruit(player, bloom);
        }
    }

    private static void open(ServerPlayer player, Bloom bloom) {
        player.setData(AddonAttachments.BLOOM.get(), bloom.opened());
        MutationAbilities.spend(player, Mutation.MANDARA, ticks(bloom.level()) + SkillConfig.MANDARA_COOLDOWN.get());
        player.serverLevel().sendParticles(AddonParticles.MANDARA.get(), player.getX(), player.getY(0.75), player.getZ(), 80, 0.3, 0.3, 0.3, 0.25);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 1.5F, 0.5F);
        player.level().playSound(null, player.blockPosition(), SoundEvents.FLOWERING_AZALEA_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
        player.displayClientMessage(Component.translatable("message.sporeaddon.mandara.open", Component.keybind("key.sporeaddon.mandara")), true);
        recruit(player, bloom);
    }

    /** One after another, the nearest first. */
    private static void recruit(ServerPlayer player, Bloom bloom) {
        if (of(player).size() >= limit(bloom.level())) return;
        double radius = radius(bloom.level());
        nearest(player, radius, mob -> player.hasLineOfSight(mob)).ifPresent(mob -> flower(mob, player, bloom.until(), false));
    }

    private static java.util.Optional<Infected> nearest(LivingEntity from, double radius, java.util.function.Predicate<Infected> allowed) {
        return from.level().getEntitiesOfClass(Infected.class, from.getBoundingBox().inflate(radius),
                        mob -> mob != from && mob.distanceToSqr(from) <= radius * radius && canFlower(mob) && allowed.test(mob))
                .stream().min(Comparator.comparingDouble(from::distanceToSqr));
    }

    // ---- The flowers of the mobs ----

    /** Ordinary infected mobs that can walk. No bosses, no nests. */
    public static boolean canFlower(Mob mob) {
        return mob instanceof Infected && mob.isAlive() && !mob.isInvulnerable() && !isFlowered(mob) && !SporeMobs.isBoss(mob)
                && !mob.getType().is(Tags.EntityTypes.BOSSES) && !mob.getType().is(Devourer.SEED_BOSSES)
                && mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) > 0;
    }

    public static boolean isFlowered(Entity entity) { return entity instanceof Mob && entity.hasData(AddonAttachments.FLOWERED.get()); }

    public static boolean isOwnedBy(Entity entity, Player player) {
        return isFlowered(entity) && entity.getData(AddonAttachments.FLOWERED.get()).owner().equals(player.getUUID());
    }

    /** All that live in the world the player is in, as far as they are around. */
    public static List<Infected> of(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Infected.class, player.getBoundingBox().inflate(64), mob -> mob.isAlive() && isOwnedBy(mob, player));
    }

    static void flower(Infected mob, Player owner, long until, boolean spread) {
        mob.setData(AddonAttachments.FLOWERED.get(), new Flowered(owner.getUUID(), mob.level().getGameTime(), until, spread));
        mob.setLastHurtByMob(null);
        mob.setTarget(null);
        mob.getNavigation().stop();
        tame(mob);
        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(AddonParticles.MANDARA.get(), mob.getX(), mob.getY(0.7), mob.getZ(), 20, 0.3, 0.3, 0.3, 0.06);
            level.playSound(null, mob.blockPosition(), SoundEvents.SPORE_BLOSSOM_PLACE, SoundSource.PLAYERS, 1, 0.8F);
        }
    }

    /** Its own goals must not choose whom it fights any more. This is not saved with the mob. */
    private static void tame(Infected mob) {
        mob.targetSelector.setControlFlag(Goal.Flag.TARGET, false);
        mob.goalSelector.setControlFlag(Goal.Flag.TARGET, false);
        if (mob.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof FollowGoal)) {
            mob.goalSelector.addGoal(0, new FollowGoal(mob));
        }
        // Neither growing into something else nor starving, and no orders from the hive
        mob.setEvoPoints(0);
        mob.setEvolution(0);
        mob.setHunger(0);
        mob.setSearchPos(null);
        mob.setFollowPartner(null);
    }

    @Nullable
    private static ServerPlayer owner(Mob mob) {
        ServerPlayer player = BLOOMING.get(mob.getData(AddonAttachments.FLOWERED.get()).owner());
        return player != null && player.level() == mob.level() ? player : null;
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Infected mob) || mob.level().isClientSide || !mob.isAlive() || !isFlowered(mob)) return;
        Flowered flowered = mob.getData(AddonAttachments.FLOWERED.get());
        if (mob.level().getGameTime() >= flowered.until() || !BLOOMING.containsKey(flowered.owner())) {
            wither(mob);
            return;
        }
        if (mob.tickCount % 10 != 0) return;
        tame(mob);
        mob.setTarget(pickTarget(mob, owner(mob)));
    }

    /** Whom the owner points at, then what the owner fights, then what is after the owner, then any enemy near. */
    @Nullable
    private static LivingEntity pickTarget(Infected mob, @Nullable ServerPlayer owner) {
        LivingEntity centre = owner == null ? mob : owner;
        Order order = owner == null ? null : order(owner);
        if (order != null && order.victim != null) return order.victim;
        Vec3 middle = order != null ? order.spot : centre.position();
        if (order != null) {
            // Guards do not run off to where the player fights
            LivingEntity now = mob.getTarget();
            if (now != null && mayFight(mob, now) && now.distanceToSqr(middle) < LEASH * LEASH) return now;
        } else if (owner != null) {
            LivingEntity hit = owner.getLastHurtMob();
            if (hit != null && owner.tickCount - owner.getLastHurtMobTimestamp() < GRUDGE && mayFight(mob, hit)) return hit;
            LivingEntity enemy = owner.getLastHurtByMob();
            if (enemy != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < GRUDGE && mayFight(mob, enemy)) return enemy;
        }
        LivingEntity now = mob.getTarget();
        if (order == null && now != null && mayFight(mob, now) && now.distanceToSqr(centre) < 4 * GUARD_RANGE * GUARD_RANGE) return now;
        return mob.level().getEntitiesOfClass(Mob.class, AABB.ofSize(middle.add(0, 1, 0), 2 * GUARD_RANGE, 12, 2 * GUARD_RANGE),
                        other -> OffspringEntity.isDanger(other, centre) && mayFight(mob, other) && mob.getSensing().hasLineOfSight(other))
                .stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    /** Never players, pets or other mobs with a flower. */
    private static boolean mayFight(@Nullable Mob mob, LivingEntity target) {
        return target != mob && target instanceof Mob && target.isAlive() && (mob == null || target.level() == mob.level()) && !target.isInvulnerable()
                && !isFlowered(target) && !(target instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
    }

    /** The mob dies without a body, loot or experience: the flower has used it up. */
    private static void wither(Mob mob) {
        if (mob.isRemoved()) return;
        if (mob.level() instanceof ServerLevel level) {
            level.sendParticles(AddonParticles.MANDARA.get(), mob.getX(), mob.getY(0.5), mob.getZ(), 45, mob.getBbWidth() / 2, mob.getBbHeight() / 4,
                    mob.getBbWidth() / 2, 0.08);
            level.playSound(null, mob.blockPosition(), SoundEvents.SPORE_BLOSSOM_BREAK, SoundSource.PLAYERS, 1.2F, 0.6F);
            level.playSound(null, mob.blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.PLAYERS, 0.7F, 0.6F);
        }
        mob.ejectPassengers();
        mob.discard();
    }

    /** Killed in a fight: the flower bursts and may take over one more. */
    private static void burst(Mob mob) {
        if (mob.isRemoved()) return;
        Flowered flowered = mob.getData(AddonAttachments.FLOWERED.get());
        ServerPlayer owner = owner(mob);
        if (owner != null && !flowered.spread() && mob.getRandom().nextDouble() < SkillConfig.MANDARA_SPREAD.get()) {
            nearest(mob, SPREAD_RANGE, mob::hasLineOfSight).ifPresent(next -> flower(next, owner, flowered.until(), true));
        }
        wither(mob);
    }

    private static boolean sameSide(Entity one, Entity two) {
        UUID first = side(one);
        return first != null && first.equals(side(two));
    }

    @Nullable
    private static UUID side(Entity entity) {
        if (entity instanceof Player) return entity.getUUID();
        if (isFlowered(entity)) return entity.getData(AddonAttachments.FLOWERED.get()).owner();
        return entity instanceof OwnableEntity pet ? pet.getOwnerUUID() : null;
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        LivingEntity target = event.getNewAboutToBeSetTarget();
        if (target == null || event.getEntity().level().isClientSide || !(event.getEntity() instanceof Mob mob)) return;
        if (isFlowered(mob) ? !mayFight(mob, target) : isFlowered(target) && sameSide(mob, target)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHurt(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        LivingEntity victim = event.getEntity();
        if (attacker == null || attacker == victim || victim.level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || !isFlowered(attacker) && !isFlowered(victim)) return;
        if (sameSide(attacker, victim)) event.setCanceled(true);
    }

    /** Before the mob dies, because what Spore's mobs leave behind does not go through the events for loot. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLastHit(LivingDamageEvent.Pre event) {
        if (event.getNewDamage() < event.getEntity().getHealth() || event.getEntity().level().isClientSide || !isFlowered(event.getEntity())) return;
        event.setNewDamage(0);
        burst((Mob) event.getEntity());
    }

    /** Dead without a hit. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide || !isFlowered(event.getEntity())) return;
        event.setCanceled(true);
        burst((Mob) event.getEntity());
    }

    /** The bait: whoever is hit by such a mob leaves the player alone and turns to it. Bosses do not care. */
    @SubscribeEvent
    public static void onHit(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0 || !(event.getSource().getEntity() instanceof Mob bait) || !(event.getEntity() instanceof Mob victim)
                || !isFlowered(bait) || SporeMobs.isBoss(victim) || !victim.isAlive() || victim.level().isClientSide) return;
        LivingEntity target = victim.getTarget();
        if (target == null || target instanceof Player && sameSide(bait, target)) victim.setTarget(bait);
    }

    /** Keeps them around the player, or the place they hold, while there is nobody to fight. */
    private static final class FollowGoal extends Goal {
        private static final double FAR = 6, NEAR = 3, LOST = 20;

        private final Infected mob;
        private int nextPath;

        FollowGoal(Infected mob) {
            this.mob = mob;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean shouldFollow(double from) {
            if (!isFlowered(mob)) return false;
            ServerPlayer owner = owner(mob);
            if (owner == null) return false;
            Order order = order(owner);
            if (order != null && order.victim != null) return false;
            double distance = mob.position().distanceTo(order == null ? owner.position() : order.spot);
            return distance > LOST || mob.getTarget() == null && distance > (order == null ? from : 0.6 * from);
        }

        @Override
        public boolean canUse() { return shouldFollow(FAR); }

        @Override
        public boolean canContinueToUse() { return shouldFollow(NEAR); }

        @Override
        public void start() { nextPath = 0; }

        @Override
        public void stop() { mob.getNavigation().stop(); }

        @Override
        public void tick() {
            ServerPlayer owner = owner(mob);
            if (owner == null || --nextPath > 0) return;
            nextPath = adjustedTickDelay(10);
            Order order = order(owner);
            if (order != null && order.spot != null) {
                mob.getNavigation().moveTo(order.spot.x, order.spot.y, order.spot.z, 1.2);
                return;
            }
            mob.getLookControl().setLookAt(owner);
            mob.getNavigation().moveTo(owner, 1.2);
        }
    }
}
