package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.MutationState;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/** Switches and cooldowns in the lower right corner. */
final class MutationHud {
    private static final Mutation[] SHOWN = {Mutation.CLEAVER_ARM, Mutation.FACET_VISION, Mutation.SPORE_DASH, Mutation.WINGS,
            Mutation.SPORE_SHIELD, Mutation.PHEROMONES, Mutation.TENTACLE, Mutation.CHITIN};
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

        int x = graphics.guiWidth() - 20;
        int y = graphics.guiHeight() - 20;
        for (int i = SHOWN.length - 1; i >= 0; i--) {
            Mutation mutation = SHOWN[i];
            if (data.mutationLevel(mutation.id) <= 0) continue;
            // The armor is only of interest while it is growing back
            if (mutation == Mutation.CHITIN && Mutations.shedFor(player) == 0) continue;
            long wait = mutation == Mutation.CHITIN ? Mutations.shedFor(player) : state.remaining(mutation.id, now);
            boolean on = mutation == Mutation.CLEAVER_ARM ? Mutations.isCleaverOut(player) : Mutations.has(player, mutation) && wait == 0;
            if (mutation == Mutation.PHEROMONES && Mutations.isMasked(player)) {
                on = true;
                wait = state.remaining(MutationAbilities.PHEROMONES_ACTIVE, now);
            }
            float shade = on ? 1 : 0.35F;
            MutationIcons.draw(graphics, mutation.id, x, y, shade);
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
