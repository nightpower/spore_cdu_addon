package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.devourer.DevourerConfig;
import com.Harbinger.sporeaddon.devourer.DevourerNetwork;
import com.Harbinger.sporeaddon.devourer.Infection;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.Map;
import java.util.WeakHashMap;

/** The hunger bar, the damage bonus next to it and the mark on infected weapons. */
@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public final class DevourerClient {
    private static final ResourceLocation BAR = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/devourer_bar.png");
    private static final DevourerNetwork.Sync FULL = new DevourerNetwork.Sync(1, 0, 0, true, 0);
    private static final int WIDTH = 81, HEIGHT = 9;

    private static DevourerNetwork.Sync self = FULL;
    /** Working damage bonus of every player in sight, for the veins. */
    private static final Map<Player, Float> BONUS = new WeakHashMap<>();

    private DevourerClient() {}

    public static void sync(Player player, DevourerNetwork.Sync payload) {
        self = payload;
        show(player, payload.active() ? payload.bonus() : 0);
    }

    public static void show(Player player, float bonus) { BONUS.put(player, bonus); }

    static float bonus(Player player) { return Mutations.has(player, Mutation.DEVOURER) ? BONUS.getOrDefault(player, 0F) : 0; }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        self = FULL;
        BONUS.clear();
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.gameMode == null || !minecraft.gameMode.canHurtPlayer()
                || !Mutations.has(player, Mutation.DEVOURER)) return;
        int x = graphics.guiWidth() / 2 - 91;
        int y = graphics.guiHeight() - minecraft.gui.leftHeight;
        minecraft.gui.leftHeight += HEIGHT + 1;

        boolean low = self.hunger() < DevourerConfig.LOW_HUNGER.get();
        boolean blink = low && player.tickCount / 5 % 2 == 0;
        graphics.blit(BAR, x, y, 0, blink ? 2 * HEIGHT : 0, WIDTH, HEIGHT, WIDTH, 3 * HEIGHT);
        // The outermost two pixels on both sides are the frame
        int filled = self.hunger() <= 0 ? 0 : 2 + Mth.ceil(self.hunger() * (WIDTH - 4));
        graphics.blit(BAR, x, y, 0, HEIGHT, filled, HEIGHT, WIDTH, 3 * HEIGHT);

        if (Mutations.has(player, Mutation.HUNGER_BURST)) BurstClient.renderBar(graphics, player, self.charge());

        if (self.bonus() < 0.005F) return;
        y = graphics.guiHeight() - minecraft.gui.leftHeight;
        minecraft.gui.leftHeight += HEIGHT + 1;
        boolean divine = Mutations.has(player, Mutation.DIVINE_HUNGER);
        graphics.pose().pushPose();
        graphics.pose().translate(x, y - 0.5F, 0);
        graphics.pose().scale(0.625F, 0.625F, 1);
        MutationIcons.draw(graphics, divine ? Mutation.DIVINE_HUNGER.id : Mutation.FURY.id, 0, 0, self.active() ? 1 : 0.35F);
        graphics.pose().popPose();
        String text = "+" + Math.round(self.bonus() * 100) + "%";
        graphics.drawString(minecraft.font, text, x + 12, y + 1, self.active() ? 0xFFFF7A5C : 0xFF8A7E7E);
        if (self.nextExpiry() > 0) {
            int seconds = self.nextExpiry() / 20;
            graphics.drawString(minecraft.font, String.format("%d:%02d", seconds / 60, seconds % 60),
                    x + 16 + minecraft.font.width(text), y + 1, 0xFFAEA2A2);
        }
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (!Infection.isInfected(event.getItemStack())) return;
        Player player = event.getEntity();
        event.getToolTip().add(1, Component.translatable("tooltip.sporeaddon.infected").withStyle(ChatFormatting.DARK_RED));
        event.getToolTip().add(2, player != null && Mutations.has(player, Mutation.DEVOURER)
                ? Component.translatable("tooltip.sporeaddon.infected.bonus", Math.round(bonus(player) * 100)).withStyle(ChatFormatting.RED)
                : Component.translatable("tooltip.sporeaddon.infected.asleep").withStyle(ChatFormatting.GRAY));
    }
}
