package com.Harbinger.sporeaddon.client.jei;

import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.dna.DnaTags;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;

import java.util.ArrayList;
import java.util.List;

/** One page of the extractor: a kind of biomaterial with the loot of one branch. */
public record ExtractionRecipe(DnaBranch branch, boolean rare) {
    static List<ExtractionRecipe> all() {
        List<ExtractionRecipe> recipes = new ArrayList<>();
        for (DnaBranch branch : DnaBranch.values()) {
            if (DnaTags.lootOf(branch) == null) continue;
            recipes.add(new ExtractionRecipe(branch, true));
            recipes.add(new ExtractionRecipe(branch, false));
        }
        return recipes;
    }

    double baseChance() { return rare ? AddonConfig.RARE_CHANCE.get() : AddonConfig.COMMON_CHANCE.get(); }

    double bestChance() {
        return Math.min(100, baseChance() + AddonConfig.CATALYST_LIMIT.get() * AddonConfig.CATALYST_BONUS.get()
                + AddonConfig.RESONANCE_LIMIT.get() * AddonConfig.RESONANCE_BONUS.get());
    }
}
