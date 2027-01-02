package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.OreSense;
import com.Harbinger.sporeaddon.mutation.skill.SkillConfig;
import com.Harbinger.sporeaddon.mutation.skill.SkillEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** What the hand of roots has touched: the growths on the wall, the impulse in the infected ground and the ore that was felt. */
final class OreScans {
    /** Everyone sees the growths, only the owner of the hand sees the ore. */
    static final List<Scan> SCANS = new ArrayList<>();
    private static final int MOST_ORES = 1500, GONE = 14;

    /** Only stalks and threads. Everything of Spore that looks like a blossom was not wanted here. */
    private static final String[] GROWTHS = {"growths_big", "growth_mycelium", "growth_mycelium"};

    /** A growth on the side of a block. {@code delay}: ticks until the threads have got there. */
    record Bud(BlockPos wall, BlockState state, float delay, float size, float yaw, float x, float z) {}

    /** A tentacle that crawls over the wall. Its way starts at the touched side, up is away from the wall. */
    record Root(List<Vec3> way, float phase) {}

    private static final int TENTACLES = 11;
    private static final float STEP = 0.25F, LIES = 0.035F;
    /** Ticks the tentacles need for a block. The growths come out behind their tips. */
    static final float PACE = 2.2F;

    /** How much of the tentacle is out after that time. */
    static float reach(Root root, float since) { return Mth.clamp(since / PACE / STEP / (root.way.size() - 1), 0, 1); }

    record Ore(BlockPos pos, int from) {}

    /** The sides of an infected block that can be seen. */
    record Glow(BlockPos pos, int sides, int from) {}

    static final class Scan {
        final int player, ticks;
        final BlockPos at;
        final Direction face;
        final boolean own;
        final List<Bud> buds = new ArrayList<>();
        final List<Root> roots = new ArrayList<>();
        final List<Ore> ores = new ArrayList<>();
        final List<Glow> glows = new ArrayList<>();
        @Nullable
        OreSense.Wave wave;
        /** When everything was found, or -1. */
        int age, doneAt = -1;
        private int lastFound;

        Scan(ClientLevel level, Player source, SkillEffect effect, boolean infected) {
            player = source.getId();
            ticks = effect.value();
            at = BlockPos.containing(effect.pos());
            face = Direction.from3DDataValue(effect.target());
            own = source == Minecraft.getInstance().player;
            int strength = Math.max(1, Mutations.level(source, Mutation.ORE_SENSE));
            grow(level, infected ? 3 : 4 + strength);
            if (infected) {
                wave = new OreSense.Wave(level, at, OreSense.waveRange(strength), SkillConfig.ORE_WAVE_REACH.get());
            } else {
                // The feeling goes into the wall one block per tick, after the hand has taken root
                if (own) for (OreSense.Found found : OreSense.ahead(level, at, face, OreSense.range(strength), OreSense.side(strength))) add(found.pos(), 6 + found.depth());
                doneAt = 6 + OreSense.range(strength);
            }
        }

        private void add(BlockPos pos, int from) {
            if (ores.size() >= MOST_ORES) return;
            ores.add(new Ore(pos, from));
            lastFound = Math.max(lastFound, from);
        }

        /** Over the wall from block to block, so that it goes around holes and steps. */
        private void grow(ClientLevel level, int radius) {
            RandomSource random = RandomSource.create(at.asLong() * 31 + face.ordinal());
            ArrayDeque<BlockPos> open = new ArrayDeque<>();
            Set<BlockPos> seen = new HashSet<>();
            open.add(at);
            seen.add(at);
            while (!open.isEmpty()) {
                BlockPos wall = open.poll();
                float distance = (float) Math.sqrt(wall.distSqr(at));
                float delay = 1 + distance * PACE + random.nextFloat() * 3, thin = 1 - Mth.square(distance / (radius + 1));
                if (random.nextFloat() < 0.25F + thin) {
                    buds.add(new Bud(wall, block("mycelium_veins"), delay, 1, random.nextInt(4) * 90, 0, 0));
                }
                for (int i = 0; i < 3; i++) {
                    if (random.nextFloat() > 0.85F * thin) continue;
                    buds.add(new Bud(wall, block(GROWTHS[random.nextInt(GROWTHS.length)]), delay + 2 + random.nextFloat() * 6, 0.35F + 0.45F * random.nextFloat(),
                            random.nextFloat() * 360, random.nextFloat() * 0.8F - 0.4F, random.nextFloat() * 0.8F - 0.4F));
                }
                for (Direction side : Direction.values()) {
                    if (side.getAxis() == face.getAxis()) continue;
                    for (int step : new int[]{0, 1, -1}) {
                        BlockPos next = wall.relative(side).relative(face, step);
                        if (next.distSqr(at) > radius * radius || !isSurface(level, next, face)) continue;
                        if (seen.add(next)) open.add(next);
                        break;
                    }
                }
            }
            for (int i = 0; i < TENTACLES; i++) crawl(level, random, (i + 0.7F * random.nextFloat()) * Mth.TWO_PI / TENTACLES, radius);
        }

