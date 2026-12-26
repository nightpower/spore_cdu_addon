package com.Harbinger.sporeaddon.industry;

import com.Harbinger.Spore.core.Sentities;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.InfectionDelay;
import com.Harbinger.sporeaddon.control.SpawnSpots;
import com.Harbinger.sporeaddon.util.SporeMobs;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The more machines run, the more often infected and worms come to a factory. Wool next to a machine muffles it. */
public final class FactoryNoise {
    private static final int INTERVAL = 200, HEARD_FROM = 48;
    private static final float SHAFT = 0.1F, MUFFLED = 0.1F, WORM_SHARE = 0.15F;

    /** How loud it is, and the loudest machine. */
    public record Noise(float amount, @Nullable BlockPos source) {}

    private FactoryNoise() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % INTERVAL != 50) return;
        if (!IndustryConfig.NOISE.get() || level.players().isEmpty() || !InfectionDelay.hasStarted(level)) return;
        List<KineticBlockEntity> machines = MachineInfection.machines(level);
        List<BlockPos> done = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            Noise noise = measure(level, machines, player.blockPosition());
            // Players in the same factory hear the same machine
            if (noise.source == null || done.stream().anyMatch(pos -> pos.closerThan(noise.source, HEARD_FROM))) continue;
            done.add(noise.source);
            react(level, noise);
        }
    }

    public static Noise measure(ServerLevel level, List<KineticBlockEntity> machines, BlockPos center) {
        float sum = 0, loudest = 0;
        BlockPos source = null;
        for (KineticBlockEntity machine : machines) {
            if (machine.getSpeed() == 0 || !machine.getBlockPos().closerThan(center, HEARD_FROM)) continue;
            float own = loudness(level, machine);
            sum += own;
            if (own > loudest) {
                loudest = own;
                source = machine.getBlockPos();
            }
        }
        return new Noise(sum, source);
    }

    static float loudness(ServerLevel level, KineticBlockEntity machine) {
        float noise = Mth.clamp(Math.abs(machine.getSpeed()) / 64, 0.1F, 4);
        if (BlockStressValues.getImpact(machine.getBlockState().getBlock()) == 0) noise *= SHAFT;
        for (Direction side : Direction.values()) {
            if (level.getBlockState(machine.getBlockPos().relative(side)).is(BlockTags.DAMPENS_VIBRATIONS)) return noise * MUFFLED;
        }
        return noise;
    }

    private static void react(ServerLevel level, Noise noise) {
        float loud = noise.amount / IndustryConfig.NOISE_THRESHOLD.get();
        if (loud < 1) return;
        InfectedCall.attract(level, noise.source, IndustryConfig.NOISE_RADIUS.get());
        double chance = Math.min(IndustryConfig.RAID_MAX_CHANCE.get(), (loud - 1) * IndustryConfig.RAID_CHANCE.get() * (level.isNight() ? 2 : 1));
        if (level.random.nextDouble() < chance) raid(level, noise.source);
    }

    /** Brings a new group from the dark around the factory. Returns how many came. */
    public static int raid(ServerLevel level, BlockPos target) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return 0;
        int around = level.getEntitiesOfClass(Mob.class, new AABB(target).inflate(HEARD_FROM), SporeMobs::isSpore).size();
        if (around >= IndustryConfig.RAID_LIMIT.get()) return 0;

        int size = level.random.nextIntBetweenInclusive(1, IndustryConfig.RAID_SIZE.get()), came = 0;
        for (int i = 0; i < size; i++) {
            EntityType<? extends Mob> type = pick(level.random);
            Vec3 spot = SpawnSpots.near(level, type, target.getBottomCenter(), 24, 40, 12);
            Mob mob = spot == null ? null : type.create(level);
            if (mob == null) continue;
            mob.moveTo(spot.x, spot.y, spot.z, level.random.nextFloat() * 360, 0);
            EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.EVENT, null);
            if (!level.addFreshEntity(mob)) continue;
            mob.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.1);
            came++;
        }
        return came;
    }

    private static EntityType<? extends Mob> pick(RandomSource random) {
        if (random.nextFloat() < WORM_SHARE) return AddonEntities.FLESH_WORM.get();
        return switch (random.nextInt(4)) {
            case 0 -> Sentities.INF_VILLAGER.get();
            case 1 -> Sentities.INF_PILLAGER.get();
            default -> Sentities.INF_HUMAN.get();
        };
    }
}
