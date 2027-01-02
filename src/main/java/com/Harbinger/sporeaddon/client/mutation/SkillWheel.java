package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.devourer.DevourerConfig;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.MutationNetwork.Ability;
import com.Harbinger.sporeaddon.mutation.MutationState;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.Bloom;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.Harbinger.sporeaddon.mutation.skill.OreSense;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * All learned skills on one key: hold it, move the mouse to a skill and let go. It is no screen, so the player keeps
 * walking and the game goes on. Only the view stands still, because the mouse moves over the wheel.
 */
final class SkillWheel {
    private record Skill(Mutation mutation, Ability ability, KeyMapping key) {}

    /** In the order in which they lie on the wheel, clockwise from the top. */
    private static final List<Skill> SKILLS = List.of(
            new Skill(Mutation.HARPOON, Ability.HARPOON, MutationClient.HARPOON),
            new Skill(Mutation.SPORE_DASH, Ability.DASH, MutationClient.DASH),
            new Skill(Mutation.HEARTBEAT, Ability.HEARTBEAT, MutationClient.HEARTBEAT),
            new Skill(Mutation.ORE_SENSE, Ability.ORE_HAND, MutationClient.ORE_HAND),
            new Skill(Mutation.FACET_VISION, Ability.NIGHT_VISION, MutationClient.NIGHT_VISION),
            new Skill(Mutation.PHEROMONES, Ability.PHEROMONES, MutationClient.PHEROMONES),
            new Skill(Mutation.MANDARA, Ability.MANDARA, MutationClient.MANDARA),
            new Skill(Mutation.FLESH_MEMORY, Ability.MEMORY, MutationClient.MEMORY),
            new Skill(Mutation.OFFSPRING, Ability.OFFSPRING, MutationClient.OFFSPRING),
            new Skill(Mutation.HUNGER_BURST, Ability.BURST, MutationClient.BURST),
            new Skill(Mutation.COCOON, Ability.COCOON, MutationClient.COCOON),
            new Skill(Mutation.GROUND_SLAM, Ability.SLAM, MutationClient.GROUND_SLAM),
            new Skill(Mutation.CLEAVER_ARM, Ability.CLEAVER, MutationClient.CLEAVER));

    private static final float INNER = 36, OUTER = 90, MIDDLE = 64;
    /** The mouse has to leave this circle before a skill is chosen, and never gets further away than the outer one. */
    private static final float DEAD_ZONE = 16, LEASH = 60;
    private static final int BACK = 0xD81D1010;

    private static boolean open;
    private static List<Skill> shown = List.of();
    private static float mouseX, mouseY;
    private static double lastX, lastY;
    /** When a burst was started here. Nobody holds a key for it. */
    private static long burstSince = Long.MIN_VALUE;

    private SkillWheel() {}

    static boolean isOpen() { return open; }

    static void tick(Minecraft minecraft, LocalPlayer player) {
        boolean pressed = false;
        while (MutationClient.WHEEL.consumeClick()) pressed = true;
        if (pressed && !open && !stop(player)) open(minecraft, player);
        if (!open) return;
        if (minecraft.screen != null || minecraft.options.hideGui || !player.isAlive() || player.isSpectator()) {
            open = false;
        } else if (!MutationClient.WHEEL.isDown()) {
            open = false;
            Skill skill = selected();
            if (skill != null) use(player, skill);
        }
    }

    static void close() { open = false; }

    private static void open(Minecraft minecraft, LocalPlayer player) {
        if (minecraft.screen != null || minecraft.options.hideGui || player.isSpectator()) return;
        SymbiosisData data = Symbiosis.get(player);
        // Night vision is switched off and on with its own entry, so only the learned level counts
        shown = new ArrayList<>(SKILLS);
        shown.removeIf(skill -> data.mutationLevel(skill.mutation.id) <= 0);
        if (!data.symbiote() || shown.isEmpty()) {
            player.displayClientMessage(Component.translatable(data.symbiote() ? "message.sporeaddon.wheel.empty"
                    : "message.sporeaddon.mutation.not_symbiote"), true);
            return;
        }
        open = true;
        mouseX = mouseY = 0;
        lastX = minecraft.mouseHandler.xpos();
        lastY = minecraft.mouseHandler.ypos();
    }

    private static void use(LocalPlayer player, Skill skill) {
        if (skill.ability == Ability.BURST) burstSince = player.level().getGameTime();
        MutationClient.ask(skill.ability, player.input.forwardImpulse, player.input.leftImpulse);
    }

