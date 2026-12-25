package com.Harbinger.sporeaddon.control;

import com.Harbinger.Spore.Sentities.BaseEntities.Calamity;
import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.Spore.core.Sentities;
import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The Super Nest itself: builds the structure around it, calls for defenders and heals while its nests live. */
public class SuperNestHeart extends Mob implements Enemy {
    /** Put on everything it spawns, to count them. */
    private static final String SPAWN_TAG = "sporeaddon_super_nest";
    /**
     * Minecraft does not allow more than 1024 health. The heart has this much and incoming damage is scaled down,
     * see {@link #nestHealth()} for the real numbers.
     */
    private static final int HEALTH_UNITS = 1000;
    private static final int SECOND = 20;
    private static final double GUARD_MIN_RADIUS = 18, GUARD_MAX_RADIUS = 21;
    private static final double SPAWN_COUNT_RANGE = 64;

    private static final EntityDataAccessor<Boolean> GROWN = SynchedEntityData.defineId(SuperNestHeart.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final ChunkHold chunkHold = new ChunkHold(this);
    private float scale = 1;
    /** Null only until the first tick of a heart placed with /summon. */
    @Nullable
    private BlockPos center;
    private int buildIndex;
    private int eliteTimer;
    private int calamityTimer;
    /** Living ordinary nests and where they stand. */
    private final Map<UUID, BlockPos> guards = new HashMap<>();

    public SuperNestHeart(EntityType<? extends SuperNestHeart> type, Level level) {
        super(type, level);
        xpReward = 1000;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH_UNITS)
                .add(Attributes.MOVEMENT_SPEED, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /**
     * Starts a nest. The caller checks that nests are allowed.
     *
     * @param center block the doppelganger stood in
     * @param power  0 to 1, sets the health of the heart
     */
    @Nullable
    public static SuperNestHeart grow(ServerLevel level, BlockPos center, float power) {
        SuperNestHeart heart = AddonEntities.SUPER_NEST_HEART.get().create(level);
        if (heart == null) return null;
        heart.center = center;
        heart.setNestMaxHealth(Mth.lerp(Mth.clamp(power, 0, 1), AddonConfig.NEST_HEALTH_MIN.get(), AddonConfig.NEST_HEALTH_MAX.get()));
        heart.moveTo(center.getX() + 0.5, center.getY() + 1, center.getZ() + 0.5, 0, 0);
        if (!level.addFreshEntity(heart)) return null;
        ControlData.get(level.getServer()).addNest(heart.getUUID());
        // Keep the place loaded from the start, the doppelganger that did it is gone
        heart.chunkHold.update();
        LossOfControl.announce(level, heart.position(), Component.translatable("message.sporeaddon.super_nest.grow",
                center.getX(), center.getY(), center.getZ()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        return heart;
    }

    private void setNestMaxHealth(double health) {
        scale = (float) (health / HEALTH_UNITS);
        setHealth(getMaxHealth());
    }

    public float nestHealth() { return getHealth() * scale; }

    public float nestMaxHealth() { return getMaxHealth() * scale; }

    public boolean isGrown() { return entityData.get(GROWN); }

    @Nullable
    public BlockPos center() { return center; }

    public int guardCount() { return guards.size(); }

    @Override
    public boolean hurt(DamageSource source, float amount) { return super.hurt(source, amount / scale); }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        if (center == null) {
            center = blockPosition().below();
            ControlData.get(level.getServer()).addNest(getUUID());
        }
        if (!isGrown()) {
            chunkHold.update();
            build(level);
        }
        if (tickCount % SECOND != 0) return;
        if (isGrown()) {
            updateGuards(level);
            regenerate();
            tickSpawns(level);
        }
        bossBar.setName(Component.translatable("bossbar.sporeaddon.super_nest", getDisplayName(),
                Mth.ceil(nestHealth()), Mth.ceil(nestMaxHealth()), guards.size()));
        bossBar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
        playSound(SoundEvents.WARDEN_HEARTBEAT, 3, 0.5F);
    }

    private void build(ServerLevel level) {
        buildIndex = NestBuilder.place(level, this, center, getUUID().getLeastSignificantBits(), buildIndex, AddonConfig.NEST_BLOCKS_PER_TICK.get());
        if (buildIndex < NestBuilder.TOTAL) return;
        spawnGuards(level);
        entityData.set(GROWN, true);
        chunkHold.release();
    }

    private void spawnGuards(ServerLevel level) {
        int count = Mth.nextInt(random, AddonConfig.NEST_GUARDS_MIN.get(), Math.max(AddonConfig.NEST_GUARDS_MIN.get(), AddonConfig.NEST_GUARDS_MAX.get()));
        double start = random.nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < count; i++) {
            double angle = start + Mth.TWO_PI * i / count;
            double radius = Mth.nextDouble(random, GUARD_MIN_RADIUS, GUARD_MAX_RADIUS);
            spawnGuard(level, center.getX() + 0.5 + Math.cos(angle) * radius, center.getZ() + 0.5 + Math.sin(angle) * radius);
        }
    }

    private void spawnGuard(ServerLevel level, double x, double z) {
        EntityType<Mound> type = Sentities.MOUND.get();
        Vec3 spot = SpawnSpots.ground(level, type, x, center.getY(), z, 12);
        // On a cliff or inside a mountain: take the surface
        if (spot == null) spot = new Vec3(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z)), z);
        // Spore's mounds die on hard ground
        BlockPos ground = BlockPos.containing(spot).below();
        for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-1, 0, -1), ground.offset(1, 0, 1))) {
            if (!level.getBlockState(pos).isAir() || pos.equals(ground)) {
                NestBuilder.replace(level, this, pos.immutable(), Sblocks.ROOTED_BIOMASS.get().defaultBlockState());
            }
        }
        Mound mound = type.create(level);
        if (mound == null) return;
        mound.moveTo(spot.x, spot.y, spot.z, random.nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(mound, level, level.getCurrentDifficultyAt(ground), MobSpawnType.MOB_SUMMONED, null);
        mound.setAge(Mth.clamp(AddonConfig.NEST_GUARD_AGE.get(), 1, mound.getMaxAge()));
        mound.setHealth(mound.getMaxHealth());
        // A name also keeps it from Spore's clean-up of excess mobs
        mound.setCustomName(Component.translatable("entity.sporeaddon.super_nest.guard"));
        mound.setPersistenceRequired();
        if (level.addFreshEntity(mound)) guards.put(mound.getUUID(), mound.blockPosition());
    }

    private void updateGuards(ServerLevel level) {
        guards.entrySet().removeIf(guard -> {
            Entity entity = level.getEntity(guard.getKey());
            if (entity != null) return !entity.isAlive();
            // Not found where everything is loaded means dead, otherwise it is only out of sight
            return level.areEntitiesLoaded(ChunkPos.asLong(guard.getValue()));
        });
    }

    private void regenerate() {
        if (guards.isEmpty() || getHealth() >= getMaxHealth()) return;
        heal((float) (AddonConfig.NEST_REGENERATION.get() * guards.size() / scale));
    }

    private void tickSpawns(ServerLevel level) {
        if (level.getDifficulty() == Difficulty.PEACEFUL
                || level.getNearestPlayer(this, AddonConfig.NEST_ACTIVATION_RANGE.get()) == null) return;
        if (++eliteTimer >= AddonConfig.NEST_ELITE_INTERVAL.get()) {
            eliteTimer = 0;
            spawnElite(level);
        }
        if (++calamityTimer >= AddonConfig.NEST_CALAMITY_INTERVAL.get()) {
            calamityTimer = 0;
            spawnCalamity(level);
        }
    }

    /** Null when there are enough of them already or there is no room. */
    @Nullable
    public Mob spawnElite(ServerLevel level) {
        return countSpawned(level, false) < AddonConfig.NEST_ELITE_LIMIT.get() ? spawnFrom(level, AddonConfig.NEST_ELITES.get(), 5, 11) : null;
    }

    /** They do not fit into the nest, so they come from outside. */
    @Nullable
    public Mob spawnCalamity(ServerLevel level) {
        return countSpawned(level, true) < AddonConfig.NEST_CALAMITY_LIMIT.get() ? spawnFrom(level, AddonConfig.NEST_CALAMITIES.get(), 22, 30) : null;
    }

    private int countSpawned(ServerLevel level, boolean calamities) {
        return level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(SPAWN_COUNT_RANGE),
                mob -> mob.isAlive() && mob.getTags().contains(SPAWN_TAG) && mob instanceof Calamity == calamities).size();
    }

    /** Spawns a random mob of a config list around the heart. */
    @Nullable
    private Mob spawnFrom(ServerLevel level, List<? extends String> ids, double minRadius, double maxRadius) {
        if (ids.isEmpty()) return null;
        ResourceLocation id = ResourceLocation.tryParse(ids.get(random.nextInt(ids.size())));
        EntityType<?> type = id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null) return null;
        Vec3 spot = SpawnSpots.near(level, type, position(), minRadius, maxRadius, 10);
        if (spot == null || !(type.create(level) instanceof Mob mob)) return null;
        mob.moveTo(spot.x, spot.y, spot.z, random.nextFloat() * 360, 0);
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        mob.addTag(SPAWN_TAG);
        if (mob instanceof Calamity calamity) calamity.setSearchArea(center);
        if (!level.addFreshEntity(mob)) return null;
        Player player = level.getNearestPlayer(this, AddonConfig.NEST_ACTIVATION_RANGE.get());
        if (player != null && mob.canAttack(player)) mob.setTarget(player);
        return mob;
    }

    @Override
    public void die(DamageSource source) {
        boolean wasDead = dead;
        super.die(source);
        if (wasDead || !dead || !(level() instanceof ServerLevel level)) return;
        int dna = AddonConfig.NEST_DNA_REWARD.get();
        for (ServerPlayer player : level.players()) {
            if (player.distanceTo(this) <= AddonConfig.NEST_ACTIVATION_RANGE.get()) rewardDna(player, dna);
        }
        LossOfControl.announce(level, position(), Component.translatable("message.sporeaddon.super_nest.destroyed").withStyle(ChatFormatting.GREEN));
    }

    /** Pure DNA of every branch, only a symbiote can take it in. */
    public static void rewardDna(ServerPlayer player, int amount) {
        SymbiosisData data = Symbiosis.get(player);
        if (!data.symbiote() || amount <= 0) return;
        for (DnaBranch branch : DnaBranch.values()) data = data.withDna(branch, data.dna(branch) + amount);
        Symbiosis.set(player, data);
        player.sendSystemMessage(Component.translatable("message.sporeaddon.super_nest.dna", amount).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel level) {
            chunkHold.release();
            ControlData.get(level.getServer()).removeNest(getUUID());
        }
        super.remove(reason);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.isInvulnerableTo(source);
        return !isGrown() || super.isInvulnerableTo(source) || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypeTags.IS_FALL);
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected void pushEntities() {}

    @Override
    public boolean removeWhenFarAway(double distance) { return false; }

    @Override
    public boolean requiresCustomPersistence() { return true; }

    @Override
    public boolean canChangeDimensions(Level from, Level to) { return false; }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SLIME_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.WARDEN_DEATH; }

    @Override
    public float getVoicePitch() { return 0.5F; }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROWN, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("health_scale", scale);
        if (center != null) tag.putLong("center", center.asLong());
        tag.putInt("build_index", buildIndex);
        tag.putBoolean("grown", isGrown());
        tag.putInt("elite_timer", eliteTimer);
        tag.putInt("calamity_timer", calamityTimer);
        ListTag list = new ListTag();
        guards.forEach((id, pos) -> {
            CompoundTag guard = new CompoundTag();
            guard.putUUID("id", id);
            guard.putLong("pos", pos.asLong());
            list.add(guard);
        });
        tag.put("guards", list);
        chunkHold.save(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("health_scale")) scale = tag.getFloat("health_scale");
        if (tag.contains("center")) center = BlockPos.of(tag.getLong("center"));
        buildIndex = tag.getInt("build_index");
        entityData.set(GROWN, tag.getBoolean("grown"));
        eliteTimer = tag.getInt("elite_timer");
        calamityTimer = tag.getInt("calamity_timer");
        guards.clear();
        for (Tag entry : tag.getList("guards", Tag.TAG_COMPOUND)) {
            CompoundTag guard = (CompoundTag) entry;
            guards.put(guard.getUUID("id"), BlockPos.of(guard.getLong("pos")));
        }
        chunkHold.load(tag);
    }
}
