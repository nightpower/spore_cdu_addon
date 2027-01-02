package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.sporeaddon.AddonAttachments;
import com.Harbinger.sporeaddon.industry.defence.ShipSpace;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.protection.Protection;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * A hand of roots that feels for ore. On a wall it senses what lies straight behind it, on infected ground the whole connected
 * infection does the feeling. The server only allows the touch, the client looks for the ore in the blocks it knows anyway.
 */
public final class OreSense {
    private static final int LARGEST_WAVE = 40_000, LARGEST_VEIN = 64;

    /** @param depth blocks behind the surface, 0 is the wall itself */
    public record Found(BlockPos pos, int depth) {}

    private OreSense() {}

    /** Doubles with every level: 5, 10, 20. */
    public static int range(int level) { return (int) Math.round(SkillConfig.ORE_RANGE.get() * Math.pow(SkillConfig.ORE_RANGE_FACTOR.get(), Math.max(0, level - 1))); }

    /** Blocks to each side of the one that was touched. */
    public static int side(int level) { return SkillConfig.ORE_SIDE.get() + level - 1; }

    public static int waveRange(int level) { return SkillConfig.ORE_WAVE_RANGE.get() + SkillConfig.ORE_WAVE_RANGE_PER_LEVEL.get() * Math.max(0, level - 1); }

    public static int ticks(int level) { return SkillConfig.ORE_TIME.get() + SkillConfig.ORE_TIME_PER_LEVEL.get() * Math.max(0, level - 1); }

    public static boolean isOre(BlockState state) { return state.is(Tags.Blocks.ORES); }

    // ---- The hand ----

    /** An item in the hand takes its place, like with the cleaver. */
    public static boolean isOut(Player player) {
        return player.hasData(AddonAttachments.ORE_HAND.get()) && player.getData(AddonAttachments.ORE_HAND.get())
                && player.getMainHandItem().isEmpty() && Mutations.has(player, Mutation.ORE_SENSE);
    }

    public static void toggle(ServerPlayer player) {
        if (!Mutations.has(player, Mutation.ORE_SENSE)) return;
        boolean out = !player.getData(AddonAttachments.ORE_HAND.get());
        player.setData(AddonAttachments.ORE_HAND.get(), out);
        // There is only one arm for both
        if (out && Mutations.state(player).cleaver()) Mutations.setState(player, Mutations.state(player).withCleaver(false));
        player.level().playSound(null, player.blockPosition(), out ? SoundEvents.SCULK_BLOCK_SPREAD : SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1, 0.6F);
        if (out && !player.getMainHandItem().isEmpty()) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.cleaver.free_hand"), true);
        }
    }

    public static void putAway(ServerPlayer player) {
        if (player.getData(AddonAttachments.ORE_HAND.get())) player.setData(AddonAttachments.ORE_HAND.get(), false);
    }

    public static boolean touch(ServerPlayer player) {
        if (!isOut(player) || !MutationAbilities.isReady(player, Mutation.ORE_SENSE)) return false;
        Vec3 from = player.getEyePosition(), to = from.add(player.getLookAngle().scale(player.blockInteractionRange() + 0.5));
        BlockHitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        // There is no ground behind the wall of a ship
        if (hit.getType() != HitResult.Type.BLOCK || ShipSpace.isPlot(player.level(), hit.getLocation())) return false;
        BlockPos pos = hit.getBlockPos();
        boolean infected = Protection.isInfection(player.level().getBlockState(pos));
        player.causeFoodExhaustion(SkillConfig.ORE_EXHAUSTION.get().floatValue());
        MutationAbilities.spend(player, Mutation.ORE_SENSE, SkillConfig.ORE_COOLDOWN.get());
        SkillEffect.show(player, infected ? SkillEffect.Kind.ORE_WAVE : SkillEffect.Kind.ORE_TOUCH, hit.getDirection().get3DDataValue(),
                Vec3.atCenterOf(pos), ticks(Mutations.level(player, Mutation.ORE_SENSE)));
        player.level().playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.PLAYERS, 1.5F, 0.6F);
        player.level().playSound(null, pos, infected ? SoundEvents.WARDEN_HEARTBEAT : SoundEvents.SCULK_BLOCK_CHARGE, SoundSource.PLAYERS, 2, 0.7F);
        return true;
    }

    // ---- The search. Works on both sides ----

    /** Every ore straight behind this side of the block, the nearest first. */
    public static List<Found> ahead(Level level, BlockPos at, Direction face, int range, int side) {
        List<Found> found = new ArrayList<>();
        Direction into = face.getOpposite();
        Direction.Axis axis = face.getAxis();
        Direction right = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST, up = axis == Direction.Axis.Y ? Direction.SOUTH : Direction.UP;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int depth = 0; depth < range; depth++) {
            for (int a = -side; a <= side; a++) for (int b = -side; b <= side; b++) {
                pos.setWithOffset(at, into.getStepX() * depth + right.getStepX() * a + up.getStepX() * b,
                        into.getStepY() * depth + right.getStepY() * a + up.getStepY() * b,
                        into.getStepZ() * depth + right.getStepZ() * a + up.getStepZ() * b);
                if (isOre(level.getBlockState(pos))) found.add(new Found(pos.immutable(), depth));
            }
        }
        return found;
    }

    /** Runs through everything infected that hangs together, one block further with each step. */
    public static final class Wave {
        private final Level level;
        private final BlockPos start;
        private final int range, reach;
        private final LongOpenHashSet seen = new LongOpenHashSet(), ores = new LongOpenHashSet();
        private List<BlockPos> front = new ArrayList<>();
        private int size;

        /** @param reach how far from an infected block a vein may begin */
        public Wave(Level level, BlockPos start, int range, int reach) {
            this.level = level;
            this.start = start;
            this.range = range;
            this.reach = reach;
            seen.add(start.asLong());
            front.add(start);
        }

        public boolean isOver() { return front.isEmpty(); }

        /** The blocks it has got to last. */
        public List<BlockPos> front() { return front; }

        /** Returns the ore next to the front and moves on. Look at {@link #front()} before that. */
        public List<BlockPos> step() {
            List<BlockPos> found = new ArrayList<>(), next = new ArrayList<>();
            BlockPos.MutableBlockPos other = new BlockPos.MutableBlockPos();
            for (BlockPos pos : front) {
                for (Direction direction : Direction.values()) for (int i = 1; i <= reach; i++) {
                    other.setWithOffset(pos, direction.getStepX() * i, direction.getStepY() * i, direction.getStepZ() * i);
                    if (!ores.contains(other.asLong()) && isOre(level.getBlockState(other))) vein(other.immutable(), found);
                }
                for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                    other.setWithOffset(pos, x, y, z);
                    if (size >= LARGEST_WAVE || other.distSqr(start) > (double) range * range || !seen.add(other.asLong())
                            || !Protection.isInfection(level.getBlockState(other))) continue;
                    size++;
                    next.add(other.immutable());
                }
            }
            front = next;
            return found;
        }

        private void vein(BlockPos first, List<BlockPos> found) {
            ArrayDeque<BlockPos> open = new ArrayDeque<>();
            open.add(first);
            ores.add(first.asLong());
            for (int count = 0; count < LARGEST_VEIN && !open.isEmpty(); count++) {
                BlockPos pos = open.poll();
                found.add(pos);
                for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                    if (!ores.contains(near.asLong()) && isOre(level.getBlockState(near))) {
                        ores.add(near.asLong());
                        open.add(near.immutable());
                    }
                }
            }
            // Too large for one: the rest is found from the next block
            for (BlockPos left : open) ores.remove(left.asLong());
        }
    }
}
