package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.MutationState;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.Harbinger.sporeaddon.mutation.skill.OreSense;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

import java.util.EnumSet;
import java.util.Set;

/** Switches and cooldowns in the lower right corner. */
final class MutationHud {
    private static final Mutation[] SHOWN = {Mutation.CLEAVER_ARM, Mutation.ORE_SENSE, Mutation.FACET_VISION, Mutation.SPORE_DASH, Mutation.WINGS,
            Mutation.SPORE_SHIELD, Mutation.PHEROMONES, Mutation.TENTACLE, Mutation.CHITIN,
            Mutation.GROUND_SLAM, Mutation.COCOON, Mutation.HARPOON, Mutation.HEARTBEAT, Mutation.OFFSPRING, Mutation.FLESH_MEMORY,
            Mutation.MANDARA};
    /** They have their place on the wheel, here they only show how long it still takes. */
    private static final Set<Mutation> ONLY_WAITING = EnumSet.of(Mutation.GROUND_SLAM, Mutation.COCOON, Mutation.HARPOON, Mutation.HEARTBEAT,
            Mutation.OFFSPRING, Mutation.FLESH_MEMORY, Mutation.MANDARA);
    private static final int STEP = 18;

    private MutationHud() {}

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()) return;
        SymbiosisData data = Symbiosis.get(player);
        if (!data.symbiote()) return;
        MutationState state = Mutations.state(player);
        long now = player.level().getGameTime();

        int right = graphics.guiWidth() - 20, x = right;
        // Not into the hotbar and the slot of the other hand
        int end = graphics.guiWidth() / 2 + 91 + 29;
        int y = graphics.guiHeight() - 20;
        for (int i = SHOWN.length - 1; i >= 0; i--) {
            Mutation mutation = SHOWN[i];
            if (data.mutationLevel(mutation.id) <= 0) continue;
            // The armor is only of interest while it is growing back
            if (mutation == Mutation.CHITIN && Mutations.shedFor(player) == 0) continue;
            long wait = mutation == Mutation.CHITIN ? Mutations.shedFor(player) : state.remaining(mutation.id, now);
            boolean remembers = mutation == Mutation.FLESH_MEMORY && !state.memories().isEmpty();
            if (wait == 0 && !remembers && ONLY_WAITING.contains(mutation)) continue;
            boolean on = mutation == Mutation.CLEAVER_ARM ? Mutations.isCleaverOut(player) : mutation == Mutation.ORE_SENSE ? OreSense.isOut(player) : Mutations.has(player, mutation) && wait == 0;
            if (mutation == Mutation.PHEROMONES && Mutations.isMasked(player)) {
                on = true;
                wait = state.remaining(MutationAbilities.PHEROMONES_ACTIVE, now);
            }
            if (mutation == Mutation.MANDARA && Mandara.isOpen(player)) {
                on = true;
                wait = Mandara.bloom(player).until() - now;
            }
            if (x < end && x < right) {
                x = right;
                y -= STEP;
            }
            float shade = on ? 1 : 0.35F;
            MutationIcons.draw(graphics, mutation.id, x, y, shade);
            if (remembers) MutationIcons.drawMemory(graphics, state, x + 8, y - 1);
            if (wait > 0) {
                String seconds = String.valueOf((wait + 19) / 20);
                graphics.pose().pushPose();
                // Above the item
                graphics.pose().translate(0, 0, 200);
                graphics.drawString(minecraft.font, seconds, x + 17 - minecraft.font.width(seconds), y + 8, 0xFFFFFFFF);
                graphics.pose().popPose();
            }
            x -= STEP;
        }
    }
}
