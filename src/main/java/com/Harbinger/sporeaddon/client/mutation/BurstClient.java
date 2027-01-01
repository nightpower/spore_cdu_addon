package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.MutationNetwork;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** What is seen of the devourer's burst besides the tentacles: the shaking body, the shaking screen and the charge bar. */
@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public final class BurstClient {
    private static final ResourceLocation BAR = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/burst_bar.png");
    private static final int WIDTH = 81, HEIGHT = 9;
    /** Ticks the screen goes on shaking after the blast, and how far away it is still felt. */
    private static final float AFTERSHOCK = 18, FELT = 24;
    private static final float DEGREES = 3.5F;

    private static final class Shake {
        final int ticks;
        int age;

        Shake(int ticks) { this.ticks = ticks; }

        float strength(float partialTick) { return Mth.square(Math.min(1, (age + partialTick) / ticks)) * 0.9F + 0.1F; }
    }

    /** By the id of the player. */
    private static final Map<Integer, Shake> SHAKES = new HashMap<>();
    private static float blast, blastLeft;
    @Nullable
    private static ClientLevel level;

    private BurstClient() {}

    public static void show(MutationNetwork.Burst packet) {
        if (packet.ticks() > 0) {
            SHAKES.put(packet.player(), new Shake(packet.ticks()));
            BurstGrowth.start(packet.player(), packet.ticks());
            return;
        }
        SHAKES.remove(packet.player());
        BurstGrowth.end(packet.player(), packet.ticks() == MutationNetwork.Burst.EXPLODED);
        Minecraft minecraft = Minecraft.getInstance();
        if (packet.ticks() != MutationNetwork.Burst.EXPLODED || minecraft.level == null || minecraft.player == null) return;
        Entity source = minecraft.level.getEntity(packet.player());
        if (source == null) return;
        float near = 1 - source.distanceTo(minecraft.player) / FELT;
        if (near <= 0) return;
        blast = near;
        blastLeft = AFTERSHOCK;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level) {
            level = minecraft.level;
            SHAKES.clear();
            BurstGrowth.clear();
            blastLeft = 0;
        }
        if (minecraft.isPaused()) return;
        if (blastLeft > 0) blastLeft--;
        BurstGrowth.tick();
        // The server ends it. This is only for the case that its word never comes
        SHAKES.values().removeIf(shake -> ++shake.age > shake.ticks + 20);
    }

    @SubscribeEvent
    public static void onPlayer(RenderPlayerEvent.Pre event) {
        Shake shake = SHAKES.get(event.getEntity().getId());
        if (shake == null) return;
        float strength = shake.strength(event.getPartialTick()), time = (event.getEntity().tickCount + event.getPartialTick()) * 2.9F;
        event.getPoseStack().translate(Mth.sin(time) * 0.07F * strength, 0, Mth.cos(time * 1.3F) * 0.07F * strength);
        event.getPoseStack().mulPose(Axis.ZP.rotationDegrees(Mth.sin(time * 1.7F) * 5 * strength));
    }

    /** After the camera of the tentacles has chosen its side. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) return;
        float partialTick = (float) event.getPartialTick();
        Shake shake = SHAKES.get(player.getId());
        float strength = shake == null ? 0 : shake.strength(partialTick) * 0.6F;
        if (blastLeft > 0) strength = Math.max(strength, blast * Math.max(0, blastLeft - partialTick) / AFTERSHOCK);
        // The game's own setting against motion sickness
        strength *= minecraft.options.screenEffectScale().get().floatValue() * DEGREES;
        if (strength <= 0) return;
        float time = player.tickCount + partialTick;
        event.setYaw(event.getYaw() + Mth.sin(time * 2.3F) * strength);
        event.setPitch(event.getPitch() + Mth.sin(time * 3.1F + 1) * strength);
        event.setRoll(event.getRoll() + Mth.sin(time * 1.9F + 2) * strength);
    }

    /** One row above the bars that are there already. */
    static void renderBar(GuiGraphics graphics, LocalPlayer player, float charge) {
        Minecraft minecraft = Minecraft.getInstance();
        int x = graphics.guiWidth() / 2 - 91, y = graphics.guiHeight() - minecraft.gui.leftHeight;
        minecraft.gui.leftHeight += HEIGHT + 1;
        boolean full = charge >= 0.999F;
        graphics.blit(BAR, x, y, 0, full && player.tickCount / 8 % 2 == 0 ? 2 * HEIGHT : 0, WIDTH, HEIGHT, WIDTH, 3 * HEIGHT);
        int filled = charge <= 0 ? 0 : 2 + Mth.ceil(Math.min(1, charge) * (WIDTH - 4));
        graphics.blit(BAR, x, y, 0, HEIGHT, filled, HEIGHT, WIDTH, 3 * HEIGHT);
    }
}
