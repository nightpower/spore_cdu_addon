package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** What a mutation looks like in the tree and on the HUD: a real item, mostly an organ or a weapon of Spore. */
final class MutationIcons {
    static final String CORE = "core";
    private static final String MEMORY = "memory.";

    /** The only place to change an icon. An item that does not exist leaves the addon's own icon of the same name. */
    private static final Map<String, String> ITEMS = Map.ofEntries(
            Map.entry(CORE, "spore:living_core"),
            Map.entry(Mutation.CLAWS.id, "spore:claw"),
            Map.entry(Mutation.ACID_GLANDS.id, "spore:acidic_gland"),
            Map.entry(Mutation.VAMPIRIC_TENDRILS.id, "spore:vampiric_syringe"),
            Map.entry(Mutation.CLEAVER_ARM.id, "spore:cleaver"),
            Map.entry(Mutation.CHITIN.id, "spore:armor_plate"),
            Map.entry(Mutation.SPINES.id, "spore:spine"),
            Map.entry(Mutation.REGENERATION.id, "spore:organoid_membrane"),
            Map.entry(Mutation.SPORE_SHIELD.id, "spore:shield"),
            Map.entry(Mutation.CLIMBING.id, "spore:claw_fragment"),
            Map.entry(Mutation.SINEWS.id, "spore:tendons"),
            Map.entry(Mutation.SPORE_DASH.id, "spore:inf_boots"),
            Map.entry(Mutation.WINGS.id, "spore:r_elytron"),
            Map.entry(Mutation.FACET_VISION.id, "spore:corrupted_record"),
            Map.entry(Mutation.ECHOLOCATION.id, "minecraft:goat_horn"),
            Map.entry(Mutation.VIBRATION_SENSE.id, "spore:nerves"),
            Map.entry(Mutation.PHEROMONES.id, "spore:scent_spawnegg"),
            Map.entry(Mutation.TENTACLE.id, "spore:innards"),
            Map.entry(Mutation.ABSORPTION_CONTROL.id, "spore:cerebrum"),
            Map.entry(Mutation.DEVOURER.id, "sporeaddon:hunger_seed"),
            Map.entry(Mutation.GRIP.id, "spore:mutated_fiber"),
            Map.entry(Mutation.DIGESTION.id, "spore:altered_spleen"),
            Map.entry(Mutation.WEAPON_REPAIR.id, "spore:scythe"),
            Map.entry(Mutation.ARMOR_REPAIR.id, "spore:inf_chest"),
            Map.entry(Mutation.FURY.id, "spore:armads"),
            Map.entry(Mutation.FULL_RESTORATION.id, "spore:inf_up_chest"),
            Map.entry(Mutation.DIVINE_HUNGER.id, "spore:amalgamated_heart"),
            Map.entry(Mutation.HUNGER_BURST.id, "spore:mutated_heart"),
            Map.entry(Mutation.GROUND_SLAM.id, "spore:mace"),
            Map.entry(Mutation.COCOON.id, "spore:shield_fragment"),
            Map.entry(Mutation.HARPOON.id, "spore:infected_spear"),
            Map.entry(Mutation.HEARTBEAT.id, "spore:milky_sack"),
            Map.entry(Mutation.FLESH_MEMORY.id, "spore:fleshy_bone"),
            Map.entry(Mutation.OFFSPRING.id, "spore:tumor"),
            Map.entry(Mutation.ORE_SENSE.id, "spore:hand"),
            // What the flesh remembers, drawn small on top of its icon
            Map.entry(MEMORY + "web", "minecraft:cobweb"),
            Map.entry(MEMORY + "bones", "minecraft:bone"),
            Map.entry(MEMORY + "explosion", "minecraft:gunpowder"),
            Map.entry(MEMORY + "blink", "minecraft:ender_pearl"),
            Map.entry(MEMORY + "fire", "minecraft:blaze_powder"),
            Map.entry(MEMORY + "acid", "spore:acid_vial"),
            Map.entry(MEMORY + "roar", "minecraft:goat_horn"));

    private static final Map<String, ItemStack> STACKS = new HashMap<>();

    private MutationIcons() {}

    /** Empty if the mutation has to do with the addon's own icon. */
    static ItemStack item(String name) {
        return STACKS.computeIfAbsent(name, key -> {
            ResourceLocation id = ITEMS.containsKey(key) ? ResourceLocation.tryParse(ITEMS.get(key)) : null;
            return id == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(id).map(ItemStack::new).orElse(ItemStack.EMPTY);
        });
    }

    /** The newest memory, 9 by 9. Nothing if there is none. */
    static void drawMemory(GuiGraphics graphics, MutationState state, int x, int y) {
        ItemStack stack = state.memories().isEmpty() ? ItemStack.EMPTY : item(MEMORY + state.memories().getLast());
        if (stack.isEmpty()) return;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 100);
        graphics.pose().scale(0.5625F, 0.5625F, 1);
        graphics.renderFakeItem(stack, 0, 0);
        graphics.pose().popPose();
    }

    /** 16 by 16, darkened to {@code shade}. */
    static void draw(GuiGraphics graphics, String name, int x, int y, float shade) {
        ItemStack stack = item(name);
        graphics.setColor(shade, shade, shade, 1);
        if (stack.isEmpty()) {
            graphics.blit(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/mutation/" + name + ".png"), x, y, 0, 0, 16, 16, 16, 16);
        } else {
            graphics.renderFakeItem(stack, x, y);
        }
        graphics.setColor(1, 1, 1, 1);
    }
}
