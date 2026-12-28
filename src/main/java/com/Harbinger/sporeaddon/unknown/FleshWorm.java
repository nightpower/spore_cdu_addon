package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.control.BlockRules;
import com.Harbinger.sporeaddon.protection.Protection;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/** Crawls out of a dead mob and hunts everything alive with tentacles that shoot out of its maw. Grows with every few kills, in the end into {@link WormBoss}. */
public class FleshWorm extends Infected {
    /** A strike in ticks: the maw opens, the tentacle flies out, hits, stays for a moment and goes back. */
    public static final int OPEN = 10, HIT = 14, HOLD = 18, END = 28;
    private static final double TENTACLE_RADIUS = 0.35;
    /** Ticks of turning that the client remembers, so that the body follows the head. */
    private static final int TRAIL = 48;
    /** The last stage is the boss, which is a mob of its own. */
    public static final int STAGES = 5;
    /** What every worm reaches at the last stage before the boss, whatever it crawled out of. */
    private static final double GROWN_SCALE = 3, GROWN_HEALTH = 130, GROWN_DAMAGE = 14, GROWN_ARMOR = 8;
    /** By stage: how hard blocks it eats, from dirt over stone and ores up to iron blocks, and how many tentacles it has. */
    private static final float[] JAW_STRENGTH = {0.7F, 2, 3.5F, 5, 12};
    private static final int[] TENTACLES = {1, 1, 2, 3, 5};
    private static final float TENTACLE_SPREAD = 22;
    private static final int BITE_INTERVAL = 10;
    private static final double BOSS_SPACING = 128;
    private static final int LURE_TICKS = 600;

    /** Where the tentacle goes, from the position of the worm. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(FleshWorm.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Boolean> STRIKING = SynchedEntityData.defineId(FleshWorm.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(FleshWorm.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BURROW = SynchedEntityData.defineId(FleshWorm.class, EntityDataSerializers.INT);
    private static final List<String> DROPS = List.of("spore:mutated_fiber|70|1|3", "spore:mutated_heart|5|1|1");

    private final float[] trail = new float[TRAIL];
    private final WormBurrow burrow = new WormBurrow(this);
    private final NetherBlight blight = new NetherBlight(this);
    private int strikeTicks, meals, luredUntil;
    /** Since the last change of the phase, for the animation. */
    private int burrowTicks;

