package com.Harbinger.sporeaddon.industry.mixin;

import com.Harbinger.sporeaddon.antigen.AntigenContent;
import com.simibubi.create.foundation.recipe.DummyCraftingContainer;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/**
 * Create asks a mixing recipe what remains of its ingredients, but with a container of size 0 x 0, so nothing ever does.
 * This hands over the antigen, which has to come back with one charge less. Other items stay as Create treats them.
 */
@Mixin(DummyCraftingContainer.class)
public abstract class DummyCraftingContainerMixin {
    @Shadow @Final private NonNullList<ItemStack> inv;

    public CraftingInput asCraftInput() {
        List<ItemStack> kept = inv.stream().filter(stack -> stack.is(AntigenContent.ANTIGEN.get())).toList();
        return kept.isEmpty() ? CraftingInput.EMPTY : CraftingInput.of(kept.size(), 1, kept);
    }
}