    /** Ends the cocoon, a flower that is still opening, or the burst that was started here. Returns false if there is nothing to end. */
    static boolean stop(LocalPlayer player) {
        if (SkillEffects.isInCocoon(player)) {
            MutationClient.ask(Ability.COCOON_STOP, 0, 0);
            return true;
        }
        Bloom bloom = Mandara.bloom(player);
        if (bloom != null && !bloom.open() && !bloom.isOver(player.level().getGameTime())) {
            MutationClient.ask(Ability.MANDARA_STOP, 0, 0);
            return true;
        }
        long since = player.level().getGameTime() - burstSince;
        if (since < 0 || since > DevourerConfig.BURST_HOLD.get() || !BurstGrowth.isOut(player)) return false;
        burstSince = Long.MIN_VALUE;
        MutationClient.ask(Ability.BURST_STOP, 0, 0);
        return true;
    }

    @Nullable
    private static Skill selected() {
        if (shown.isEmpty() || mouseX * mouseX + mouseY * mouseY < DEAD_ZONE * DEAD_ZONE) return null;
        float step = 360F / shown.size();
        // 0 is at the top, in the middle of the first one
        float angle = (float) Mth.atan2(mouseY, mouseX) * Mth.RAD_TO_DEG + 90 + step / 2;
        return shown.get(Mth.floor(Mth.positiveModulo(angle, 360) / step) % shown.size());
    }

