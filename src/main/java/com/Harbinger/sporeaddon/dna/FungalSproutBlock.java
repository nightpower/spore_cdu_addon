package com.Harbinger.sporeaddon.dna;

import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.Sentities;
import com.Harbinger.sporeaddon.AddonConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.EventHooks;

/** What a failed extraction leaves behind. Breaking it in time stops it, otherwise it becomes a Spore mound. */
public class FungalSproutBlock extends Block {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_3;
    private static final int STAGES = 4;

    public FungalSproutBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return box(4, 0, 4, 12, 4 + state.getValue(AGE) * 4, 12);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide && !oldState.is(this)) scheduleNextStage(level, pos, state.getValue(AGE));
    }

    /** The stages add up to exactly the configured time, whatever it is. */
    private void scheduleNextStage(Level level, BlockPos pos, int age) {
        int total = AddonConfig.SPROUT_GROWTH_TICKS.get();
        level.scheduleTick(pos, this, total * (age + 1) / STAGES - total * age / STAGES);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < STAGES - 1) {
            level.setBlock(pos, state.setValue(AGE, age + 1), UPDATE_CLIENTS);
            scheduleNextStage(level, pos, age + 1);
            return;
        }
        level.removeBlock(pos, false);
        Mound nest = Sentities.MOUND.get().create(level);
        if (nest == null) return;
        nest.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        EventHooks.finalizeMobSpawn(nest, level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        level.addFreshEntity(nest);
        level.playSound(null, pos, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 1, 0.6F);
    }
}