    public FleshWorm(EntityType<? extends FleshWorm> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24)
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.ARMOR, 2)
                .add(Attributes.FOLLOW_RANGE, 24)
                .add(Attributes.STEP_HEIGHT, 1.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new StrikeGoal());
        goalSelector.addGoal(2, new PortalGoal(this));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        // Everything alive that is not infected yet, whatever Spore's own lists say
        targetSelector.addGoal(0, new SenseGoal());
        super.registerGoals();
    }

    public static boolean isPrey(LivingEntity entity) {
        return (entity instanceof Player || entity instanceof Mob) && !SporeMobs.isSpore(entity);
    }

    /** From 1. */
    public int stage() { return entityData.get(STAGE); }

    /** Compared with the ordinary model. */
    public float size() { return getScale(); }

    public double reach() { return UnknownConfig.WORM_REACH.get() * (1 + 0.25 * (stage() - 1)); }

    /** Digs in now and then even when it could simply strike. */
    protected boolean ambushes() { return false; }

    /** Called away by a device. For a while it forgets about portals. */
    public void lure() { luredUntil = tickCount + LURE_TICKS; }

    /** Whether it would go for a portal nearby right now. */
    public boolean wantsPortal() { return new PortalGoal(this).canUse(); }

    boolean isLured() { return tickCount < luredUntil; }

    /** Something it killed, itself or with the infection, goes into its growth. */
    public void feed() {
        heal(getMaxHealth() * 0.2F);
        setHunger(0);
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        meals++;
        if (meals < UnknownConfig.WORM_KILLS.get()) return;
        if (stage() >= STAGES - 1) {
            becomeBoss(level);
            return;
        }
        meals = 0;
        grow();
        // It may not fit where it stood
        eatBlocks(getBoundingBox());
        burst(level);
    }

    /** Each stage goes an equal part of the rest of the way, so a small worm catches up with a big one. */
    private void grow() {
        int left = STAGES - 1 - stage();
        entityData.set(STAGE, stage() + 1);
        approach(Attributes.SCALE, GROWN_SCALE, left);
        approach(Attributes.MAX_HEALTH, GROWN_HEALTH, left);
        approach(Attributes.ATTACK_DAMAGE, GROWN_DAMAGE, left);
        approach(Attributes.ARMOR, GROWN_ARMOR, left);
        refreshDimensions();
        setHealth(getMaxHealth());
    }

    private void approach(Holder<Attribute> attribute, double goal, int steps) {
        AttributeInstance instance = getAttribute(attribute);
        instance.setBaseValue(instance.getBaseValue() + (goal - instance.getBaseValue()) / steps);
    }

    /** One at a time in the area. Otherwise it stays as it is and tries again with the next meal. */
    private void becomeBoss(ServerLevel level) {
        if (!UnknownConfig.WORM_BOSS.get() || Protection.covers(level, blockPosition())) return;
        if (!level.getEntitiesOfClass(WormBoss.class, getBoundingBox().inflate(BOSS_SPACING), LivingEntity::isAlive).isEmpty()) return;
        WormBoss boss = AddonEntities.WORM_BOSS.get().create(level);
        if (boss == null) return;
        boss.moveTo(getX(), getY(), getZ(), getYRot(), 0);
        boss.setYBodyRot(getYRot());
        EventHooks.finalizeMobSpawn(boss, level, level.getCurrentDifficultyAt(blockPosition()), getSpawnType() == null ? MobSpawnType.CONVERSION : getSpawnType(), null);
        boss.setCustomName(getCustomName());
        if (!level.addFreshEntity(boss)) return;
        boss.setTarget(getTarget());
        boss.eatBlocks(boss.getBoundingBox());
        boss.burst(level);
        boss.playSound(SoundEvents.ENDER_DRAGON_GROWL, 6, 0.5F);
        discard();
    }

    void burst(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Sblocks.BIOMASS_BLOCK.get().defaultBlockState()),
                getX(), getY(0.5), getZ(), (int) (80 * size()), getBbWidth() / 2, getBbHeight() / 3, getBbWidth() / 2, 0.15);
        playSound(SoundEvents.RAVAGER_ROAR, 1 + size() * 0.5F, 1.2F - size() * 0.1F);
        playSound(SoundEvents.ZOMBIE_VILLAGER_CONVERTED, 1, 0.5F);
    }

    /** Machines and chests stay, and so does everything near protective blocks. */
    public boolean canEat(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return UnknownConfig.WORM_EATS_BLOCKS.get() && EventHooks.canEntityGrief(level, this)
                && BlockRules.isBreakable(level, pos, state, JAW_STRENGTH[stage() - 1]) && !BlockRules.hasData(level, pos, state)
                && !Protection.covers(level, pos);
    }

    /** What was built is dropped, plain ground is swallowed. */
    void eatBlocks(AABB box) {
        if (!(level() instanceof ServerLevel level)) return;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX + 1.0E-3, box.minY + 1.0E-3, box.minZ + 1.0E-3),
                BlockPos.containing(box.maxX - 1.0E-3, box.maxY - 1.0E-3, box.maxZ - 1.0E-3))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getCollisionShape(level, pos).isEmpty() || !canEat(level, pos)) continue;
            // Claim mods listen to this event
            if (!EventHooks.onEntityDestroyBlock(this, pos, state)) continue;
            boolean ground = state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER) || state.is(BlockTags.DIRT)
                    || state.is(BlockTags.SAND) || state.is(BlockTags.LEAVES);
            level.destroyBlock(pos.immutable(), !ground, this);
        }
    }

    /** Eats what stands between it and the prey. */
    void biteThrough(Vec3 to) {
        Vec3 way = to.subtract(position());
        double distance = way.horizontalDistance();
        AABB box = getBoundingBox();
        // It climbs when the prey is higher, otherwise it would eat its own stairs
        if (way.y > 1.5) box = box.move(0, 1, 0);
        else if (way.y < -1.5) box = box.expandTowards(0, -1, 0);
        if (distance > 0.1) box = box.expandTowards(way.x / distance * 0.9, 0, way.z / distance * 0.9);
        eatBlocks(box);
    }

    /** Spore's own way of breaking blocks spares neither chests nor protected places. */
    @Override
    public boolean blockBreakingParameter(BlockState state, BlockPos pos) { return false; }

    WormBurrow.Phase burrowPhase() { return WormBurrow.Phase.values()[entityData.get(BURROW)]; }

    void setBurrowPhase(WormBurrow.Phase phase) {
        entityData.set(BURROW, phase.ordinal());
        burrowTicks = 0;
    }

    void onBurstOut(ServerLevel level) {}

    public boolean isBurrowing() { return burrowPhase() != WormBurrow.Phase.NONE; }

    /** Out of sight and out of reach under the ground. */
    public boolean isHidden() { return burrowPhase().hidden(); }

    public boolean isDiggingIn() { return burrowPhase() == WormBurrow.Phase.DIG; }

    /** How deep the worm is in the ground while it digs in or comes out, from 0 to 1. */
    public float sunk(float partialTick) {
        WormBurrow.Phase phase = burrowPhase();
        if (phase == WormBurrow.Phase.NONE) return 0;
        if (phase.hidden()) return 1;
        float part = Mth.clamp((burrowTicks + partialTick) / phase.ticks, 0, 1);
        return isDiggingIn() ? part * part : (1 - part) * (1 - part);
    }

    /** Digs in right away if the ground allows it. */
    public boolean digIn() { return burrow.start(); }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (BURROW.equals(key)) burrowTicks = 0;
    }

    @Override
    protected boolean isImmobile() { return super.isImmobile() || isBurrowing(); }

    @Override
    public void travel(Vec3 input) { if (!isBurrowing()) super.travel(input); }

    @Override
    public boolean isPushable() { return !isBurrowing() && super.isPushable(); }

    @Override
    public boolean isPickable() { return !isHidden() && super.isPickable(); }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypes.IN_WALL)) return true;
        return isHidden() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean requiresCustomPersistence() { return stage() >= 3 || super.requiresCustomPersistence(); }

    @Override
    public boolean canStarve() { return stage() < 3 && super.canStarve(); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("worm_stage", entityData.get(STAGE));
        tag.putInt("worm_meals", meals);
        burrow.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(STAGE, Mth.clamp(tag.getInt("worm_stage"), 1, STAGES - 1));
        meals = tag.getInt("worm_meals");
        burrow.load(tag);
    }

    /** Feels steps through walls and the ground nearby, the further the bigger it is. Beyond that it has to see. */
    private boolean notices(LivingEntity prey) { return distanceTo(prey) < 8 + 4 * stage() || hasLineOfSight(prey); }

    public Vec3 mouth() { return position().add(throat(yBodyRot)); }

    /** The root of the tentacle deep in the throat of the model, from the position of the worm. */
    public Vec3 throat(float bodyYaw) {
        return Vec3.directionFromRotation(0, bodyYaw).scale(0.3 * size()).add(0, 0.47 * size(), 0);
    }

    /** Ends of all tentacles, from the position of the worm. The first one goes for the target, the others to its sides. */
    public List<Vec3> aims() {
        Vec3 root = throat(yBodyRot), way = new Vec3(entityData.get(AIM)).subtract(root);
        List<Vec3> aims = new ArrayList<>();
        for (int i = 0; i < TENTACLES[stage() - 1]; i++) {
            float angle = (i + 1) / 2 * (i % 2 == 0 ? -TENTACLE_SPREAD : TENTACLE_SPREAD);
            aims.add(root.add(way.yRot(angle * Mth.DEG_TO_RAD)));
        }
        return aims;
    }

    /** 0 when there is no strike. */
    public float strikeTime(float partialTick) { return strikeTicks == 0 ? 0 : strikeTicks + partialTick; }

    /** How far the tentacle is out, from 0 to 1. */
    public static float reachOut(float time) {
        if (time <= OPEN || time >= END) return 0;
        if (time < HIT) return (time - OPEN) / (HIT - OPEN);
        return time < HOLD ? 1 : 1 - (time - HOLD) / (END - HOLD);
    }

    /** Degrees the body lags behind, for a segment that passed here this many ticks later. */
    public float turnedSince(int ticks) { return Mth.wrapDegrees(trail[Math.min(ticks, TRAIL - 1)] - yBodyRot); }

    public boolean isStriking() { return entityData.get(STRIKING); }

    /** Aims at where the target is now. It has a moment to step aside. */
    public void strike(LivingEntity target) {
        Vec3 way = target.getBoundingBox().getCenter().subtract(mouth());
        double reach = reach();
        // Goes through the target up to the full length
        Vec3 end = mouth().add(way.normalize().scale(Math.min(reach, way.length() + 1)));
        entityData.set(AIM, end.subtract(position()).toVector3f());
        entityData.set(STRIKING, true);
        strikeTicks = 0;
        playSound(SoundEvents.SLIME_SQUISH, 1, 0.5F);
    }

    @Override
    public void tick() {
        noPhysics = isBurrowing();
        super.tick();
        System.arraycopy(trail, 0, trail, 1, TRAIL - 1);
        trail[0] = yBodyRot;
        if (tickCount < 2) java.util.Arrays.fill(trail, yBodyRot);
        burrowTicks++;
        if (level() instanceof ServerLevel server && isAlive()) {
            burrow.tick(server);
            blight.tick(server);
        }
        if (!isStriking() || !isAlive()) {
            strikeTicks = 0;
            return;
        }
        strikeTicks++;
        if (!(level() instanceof ServerLevel level)) return;
        if (strikeTicks == OPEN) playSound(SoundEvents.FROG_TONGUE, 1.5F, 0.5F);
        if (strikeTicks == HIT) aims().forEach(aim -> hitAlong(level, mouth(), position().add(aim)));
        if (strikeTicks >= END) entityData.set(STRIKING, false);
    }

    private void hitAlong(ServerLevel level, Vec3 from, Vec3 to) {
        HitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 end = wall.getLocation();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1), prey -> prey != this && prey.isAlive() && isPrey(prey))) {
            AABB body = victim.getBoundingBox().inflate(Math.max(TENTACLE_RADIUS, 0.15 * size()));
            // The infection gets into the wound in Spore's own doHurtTarget
            if ((body.contains(from) || body.clip(from, end).isPresent()) && doHurtTarget(victim)) {
                Vec3 pull = from.subtract(victim.position()).normalize().scale(0.5);
                victim.push(pull.x, 0.15, pull.z);
                victim.hurtMarked = true;
            }
        }
    }

    /** The ordinary goal looks for line of sight even when told that it is not needed. */
    private class SenseGoal extends NearestAttackableTargetGoal<LivingEntity> {
        SenseGoal() {
            super(FleshWorm.this, LivingEntity.class, 5, false, false, null);
            targetConditions = TargetingConditions.forCombat().range(getFollowDistance()).ignoreLineOfSight()
                    .selector(prey -> isPrey(prey) && notices(prey));
        }
    }

    /** Comes close enough for the tentacle and strikes, but does not walk into its prey. */
    private class StrikeGoal extends Goal {
        private int pathDelay, cooldown, outOfReach;

        StrikeGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override
        public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }

        @Override
        public boolean requiresUpdateEveryTick() { return true; }

        @Override
        public void stop() { getNavigation().stop(); }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null || isBurrowing()) return;
            if (isStriking()) {
                getNavigation().stop();
                return;
            }
            getLookControl().setLookAt(target, 30, 30);
            cooldown--;
            double distance = mouth().distanceTo(target.getBoundingBox().getCenter());
            boolean inReach = distance < reach() * 0.8 && hasLineOfSight(target);
            outOfReach = inReach ? 0 : outOfReach + 1;
            // Far away or behind a wall it is quicker under the ground
            boolean dig = outOfReach > (distance > reach() * 1.5 ? 20 : 60) || ambushes() && random.nextInt(160) == 0;
            if (dig && burrow.isReady() && digIn()) {
                outOfReach = 0;
                return;
            }
            if (inReach) {
                getNavigation().stop();
                // The maw is in front, so the whole body has to turn
                double dx = target.getX() - getX(), dz = target.getZ() - getZ();
                float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90;
                setYRot(Mth.approachDegrees(getYRot(), yaw, 15));
                setYBodyRot(getYRot());
                if (cooldown <= 0 && Mth.degreesDifferenceAbs(getYRot(), yaw) < 20) {
                    strike(target);
                    cooldown = UnknownConfig.WORM_COOLDOWN.get();
                }
                return;
            }
            if (--pathDelay <= 0) {
                pathDelay = 10;
                getNavigation().moveTo(target, 1.3);
            }
            Path path = getNavigation().getPath();
            boolean blocked = horizontalCollision || path == null || path.isDone() || !path.canReach();
            // Without a path it still pushes on in a straight line
            if (getNavigation().isDone()) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.3);
            if (blocked && tickCount % BITE_INTERVAL == 0) biteThrough(target.position());
        }
    }

    /** The tentacle reaches far out of the body. */
    @Override
    public AABB getBoundingBoxForCulling() { return super.getBoundingBoxForCulling().inflate(6 * size() + (isStriking() ? reach() : 0)); }

    @Override
    public List<? extends String> getDropList() { return DROPS; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIM, new Vector3f());
        builder.define(STRIKING, false);
        builder.define(STAGE, 1);
        builder.define(BURROW, 0);
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.SILVERFISH_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SILVERFISH_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SILVERFISH_DEATH; }

    @Override
    public float getVoicePitch() { return Math.max(0.3F, 0.5F - 0.05F * size()) + random.nextFloat() * 0.1F; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.SLIME_SQUISH_SMALL, 0.3F, 0.5F); }
}
