package com.Harbinger.sporeaddon.unknown;

import com.Harbinger.sporeaddon.AddonEntities;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;

import java.util.List;

/** What a worm that has eaten enough turns into. Five tentacles, a long body that can be hit anywhere, and young ones that come out with it. */
public class WormBoss extends FleshWorm {
    /** Times bigger than an ordinary worm. */
    public static final float SIZE = 5;
    private static final int PARTS = 8;
    private static final double BROOD_RANGE = 32;
    private static final List<String> DROPS = List.of("spore:mutated_heart|100|3|5", "spore:mutated_fiber|100|16|32",
            "spore:spine_fragment|100|4|8");

    private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final BodyPart[] parts = new BodyPart[PARTS];

    public WormBoss(EntityType<? extends WormBoss> type, Level level) {
        super(type, level);
        xpReward = 500;
        for (int i = 0; i < PARTS; i++) parts[i] = new BodyPart(this, 3.6F - i * 0.3F);
        setId(ENTITY_COUNTER.getAndAdd(PARTS + 1) + 1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return FleshWorm.createAttributes()
                .add(Attributes.MAX_HEALTH, 500)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 18)
                .add(Attributes.ARMOR, 12)
                .add(Attributes.ARMOR_TOUGHNESS, 6)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 2.1)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    public int stage() { return STAGES; }

    @Override
    public float size() { return getScale() * SIZE; }

    @Override
    protected boolean ambushes() { return true; }

    /** It is grown up, food only heals it. */
    @Override
    public void feed() { heal(getMaxHealth() * 0.02F); }

    @Override
    void onBurstOut(ServerLevel level) {
        playSound(SoundEvents.ENDER_DRAGON_GROWL, 3, 0.5F);
        int brood = level.getEntitiesOfClass(FleshWorm.class, getBoundingBox().inflate(BROOD_RANGE), worm -> worm != this && worm.isAlive()).size();
        for (int i = brood; i < Math.min(brood + 2, UnknownConfig.BOSS_BROOD.get()); i++) {
            FleshWorm young = AddonEntities.FLESH_WORM.get().create(level);
            if (young == null) return;
            double angle = random.nextDouble() * Mth.TWO_PI;
            young.moveTo(getX() + Math.cos(angle), getY() + 1, getZ() + Math.sin(angle), random.nextFloat() * 360, 0);
            EventHooks.finalizeMobSpawn(young, level, level.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            young.setDeltaMovement(Math.cos(angle) * 0.5, 0.5, Math.sin(angle) * 0.5);
            if (level.addFreshEntity(young)) young.setTarget(getTarget());
        }
    }

    @Override
    public void tick() {
        super.tick();
        // The body lies behind the head in the same curve as in the model
        Vec3 at = position();
        for (int i = 0; i < PARTS; i++) {
            float yaw = yBodyRot + turnedSince((i + 1) * 5);
            at = at.subtract(Vec3.directionFromRotation(0, yaw).scale((i == 0 ? 3.4 : 2.7) * getScale()));
            BodyPart part = parts[i];
            Vec3 old = part.position();
            part.setPos(at);
            part.xo = part.xOld = old.x;
            part.yo = part.yOld = old.y;
            part.zo = part.zOld = old.z;
        }
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        // Also called by the constructor of Entity's subclasses before the parts exist
        if (parts != null) for (int i = 0; i < PARTS; i++) if (parts[i] != null) parts[i].setId(id + i + 1);
    }

    @Override
    public boolean isMultipartEntity() { return true; }

    @Override
    public PartEntity<?>[] getParts() { return parts; }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossBar.setProgress(getHealth() / getMaxHealth());
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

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
    public boolean canStarve() { return false; }

    @Override
    public List<? extends String> getDropList() { return DROPS; }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.ENDER_DRAGON_GROWL; }

    @Override
    protected float getSoundVolume() { return 3; }

    /** A piece of the body behind the head, so that weapons do not go through it. */
    public static class BodyPart extends PartEntity<WormBoss> {
        private final EntityDimensions size;

        BodyPart(WormBoss boss, float size) {
            super(boss);
            this.size = EntityDimensions.scalable(size, size);
            refreshDimensions();
        }

        @Override
        public EntityDimensions getDimensions(Pose pose) { return size; }

        @Override
        public boolean isPickable() { return !getParent().isHidden(); }

        @Override
        public boolean hurt(DamageSource source, float amount) { return !getParent().isHidden() && getParent().hurt(source, amount); }

        @Override
        public boolean is(Entity entity) { return this == entity || getParent() == entity; }

        @Override
        public boolean shouldBeSaved() { return false; }

        @Override
        protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {}

        @Override
        protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {}

        @Override
        protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {}
    }
}
