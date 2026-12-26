package com.Harbinger.sporeaddon.protection;

import com.Harbinger.Spore.Sentities.Utility.InfectionTendril;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.InfectionDelay;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Finds out what the protective blocks cover and keeps infected blocks and Spore mobs from appearing there. */
public final class Protection {
    /** Blocks of Spore that people build with, and what cleaning leaves behind. */
    public static final TagKey<Block> ALLOWED =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "allowed_near_protection"));

    private Protection() {}

    public static boolean isInfection(BlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.MYCELIUM || block == AddonBlocks.FUNGAL_SPROUT.get()) return true;
        return block.builtInRegistryHolder().key().location().getNamespace().equals("spore") && !state.is(ALLOWED);
    }

    /** Whether this block must not be placed here. Asked for every block change, so the cheap test comes first. */
    public static boolean forbids(Level level, BlockPos pos, BlockState state) {
        return isInfection(state) && level instanceof ServerLevel server && covers(server, pos);
    }

    /** Whether a protective block is close enough to cover this position. */
    public static boolean covers(ServerLevel level, BlockPos pos) {
        int side = 0, up = 0;
        for (ProtectiveBlock.Tier tier : ProtectiveBlock.Tier.values()) {
            side = Math.max(side, ProtectionConfig.side(tier));
            up = Math.max(up, ProtectionConfig.up(tier));
        }
        int minX = pos.getX() - side, maxX = pos.getX() + side, minZ = pos.getZ() - side, maxZ = pos.getZ() + side;
        int minY = Math.max(level.getMinBuildHeight(), pos.getY() - up), maxY = Math.min(level.getMaxBuildHeight() - 1, pos.getY() + side);

        for (int chunkX = SectionPos.blockToSectionCoord(minX); chunkX <= SectionPos.blockToSectionCoord(maxX); chunkX++) {
            for (int chunkZ = SectionPos.blockToSectionCoord(minZ); chunkZ <= SectionPos.blockToSectionCoord(maxZ); chunkZ++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) continue;
                for (int sectionY = SectionPos.blockToSectionCoord(minY); sectionY <= SectionPos.blockToSectionCoord(maxY); sectionY++) {
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sectionY));
                    // Looks through the list of block kinds in the section, which rules out nearly all of them at once
                    if (section.hasOnlyAir() || !section.maybeHas(state -> state.getBlock() instanceof ProtectiveBlock)) continue;
                    int x0 = SectionPos.sectionToBlockCoord(chunkX), y0 = SectionPos.sectionToBlockCoord(sectionY), z0 = SectionPos.sectionToBlockCoord(chunkZ);
                    for (int y = Math.max(minY, y0); y <= Math.min(maxY, y0 + 15); y++) {
                        for (int z = Math.max(minZ, z0); z <= Math.min(maxZ, z0 + 15); z++) {
                            for (int x = Math.max(minX, x0); x <= Math.min(maxX, x0 + 15); x++) {
                                if (section.getBlockState(x & 15, y & 15, z & 15).getBlock() instanceof ProtectiveBlock block
                                        && reaches(block.tier, pos.getX() - x, pos.getY() - y, pos.getZ() - z)) return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean reaches(ProtectiveBlock.Tier tier, int dx, int dy, int dz) {
        int side = ProtectionConfig.side(tier);
        return Math.abs(dx) <= side && Math.abs(dz) <= side && dy >= -side && dy <= ProtectionConfig.up(tier);
    }

    /** Also stops a victim from rising as an infected. Mobs from a saved chunk and from spawn eggs are left alone. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)) return;
        if (SporeMobs.isSpore(mob) && !InfectionDelay.wasPlacedOnPurpose(mob) && covers(level, mob.blockPosition())) event.setCanceled(true);
    }

    /** Tendrils crawl in from outside and turn chests with food and spawners into nests. */
    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof InfectionTendril tendril && tendril.level() instanceof ServerLevel level
                && covers(level, tendril.blockPosition())) {
            tendril.discard();
            event.setCanceled(true);
        }
    }
}
