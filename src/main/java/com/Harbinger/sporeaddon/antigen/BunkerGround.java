package com.Harbinger.sporeaddon.antigen;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.protection.Protection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Spore's growths come with the terrain of mushroom fields, before the protective blocks can keep them away. */
public final class BunkerGround {
    public static final ResourceKey<Structure> BUNKER =
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "antigen_bunker"));

    private BunkerGround() {}

    /** Whether the generator wants to grow the infection on the ground of a bunker. */
    public static boolean forbids(WorldGenRegion region, BlockPos pos, BlockState state) {
        if (!Protection.isInfection(state)) return false;
        ChunkAccess chunk = region.getChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()), ChunkStatus.STRUCTURE_REFERENCES);
        if (!chunk.hasAnyStructureReferences()) return false;
        Structure bunker = region.registryAccess().registryOrThrow(Registries.STRUCTURE).get(BUNKER);
        if (bunker == null) return false;
        for (long reference : chunk.getReferencesForStructure(bunker)) {
            StructureStart start = region.getChunk(ChunkPos.getX(reference), ChunkPos.getZ(reference), ChunkStatus.STRUCTURE_STARTS).getStartForStructure(bunker);
            if (start != null && start.isValid() && start.getBoundingBox().isInside(pos)) return true;
        }
        return false;
    }
}
