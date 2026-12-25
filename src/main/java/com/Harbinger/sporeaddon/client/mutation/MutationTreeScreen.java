package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.Cleaver;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationConfig;
import com.Harbinger.sporeaddon.mutation.MutationEvents;
import com.Harbinger.sporeaddon.mutation.MutationNetwork.Tree;
import com.Harbinger.sporeaddon.mutation.MutationNetwork.TreeRequest;
import com.Harbinger.sporeaddon.mutation.MutationState;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The neural net of mutations. It only shows the synced data and sends clicks, the server decides. */
public final class MutationTreeScreen extends Screen {
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/mutation_tree.png");
    private static final int WIDTH = 320;
    private static final int HEIGHT = 226;
    private static final int NODE = 22;
    private static final int CORE_X = 178;
    private static final int CORE_Y = 90;
    private static final int BUTTON_X = 226;
    private static final int BUTTON_WIDTH = 80;
    private static final int BUTTON_HEIGHT = 15;
    private static final int TEXT_WIDTH = 206;
    private static final int DESCRIPTION_LINES = 3;

    private record Node(int x, int y) {}

    /** Centres of the nodes inside the panel. */
    private static final Map<Mutation, Node> NODES = new EnumMap<>(Mutation.class);

    static {
        put(Mutation.CLAWS, 138, 66);
        put(Mutation.CLEAVER_ARM, 138, 32);
        put(Mutation.ACID_GLANDS, 102, 66);
        put(Mutation.VAMPIRIC_TENDRILS, 102, 32);
        put(Mutation.CLIMBING, 218, 60);
        put(Mutation.SINEWS, 218, 30);
        put(Mutation.SPORE_DASH, 254, 30);
        put(Mutation.WINGS, 290, 30);
        put(Mutation.FACET_VISION, 214, 90);
        put(Mutation.ECHOLOCATION, 241, 90);
        put(Mutation.VIBRATION_SENSE, 268, 90);
        put(Mutation.PHEROMONES, 295, 90);
        put(Mutation.CHITIN, 138, 112);
        put(Mutation.SPINES, 102, 112);
        put(Mutation.REGENERATION, 72, 112);
        put(Mutation.SPORE_SHIELD, 72, 142);
        put(Mutation.TENTACLE, 218, 120);
        put(Mutation.ABSORPTION_CONTROL, 262, 120);
    }

    private static Mutation selected = Mutation.CLAWS;

    private int left;
    private int top;
    private Button unlock;
    private Button unlockTen;
    private Button extra;
    private final List<Button> choices = new ArrayList<>();

    public MutationTreeScreen() { super(Component.translatable("gui.sporeaddon.mutation_tree")); }

    private static void put(Mutation mutation, int x, int y) { NODES.put(mutation, new Node(x, y)); }

    static ResourceLocation icon(String name) {
        return ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/mutation/" + name + ".png");
    }

    static int colour(DnaBranch branch) {
        return switch (branch) {
            case PREDATOR -> 0xFFE0403C;
            case CARAPACE -> 0xFF7F9CC8;
            case MOBILITY -> 0xFF38D4CC;
            case PERCEPTION -> 0xFFC8DC3C;
            case ABSORPTION -> 0xFFB452E0;
        };
    }

    private static Component branchName(DnaBranch branch) {
        return Component.translatable("branch.sporeaddon." + branch.getSerializedName());
    }

