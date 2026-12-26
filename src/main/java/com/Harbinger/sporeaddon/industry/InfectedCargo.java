package com.Harbinger.sporeaddon.industry;

import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.InfectionDelay;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.protection.Protection;
import com.Harbinger.sporeaddon.protection.Protective;
import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Flesh kept in ordinary storage spoils the food beside it, and in large heaps a worm hatches. */
public final class InfectedCargo {
    public static final TagKey<Block> STORAGE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "cargo_storage"));
    public static final TagKey<Item> CONTAMINATED =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "contaminated_cargo"));

    private static final int INTERVAL = 400, CHUNKS = 4, WORM_EATS = 16;

    private InfectedCargo() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % INTERVAL != 130) return;
        if (!IndustryConfig.CARGO.get() || level.players().isEmpty() || !InfectionDelay.hasStarted(level)) return;
        Set<ChunkPos> chunks = new HashSet<>();
        for (ServerPlayer player : level.players()) ChunkPos.rangeClosed(player.chunkPosition(), CHUNKS).forEach(chunks::add);
        for (ChunkPos pos : chunks) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (chunk == null) continue;
            for (BlockEntity storage : new ArrayList<>(chunk.getBlockEntities().values())) {
                if (storage.getBlockState().is(STORAGE)) check(level, storage);
            }
        }
    }

    private static void check(ServerLevel level, BlockEntity storage) {
        IItemHandler items = open(level, storage);
        if (items == null) return;
        int flesh = contaminated(items);
        if (flesh == 0 || isSealed(level, storage)) return;
        if (level.random.nextDouble() < Math.min(1, flesh / 64.0) * IndustryConfig.SPOIL_CHANCE.get()) spoil(level, storage.getBlockPos(), items);
        if (IndustryConfig.CARGO_WORMS.get() && flesh >= IndustryConfig.WORM_CARGO.get()
                && level.random.nextDouble() < IndustryConfig.CARGO_WORM_CHANCE.get()) hatch(level, storage.getBlockPos(), items);
    }

    /** The content, or null if it must not be looked at: loot would be rolled, and a vault has one content for all its blocks. */
    @org.jetbrains.annotations.Nullable
    private static IItemHandler open(ServerLevel level, BlockEntity storage) {
        if (storage instanceof RandomizableContainer loot && loot.getLootTable() != null) return null;
        if (storage instanceof ItemVaultBlockEntity vault && !vault.isController()) return null;
        return level.getCapability(Capabilities.ItemHandler.BLOCK, storage.getBlockPos(), null);
    }

    public static int contaminated(IItemHandler items) {
        int count = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.is(CONTAMINATED)) count += stack.getCount();
        }
        return count;
    }

    /** Whether a protective block of any kind touches the storage, or the place is kept clean anyway. */
    public static boolean isSealed(ServerLevel level, BlockEntity storage) {
        BlockPos pos = storage.getBlockPos(), end = pos;
        if (storage instanceof ItemVaultBlockEntity vault) {
            int side = vault.getWidth() - 1, length = vault.getHeight() - 1;
            end = vault.getMainConnectionAxis() == Direction.Axis.X ? pos.offset(length, side, side) : pos.offset(side, side, length);
        }
        for (BlockPos part : BlockPos.betweenClosed(pos, end)) {
            for (Direction side : Direction.values()) {
                if (level.getBlockState(part.relative(side)).getBlock() instanceof Protective) return true;
            }
        }
        return Protection.covers(level, pos) || CleanAir.covers(level, pos);
    }

    /** Turns a little food into biomass. Everything that is not food is safe. */
    public static boolean spoil(ServerLevel level, BlockPos pos, IItemHandler items) {
        List<Integer> food = new ArrayList<>();
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.has(DataComponents.FOOD) && !stack.is(CONTAMINATED)) food.add(slot);
        }
        if (food.isEmpty()) return false;
        ItemStack spoiled = items.extractItem(food.get(level.random.nextInt(food.size())), level.random.nextIntBetweenInclusive(1, 4), false);
        if (spoiled.isEmpty()) return false;
        ItemStack left = ItemHandlerHelper.insertItem(items, new ItemStack(Sitems.BIOMASS.get(), spoiled.getCount()), false);
        if (!left.isEmpty()) Block.popResource(level, pos.above(), left);
        return true;
    }

    /** A worm eats its way out of the heap. */
    public static boolean hatch(ServerLevel level, BlockPos pos, IItemHandler items) {
        FleshWorm worm = AddonEntities.FLESH_WORM.get().create(level);
        if (worm == null) return false;
        BlockPos spot = null;
        for (BlockPos near : BlockPos.withinManhattan(pos, 2, 1, 2)) {
            if (level.noCollision(AddonEntities.FLESH_WORM.get().getSpawnAABB(near.getX() + 0.5, near.getY(), near.getZ() + 0.5))) {
                spot = near.immutable();
                break;
            }
        }
        if (spot == null) return false;
        worm.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, level.random.nextFloat() * 360, 0);
        net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(worm, level, level.getCurrentDifficultyAt(spot), MobSpawnType.EVENT, null);
        if (!level.addFreshEntity(worm)) return false;

        int hunger = WORM_EATS;
        for (int slot = 0; slot < items.getSlots() && hunger > 0; slot++) {
            if (items.getStackInSlot(slot).is(CONTAMINATED)) hunger -= items.extractItem(slot, hunger, false).getCount();
        }
        level.playSound(null, pos, SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 1, 0.6F);
        level.gameEvent(worm, GameEvent.CONTAINER_OPEN, pos);
        return true;
    }
}