    private static void follow(Minecraft minecraft) {
        double x = minecraft.mouseHandler.xpos(), y = minecraft.mouseHandler.ypos();
        double scale = minecraft.getWindow().getGuiScale();
        mouseX += (float) ((x - lastX) / scale);
        mouseY += (float) ((y - lastY) / scale);
        lastX = x;
        lastY = y;
        float far = Mth.sqrt(mouseX * mouseX + mouseY * mouseY);
        if (far <= LEASH) return;
        mouseX *= LEASH / far;
        mouseY *= LEASH / far;
    }

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!open || player == null || shown.isEmpty()) return;
        follow(minecraft);
        Skill selected = selected();
        MutationState state = Mutations.state(player);
        // Two lines of text have to fit below it
        float scale = Math.min(1, (graphics.guiHeight() / 2F - 34) / (OUTER + 4));
        int size = shown.size();
        float step = 360F / size;

        graphics.pose().pushPose();
        graphics.pose().translate(graphics.guiWidth() / 2F, graphics.guiHeight() / 2F, 0);
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1);
        float gap = size == 1 ? 0 : 1;
        for (int i = 0; i < size; i++) {
            Skill skill = shown.get(i);
            boolean chosen = skill == selected;
            int colour = MutationTreeScreen.colour(skill.mutation);
            float from = i * step - step / 2 - 90 + gap, to = from + step - 2 * gap, out = chosen ? 4 : 0;
            sector(graphics, INNER + out, OUTER + out, from, to, chosen ? 0xE8000000 | FastColor.ARGB32.lerp(0.35F, BACK, colour) & 0xFFFFFF : BACK);
            sector(graphics, OUTER + out - 2, OUTER + out, from, to, chosen ? colour : 0x90000000 | colour & 0xFFFFFF);
        }
        graphics.flush();
        for (int i = 0; i < size; i++) {
            Skill skill = shown.get(i);
            float angle = (i * step - 90) * Mth.DEG_TO_RAD, away = MIDDLE + (skill == selected ? 4 : 0);
            graphics.pose().pushPose();
            graphics.pose().translate(Mth.cos(angle) * away, Mth.sin(angle) * away, 0);
            icon(graphics, minecraft.font, player, state, skill);
            graphics.pose().popPose();
        }
        pointer(graphics);
        graphics.pose().popPose();
        if (selected != null) {
            int y = Math.round((OUTER + 4) * scale) + 5;
            Component title = title(selected, state), hint = hint(player, state, selected);
            // The hotbar lies right behind it
            int half = Math.max(minecraft.font.width(title), minecraft.font.width(hint)) / 2 + 4;
            graphics.pose().translate(0, 0, 250);
            graphics.fill(-half, y - 3, half, y + 21, 0xF01D1010);
            graphics.drawCenteredString(minecraft.font, title, 0, y, 0xFF000000 | MutationTreeScreen.colour(selected.mutation));
            graphics.drawCenteredString(minecraft.font, hint, 0, y + 11, 0xFFE8CFC0);
        }
        graphics.pose().popPose();
    }

    private static void icon(GuiGraphics graphics, Font font, LocalPlayer player, MutationState state, Skill skill) {
        graphics.pose().pushPose();
        graphics.pose().scale(1.5F, 1.5F, 1);
        MutationIcons.draw(graphics, skill.mutation.id, -8, -8, isUsable(player, state, skill) ? 1 : 0.35F);
        graphics.pose().popPose();
        if (skill.mutation == Mutation.FLESH_MEMORY) MutationIcons.drawMemory(graphics, state, 2, 2);
        graphics.pose().pushPose();
        // Above the item
        graphics.pose().translate(0, 0, 250);
        long wait = wait(player, state, skill);
        if (wait > 0) graphics.drawCenteredString(font, seconds(wait), 0, -4, 0xFFFFFFFF);
        if (!skill.key.isUnbound()) {
            graphics.pose().scale(0.5F, 0.5F, 1);
            graphics.drawCenteredString(font, skill.key.getTranslatedKeyMessage(), 0, 28, 0xFFCDBFB0);
        }
        graphics.pose().popPose();
    }

    private static void pointer(GuiGraphics graphics) {
        int x = Math.round(mouseX * (INNER - 6) / LEASH), y = Math.round(mouseY * (INNER - 6) / LEASH);
        graphics.fill(x - 2, y - 2, x + 2, y + 2, 0xFF1D1010);
        graphics.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFE6CF);
    }

    private static long wait(LocalPlayer player, MutationState state, Skill skill) {
        // An open flower takes orders
        if (skill.mutation == Mutation.MANDARA && Mandara.isOpen(player)) return 0;
        // Only the touch has to wait, not the hand
        if (skill.mutation == Mutation.ORE_SENSE) return 0;
        return state.remaining(skill.mutation.id, player.level().getGameTime());
    }

    private static String seconds(long ticks) { return String.valueOf((ticks + 19) / 20); }

    /** As far as the client can tell. The server decides. */
    private static boolean isUsable(LocalPlayer player, MutationState state, Skill skill) {
        return wait(player, state, skill) == 0 && missing(player, state, skill) == null;
    }

    @Nullable
    private static String missing(LocalPlayer player, MutationState state, Skill skill) {
        return switch (skill.mutation) {
            case GROUND_SLAM -> Mutations.isCleaverOut(player) ? null : "message.sporeaddon.slam.cleaver";
            case COCOON -> Mutations.has(player, Mutation.CHITIN) ? null : "message.sporeaddon.cocoon.no_chitin";
            case FLESH_MEMORY -> state.memories().isEmpty() ? "message.sporeaddon.memory.empty" : null;
            default -> null;
        };
    }

    private static Component title(Skill skill, MutationState state) {
        if (skill.mutation != Mutation.FLESH_MEMORY || state.memories().isEmpty()) return skill.mutation.title();
        return Component.translatable("gui.sporeaddon.wheel.memory", skill.mutation.title(),
                Component.translatable("memory.sporeaddon." + state.memories().getLast()));
    }

    private static Component hint(LocalPlayer player, MutationState state, Skill skill) {
        if (skill.mutation == Mutation.MANDARA && Mandara.isOpen(player)) {
            return Component.translatable("gui.sporeaddon.wheel.order", seconds(Mandara.bloom(player).until() - player.level().getGameTime()));
        }
        long wait = wait(player, state, skill);
        if (wait > 0) return Component.translatable("gui.sporeaddon.wheel.cooldown", seconds(wait));
        String missing = missing(player, state, skill);
        if (missing != null) return Component.translatable(missing);
        return switch (skill.mutation) {
            case CLEAVER_ARM -> onOff(Mutations.isCleaverOut(player));
            case ORE_SENSE -> onOff(OreSense.isOut(player));
            case FACET_VISION -> onOff(Mutations.has(player, Mutation.FACET_VISION));
            case PHEROMONES -> Mutations.isMasked(player) ? Component.translatable("gui.sporeaddon.wheel.active",
                    seconds(state.remaining(MutationAbilities.PHEROMONES_ACTIVE, player.level().getGameTime()))) : Component.translatable("gui.sporeaddon.wheel.ready");
            case COCOON, HUNGER_BURST, MANDARA -> Component.translatable("gui.sporeaddon.wheel.stop", MutationClient.WHEEL.getTranslatedKeyMessage());
            default -> Component.translatable("gui.sporeaddon.wheel.ready");
        };
    }

    private static Component onOff(boolean on) { return Component.translatable(on ? "gui.sporeaddon.wheel.on" : "gui.sporeaddon.wheel.off"); }

    /** A piece of a ring, angles in degrees clockwise from the right. */
    private static void sector(GuiGraphics graphics, float inner, float outer, float from, float to, int colour) {
        VertexConsumer buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        Matrix4f pose = graphics.pose().last().pose();
        int pieces = Math.max(1, Mth.ceil((to - from) / 3));
        for (int i = 0; i < pieces; i++) {
            float one = Mth.lerp((float) i / pieces, from, to) * Mth.DEG_TO_RAD, two = Mth.lerp((i + 1F) / pieces, from, to) * Mth.DEG_TO_RAD;
            buffer.addVertex(pose, Mth.cos(one) * outer, Mth.sin(one) * outer, 0).setColor(colour);
            buffer.addVertex(pose, Mth.cos(one) * inner, Mth.sin(one) * inner, 0).setColor(colour);
            buffer.addVertex(pose, Mth.cos(two) * inner, Mth.sin(two) * inner, 0).setColor(colour);
            buffer.addVertex(pose, Mth.cos(two) * outer, Mth.sin(two) * outer, 0).setColor(colour);
        }
    }
}