    private static void ask(Tree action, String id, int times) {
        PacketDistributor.sendToServer(new TreeRequest(action, id, times));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        int x = left + BUTTON_X;
        int y = top + 163;
        unlock = addRenderableWidget(Button.builder(CommonComponents.EMPTY, button -> ask(Tree.UNLOCK, selected.id, 1))
                .bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        unlockTen = addRenderableWidget(Button.builder(Component.literal("+10"), button -> ask(Tree.UNLOCK, selected.id, 10))
                .bounds(x + BUTTON_WIDTH - 28, y, 28, BUTTON_HEIGHT).build());
        extra = addRenderableWidget(Button.builder(CommonComponents.EMPTY, button -> {
            if (selected == Mutation.CLEAVER_ARM) ask(Tree.FEED_CLEAVER, "", 1);
            else ask(Tree.TOGGLE, selected.id, 1);
        }).bounds(x, y + BUTTON_HEIGHT + 2, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        choices.clear();
        for (DnaBranch branch : DnaBranch.values()) {
            if (branch == DnaBranch.ABSORPTION) continue;
            choices.add(addRenderableWidget(Button.builder(Component.literal("■").withColor(colour(branch)),
                            button -> ask(Tree.CHOOSE, branch.getSerializedName(), 1))
                    .bounds(x + choices.size() * 20, y + BUTTON_HEIGHT + 2, 19, BUTTON_HEIGHT)
                    .tooltip(Tooltip.create(Component.translatable("gui.sporeaddon.mutation.choose", branchName(branch)))).build()));
        }
        refreshButtons();
    }

    @Override
    public void tick() {
        if (minecraft == null || minecraft.player == null || !Symbiosis.isSymbiote(minecraft.player)) onClose();
        else refreshButtons();
    }

    private void refreshButtons() {
        if (minecraft == null || minecraft.player == null) return;
        Player player = minecraft.player;
        SymbiosisData data = Symbiosis.get(player);
        MutationState state = Mutations.state(player);
        int level = data.mutationLevel(selected.id);
        boolean affordable = Mutations.check(data, selected) == Mutations.Result.OK;
        boolean manyLevels = selected.maxLevel > 10 && level > 0 && level < selected.maxLevel;

        unlock.visible = level < selected.maxLevel;
        unlock.active = affordable;
        unlock.setWidth(manyLevels ? BUTTON_WIDTH - 30 : BUTTON_WIDTH);
        unlock.setMessage(Component.translatable(level == 0 ? "gui.sporeaddon.mutation.unlock"
                : manyLevels ? "gui.sporeaddon.mutation.upgrade_short" : "gui.sporeaddon.mutation.upgrade"));
        unlockTen.visible = manyLevels;
        unlockTen.active = affordable;

        boolean cleaver = selected == Mutation.CLEAVER_ARM;
        extra.visible = level > 0 && (cleaver || selected.toggleable);
        extra.active = !cleaver || !player.getOffhandItem().isEmpty();
        extra.setMessage(Component.translatable(cleaver ? "gui.sporeaddon.mutation.feed"
                : state.disabled().contains(selected.id) ? "gui.sporeaddon.mutation.turn_on" : "gui.sporeaddon.mutation.turn_off"));
        extra.setTooltip(cleaver ? Tooltip.create(Component.translatable("gui.sporeaddon.mutation.feed.tooltip")) : null);
        for (Button choice : choices) {
            choice.visible = selected == Mutation.ABSORPTION_CONTROL && level > 0;
            choice.active = state.choices() > 0;
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        graphics.blit(BACKGROUND, left, top, 0, 0, WIDTH, HEIGHT, 512, 256);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if (minecraft == null || minecraft.player == null) return;
        Player player = minecraft.player;
        SymbiosisData data = Symbiosis.get(player);
        graphics.drawCenteredString(font, title, left + WIDTH / 2, top + 4, 0xFFEADCF2);

        int y = top + 27;
        for (DnaBranch branch : DnaBranch.values()) {
            int colour = colour(branch);
            graphics.fill(left + 13, y, left + 16, y + 20, colour);
            Component name = branchName(branch);
            graphics.pose().pushPose();
            graphics.pose().translate(left + 19, y, 0);
            float scale = Math.min(0.75F, 30F / font.width(name));
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, name, 0, 1, 0xFFB8A8C4);
            graphics.pose().popPose();
            graphics.drawString(font, shorten(data.dna(branch)), left + 19, y + 10, 0xFFFFFFFF);
            y += 25;
        }

        for (Mutation mutation : Mutation.values()) {
            Node to = NODES.get(mutation);
            Node from = mutation.parent == null ? new Node(CORE_X, CORE_Y) : NODES.get(mutation.parent);
            boolean open = data.mutationLevel(mutation.id) > 0;
            line(graphics, from, to, open ? colour(mutation.branch) : dark(colour(mutation.branch)));
        }
        graphics.blit(icon("core"), left + CORE_X - 12, top + CORE_Y - 12, 24, 24, 0, 0, 16, 16, 16, 16);
        Mutation hovered = nodeAt(mouseX, mouseY);
        for (Mutation mutation : Mutation.values()) node(graphics, mutation, data, Mutations.state(player), mutation == hovered);
        details(graphics, player, data);
        if (hovered != null) graphics.renderComponentTooltip(font, tooltip(player, hovered), mouseX, mouseY);
    }

    /** The name, and for the cleaver also the enchantments it has absorbed. */
    private static List<Component> tooltip(Player player, Mutation mutation) {
        List<Component> lines = new ArrayList<>();
        lines.add(mutation.title());
        if (mutation == Mutation.CLEAVER_ARM) {
            Cleaver.weapon(player).getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()
                    .forEach(entry -> lines.add(Enchantment.getFullname(entry.getKey(), entry.getIntValue())));
        }
        return lines;
    }

    private static String shorten(int amount) {
        return amount < 10_000 ? String.valueOf(amount) : amount / 1000 + "k";
    }

    private static int dark(int colour) {
        return 0xFF000000 | (colour & 0xFEFEFE) >> 1;
    }

    private void line(GuiGraphics graphics, Node from, Node to, int colour) {
        int steps = Math.max(Math.abs(to.x - from.x), Math.abs(to.y - from.y));
        for (int i = 0; i <= steps; i++) {
            int x = left + from.x + Math.round((float) (to.x - from.x) * i / steps);
            int y = top + from.y + Math.round((float) (to.y - from.y) * i / steps);
            graphics.fill(x - 1, y - 1, x + 1, y + 1, colour);
        }
    }

    private void node(GuiGraphics graphics, Mutation mutation, SymbiosisData data, MutationState state, boolean hovered) {
        Node node = NODES.get(mutation);
        int x = left + node.x - NODE / 2;
        int y = top + node.y - NODE / 2;
        int level = data.mutationLevel(mutation.id);
        Mutations.Result result = Mutations.check(data, mutation);
        boolean dim = level == 0 || state.disabled().contains(mutation.id);
        int colour = colour(mutation.branch);

        graphics.fill(x - 1, y - 1, x + NODE + 1, y + NODE + 1, mutation == selected ? 0xFFFFFFFF : 0xFF08050C);
        graphics.fill(x, y, x + NODE, y + NODE, dim ? dark(colour) : colour);
        graphics.fill(x + 2, y + 2, x + NODE - 2, y + NODE - 2, hovered ? 0xFF2C2238 : 0xFF17111F);
        float shade = dim ? 0.4F : 1;
        graphics.setColor(shade, shade, shade, 1);
        graphics.blit(icon(mutation.id), x + 3, y + 3, 0, 0, 16, 16, 16, 16);
        graphics.setColor(1, 1, 1, 1);
        if (result == Mutations.Result.OK) {
            // A dot that breathes: this one can be bought now
            int alpha = 150 + Math.round(100 * Mth.sin((System.currentTimeMillis() % 1200) / 1200F * Mth.TWO_PI));
            graphics.fill(x + NODE - 4, y - 1, x + NODE + 1, y + 4, alpha << 24 | 0x7CFF6B);
        }
        if (mutation.maxLevel > 1 && level > 0) {
            String text = level + "/" + mutation.maxLevel;
            graphics.pose().pushPose();
            graphics.pose().translate(left + node.x, y + NODE - 2, 0);
            graphics.pose().scale(0.75F, 0.75F, 1);
            int half = font.width(text) / 2;
            graphics.fill(-half - 2, -1, half + 2, 9, 0xFF08050C);
            graphics.drawString(font, text, -half, 0, level >= mutation.maxLevel ? 0xFFFFD75E : 0xFFFFFFFF, false);
            graphics.pose().popPose();
        }
    }

    private void details(GuiGraphics graphics, Player player, SymbiosisData data) {
        int x = left + 14;
        int y = top + 164;
        int level = data.mutationLevel(selected.id);
        Component name = selected.maxLevel > 1
                ? Component.translatable("gui.sporeaddon.mutation.level", selected.title(), level, selected.maxLevel) : selected.title();
        graphics.drawString(font, name, x, y, colour(selected.branch));

        List<FormattedCharSequence> lines = font.split(describe(level), TEXT_WIDTH);
        for (int i = 0; i < Math.min(DESCRIPTION_LINES, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), x, y + 10 + i * 9, 0xFFC9BCD2);
        }
        graphics.drawString(font, status(player, data, level), x, y + 39, 0xFFFFFFFF);
    }

    private Component status(Player player, SymbiosisData data, int level) {
        Mutations.Result result = Mutations.check(data, selected);
        if (result == Mutations.Result.MAX_LEVEL) {
            if (selected == Mutation.ABSORPTION_CONTROL) {
                return Component.translatable("gui.sporeaddon.mutation.choices", Mutations.state(player).choices()).withColor(0xFFD75E);
            }
            return Component.translatable("gui.sporeaddon.mutation.max").withColor(0xFFD75E);
        }
        if (result == Mutations.Result.PARENT_LOCKED && selected.parent != null) {
            return Component.translatable("gui.sporeaddon.mutation.needs", selected.parent.title(), selected.parentLevel()).withColor(0xFF7A6B);
        }
        return Component.translatable("gui.sporeaddon.mutation.cost", selected.cost(level + 1), branchName(selected.branch))
                .withColor(result == Mutations.Result.OK ? 0x9CFF8A : 0xFF7A6B);
    }

    /** The description with the server's numbers. Mutations with levels show the current value and the next one. */
    private static Component describe(int level) {
        Object[] numbers = switch (selected) {
            case CLAWS -> new Object[]{steps(level, value -> 1 + MutationEvents.clawsBonus(value, 1))};
            case VAMPIRIC_TENDRILS -> new Object[]{percent(MutationConfig.VAMPIRIC_SHARE.get())};
            case ACID_GLANDS -> new Object[]{(MutationConfig.ACID_AMPLIFIER.get() + 1) * 10};
            case CLEAVER_ARM -> new Object[]{steps(level, value -> Cleaver.damage(value, 1)), MutationClient.CLEAVER.getTranslatedKeyMessage()};
            case CHITIN -> new Object[]{steps(level, value -> value * MutationConfig.CHITIN_ARMOR.get())};
            case SPINES -> new Object[]{number(MutationConfig.SPINES_DAMAGE.get())};
            case REGENERATION -> new Object[]{number(MutationConfig.REGENERATION_PER_SECOND.get()), MutationConfig.REGENERATION_MIN_FOOD.get()};
            case SPORE_SHIELD -> new Object[]{seconds(MutationConfig.SHIELD_COOLDOWN.get())};
            case SINEWS -> new Object[]{percent(MutationConfig.SINEWS_SPEED.get()), number(MutationConfig.SINEWS_JUMP.get())};
            case SPORE_DASH -> new Object[]{MutationClient.DASH.getTranslatedKeyMessage(), seconds(MutationConfig.DASH_COOLDOWN.get())};
            case WINGS -> new Object[]{MutationConfig.WINGS_FOOD.get(), seconds(MutationConfig.WINGS_COOLDOWN.get())};
            case FACET_VISION -> new Object[]{MutationClient.NIGHT_VISION.getTranslatedKeyMessage()};
            case ECHOLOCATION -> new Object[]{MutationConfig.ECHOLOCATION_RADIUS.get()};
            case VIBRATION_SENSE -> new Object[]{MutationConfig.VIBRATION_RADIUS.get()};
            case PHEROMONES -> new Object[]{MutationClient.PHEROMONES.getTranslatedKeyMessage(), seconds(MutationConfig.PHEROMONES_DURATION.get()),
                    seconds(MutationConfig.PHEROMONES_COOLDOWN.get())};
            case TENTACLE -> new Object[]{number(MutationConfig.TENTACLE_MAX_HEALTH.get())};
            default -> new Object[0];
        };
        return Component.translatable("mutation.sporeaddon." + selected.id + ".desc", numbers);
    }

    private interface Value { double at(int level); }

    private static String steps(int level, Value value) {
        if (level == 0) return number(value.at(1));
        return level >= selected.maxLevel ? number(value.at(level)) : number(value.at(level)) + " → " + number(value.at(level + 1));
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    private static String percent(double share) { return number(share * 100); }

    private static String seconds(int ticks) { return number(ticks / 20.0); }

    private Mutation nodeAt(double mouseX, double mouseY) {
        for (var entry : NODES.entrySet()) {
            if (Math.abs(mouseX - left - entry.getValue().x) <= NODE / 2.0 && Math.abs(mouseY - top - entry.getValue().y) <= NODE / 2.0) return entry.getKey();
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Mutation clicked = nodeAt(mouseX, mouseY);
        if (clicked == null) return super.mouseClicked(mouseX, mouseY, button);
        selected = clicked;
        refreshButtons();
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (MutationClient.TREE.matches(key, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
