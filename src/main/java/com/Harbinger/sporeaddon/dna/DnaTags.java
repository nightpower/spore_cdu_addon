package com.Harbinger.sporeaddon.dna;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Which items the extractor takes. Everything is decided by item tags, so a datapack can change it. */
public final class DnaTags {
    public static final TagKey<Item> COMMON_BIOMATERIAL = tag("biomaterial/common");
    public static final TagKey<Item> RARE_BIOMATERIAL = tag("biomaterial/rare");

    /** Vanilla loot per branch. Absorption is missing on purpose: that DNA comes from absorbing mobs. */
    private static final Map<DnaBranch, TagKey<Item>> LOOT = new EnumMap<>(DnaBranch.class);

    static {
        for (DnaBranch branch : new DnaBranch[]{DnaBranch.PREDATOR, DnaBranch.CARAPACE, DnaBranch.MOBILITY, DnaBranch.PERCEPTION}) {
            LOOT.put(branch, tag("dna_source/" + branch.getSerializedName()));
        }
    }

    private DnaTags() {}

    private static TagKey<Item> tag(String path) {
        return ItemTags.create(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, path));
    }

    public static boolean isRare(ItemStack stack) {
        return stack.is(RARE_BIOMATERIAL);
    }

    public static boolean isBiomaterial(ItemStack stack) {
        return isRare(stack) || stack.is(COMMON_BIOMATERIAL);
    }

    /** Loot that decides for this branch, or null if its DNA is not extracted. */
    @Nullable
    public static TagKey<Item> lootOf(DnaBranch branch) {
        return LOOT.get(branch);
    }

    /** Branch this loot belongs to, or null. If a datapack lists an item twice, the first branch wins. */
    @Nullable
    public static DnaBranch branchOf(ItemStack stack) {
        for (Map.Entry<DnaBranch, TagKey<Item>> entry : LOOT.entrySet()) {
            if (stack.is(entry.getValue())) return entry.getKey();
        }
        return null;
    }
}