        /** One tentacle away from the hand, flat on the wall, up and down its steps and as far as the wall goes. */
        private void crawl(ClientLevel level, RandomSource random, float turn, int radius) {
            List<Vec3> points = new ArrayList<>();
            float x = 0, z = 0, bend = (random.nextFloat() - 0.5F) * 0.12F, phase = random.nextFloat() * Mth.TWO_PI;
            int height = 0;
            double length = radius * (0.6 + 0.4 * random.nextFloat());
            for (int i = 0; i * STEP <= length; i++) {
                Vector3f way = face.getRotation().transform(new Vector3f(x, 0, z));
                BlockPos below = BlockPos.containing(Vec3.atCenterOf(at).add(way.x, way.y, way.z));
                boolean found = false;
                for (int step : new int[]{0, 1, -1}) {
                    if (!isSurface(level, below.relative(face, height + step), face)) continue;
                    // Along the edge, not through the block: up before it, down behind it
                    if (step != 0 && !points.isEmpty()) {
                        Vec3 edge = step > 0 ? points.getLast() : new Vec3(x, height + LIES, z);
                        for (int part = step > 0 ? 1 : 0; part < 4; part++) points.add(new Vec3(edge.x, height + LIES + step * part / 4F, edge.z));
                    }
                    height += step;
                    found = true;
                    break;
                }
                if (!found) break;
                points.add(new Vec3(x, height + LIES, z));
                turn += bend + 0.22F * Mth.sin(i * 0.55F + phase);
                x += Mth.cos(turn) * STEP;
                z += Mth.sin(turn) * STEP;
            }
            if (points.size() > 2) roots.add(new Root(points, phase));
        }

        private void tick(ClientLevel level) {
            age++;
            if (wave == null && age == end() - 34) {
                level.playLocalSound(at, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.PLAYERS, 1, 0.45F, false);
            }
            glows.removeIf(glow -> age - glow.from > GLOW);
            if (wave != null && !wave.isOver()) {
                for (BlockPos pos : wave.front()) {
                    int sides = 0;
                    if (level.getBlockState(pos).isSolidRender(level, pos)) for (Direction side : Direction.values()) {
                        BlockPos front = pos.relative(side);
                        if (!level.getBlockState(front).isSolidRender(level, front)) sides |= 1 << side.ordinal();
                    }
                    if (sides != 0) glows.add(new Glow(pos, sides, age));
                }
                List<BlockPos> found = wave.step();
                if (own) for (BlockPos pos : found) add(pos, age);
                if (wave.isOver()) doneAt = age;
            }
            if (age == doneAt && own && Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.displayClientMessage(ores.isEmpty() ? Component.translatable("message.sporeaddon.ore.none")
                        : Component.translatable("message.sporeaddon.ore.found", ores.size()), true);
            }
        }

        /**
         * Ticks since something that comes out after {@code delay} has come out. On a wall everything is drawn back in at the end the way
         * it came, the last first, so this runs backwards then.
         */
        float since(float delay, float partialTick) {
            float time = age + partialTick;
            return (wave == null ? Math.min(time, end() - time) : time) - delay;
        }

        boolean isDrawnIn() { return wave == null && age > end() / 2; }

        /** For the infected ground: 1, and down to 0 at the very end. */
        float left(float partialTick) { return wave == null ? 1 : Mth.clamp((end() - age - partialTick) / GONE, 0, 1); }

        private int end() { return Math.max(Math.max(doneAt, lastFound), age < doneAt || doneAt < 0 ? age : 0) + ticks; }

        boolean isGone() { return doneAt >= 0 && age > end(); }
    }

    /** Ticks that a side glows after the impulse has gone through. */
    static final int GLOW = 16;

    private OreScans() {}

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("spore", name)).orElse(Sblocks.BIOMASS_BULB.get()).defaultBlockState();
    }

    static boolean isSurface(ClientLevel level, BlockPos wall, Direction face) {
        BlockPos front = wall.relative(face);
        return level.getBlockState(wall).isFaceSturdy(level, wall, face) && !level.getBlockState(front).isSolidRender(level, front)
                && !level.getBlockState(front).isFaceSturdy(level, front, face.getOpposite());
    }

    static void start(ClientLevel level, Player source, SkillEffect effect, boolean infected) {
        SCANS.removeIf(scan -> scan.player == source.getId() && scan.at.equals(BlockPos.containing(effect.pos())));
        SCANS.add(new Scan(level, source, effect, infected));
    }

    static void tick(ClientLevel level) {
        SCANS.forEach(scan -> scan.tick(level));
        SCANS.removeIf(Scan::isGone);
    }

    /** How far the fingers are spread: 1 right after a touch of that player, then back to 0. */
    static float pressed(Player player, float partialTick) {
        float most = 0;
        for (Scan scan : SCANS) if (scan.player == player.getId()) most = Math.max(most, 1 - (scan.age + partialTick) / 16);
        return Mth.clamp(most, 0, 1);
    }

    /** All ore that is felt now, the furthest first, because they are drawn through the walls and over each other. */
    static List<Ore> visible(Vec3 camera, Scan scan) {
        List<Ore> ores = new ArrayList<>();
        for (Ore ore : scan.ores) if (scan.age >= ore.from) ores.add(ore);
        ores.sort(Collections.reverseOrder(java.util.Comparator.comparingDouble(ore -> ore.pos.distToCenterSqr(camera))));
        return ores;
    }
}
