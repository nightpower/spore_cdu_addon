package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.devourer.DevourerConfig;
import com.Harbinger.sporeaddon.devourer.Food;
import com.Harbinger.sporeaddon.devourer.HungerBurst;
import com.Harbinger.sporeaddon.mutation.Cleaver;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationConfig;
import com.Harbinger.sporeaddon.mutation.MutationEvents;
import com.Harbinger.sporeaddon.mutation.MutationNetwork.Tree;
import com.Harbinger.sporeaddon.mutation.MutationNetwork.TreeRequest;
import com.Harbinger.sporeaddon.mutation.MutationState;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.Cocoon;
import com.Harbinger.sporeaddon.mutation.skill.GroundSlam;
import com.Harbinger.sporeaddon.mutation.skill.Harpoon;
import com.Harbinger.sporeaddon.mutation.skill.Heartbeat;
import com.Harbinger.sporeaddon.mutation.skill.Mandara;
import com.Harbinger.sporeaddon.mutation.skill.OreSense;
import com.Harbinger.sporeaddon.mutation.skill.SkillConfig;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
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
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The living graph of mutations: drag a node or the view, zoom with the wheel, click to select.
 * It only shows the synced data and sends clicks, the server decides.
 */
public final class MutationTreeScreen extends Screen {
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/mutation_tree.png");
    private static final int WIDTH = 354;
    private static final int HEIGHT = 226;
    /** The background sheet has room around the panel for the mushrooms that grow out of its sides. */
    private static final int BORDER_X = 16;
    private static final int BORDER_Y = 8;
    private static final int GRAPH_X = 89;
    private static final int GRAPH_Y = 20;
    private static final int GRAPH_WIDTH = 254;
    private static final int GRAPH_HEIGHT = 135;
    private static final int BUTTON_X = 260;
    private static final int BUTTON_WIDTH = 80;
    private static final int BUTTON_HEIGHT = 15;
    private static final int TEXT_WIDTH = 240;
    private static final int DESCRIPTION_LINES = 3;
    /** Room for the name of a branch. */
    private static final int NAME_WIDTH = 64;
    private static final ResourceLocation NODE = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/mutation_node.png");
    private static final int NODE_SIZE = 32;

    /** Kept while the game runs, so the tree is found the way it was left. */
    private static final MutationGraph GRAPH = createGraph();
    private static final GraphView VIEW = new GraphView();
    private static boolean placed;

    private static Mutation selected = Mutation.CLAWS;

    /** The window grows with the screen. Everything in here, the mouse too, counts in units of this size. */
    private float scale = 1;
    private int left;
    private int top;
    private Button unlock;
    private Button unlockTen;
    private Button extra;
    private long lastFrame;
    /** Where on the node the mouse has taken hold of it. */
    private float gripX, gripY;
    private int pressedNode = -1;
    private boolean panning;
    private final List<Button> choices = new ArrayList<>();

    public MutationTreeScreen() { super(Component.translatable("gui.sporeaddon.mutation_tree")); }

    private static int index(Mutation mutation) { return mutation.ordinal() + 1; }

    /** Null for the core and for no node at all. */
    @Nullable
    private static Mutation mutation(int node) { return node <= 0 ? null : Mutation.values()[node - 1]; }

    /** Every branch starts in a direction of its own, the springs do the rest. */
    private static MutationGraph createGraph() {
        int size = Mutation.values().length + 1;
        int[] parents = new int[size];
        float[] x = new float[size], y = new float[size];
        parents[0] = -1;
        for (Mutation mutation : Mutation.values()) {
            int node = index(mutation);
            parents[node] = mutation.parent == null ? 0 : index(mutation.parent);
            int depth = 1;
            for (Mutation up = mutation.parent; up != null; up = up.parent) depth++;
            float angle = switch (mutation.branch) {
                case PREDATOR -> 205;
                case CARAPACE -> 150;
                case MOBILITY -> -25;
                case PERCEPTION -> 28;
                case ABSORPTION -> mutation.isDevourer() ? 90 + spread(mutation) : -90;
            };
            // The cleaver forks off the claws
            if (mutation == Mutation.CLEAVER_ARM) angle += 35;
            // And these off the middle of their branches. Found by trying until no link crossed another one
            angle += switch (mutation) {
                case GROUND_SLAM -> 40;
                case COCOON -> 25;
                case HARPOON -> -17;
                case HEARTBEAT -> -18;
                case FLESH_MEMORY -> 25;
                default -> 0;
            };
            x[node] = Mth.cos(angle * Mth.DEG_TO_RAD) * 38 * depth;
            y[node] = Mth.sin(angle * Mth.DEG_TO_RAD) * 30 * depth;
        }
        MutationGraph graph = new MutationGraph(parents, x, y);
        graph.settle(20);
        return graph;
    }

    /** The tracks of the devourer fan out below the core. */
    private static float spread(Mutation mutation) {
        return switch (mutation) {
            case OFFSPRING -> 50;
            case GRIP -> 40;
            case ARMOR_REPAIR -> 18;
            case WEAPON_REPAIR -> -8;
            case FURY -> -26;
            case DIGESTION -> -44;
            default -> 0;
        };
    }

    static int colour(Mutation mutation) { return mutation.isDevourer() ? 0xFFB4283C : colour(mutation.branch); }

    static int colour(DnaBranch branch) {
        return switch (branch) {
            case PREDATOR -> 0xFFC8402E;
            case CARAPACE -> 0xFFCDBFB0;
            case MOBILITY -> 0xFF6A97A6;
            case PERCEPTION -> 0xFFDE9636;
            case ABSORPTION -> 0xFF8E9448;
        };
    }

    private static Component branchName(DnaBranch branch) {
        return Component.translatable("branch.sporeaddon." + branch.getSerializedName());
    }

    private static void ask(Tree action, String id, int times) {
        PacketDistributor.sendToServer(new TreeRequest(action, id, times));
    }

    /** As large as fits, but in whole pixels of the monitor, or the letters would be uneven. */
    static float scale(int width, int height, double guiScale) {
        double fits = Math.min((double) width / (WIDTH + 2 * BORDER_X), (double) height / (HEIGHT + 2 * BORDER_Y));
        return (float) (Math.max(1, Math.floor(fits * guiScale)) / guiScale);
    }

    @Override
    protected void init() {
        scale = scale(width, height, minecraft.getWindow().getGuiScale());
        left = Math.round((width / scale - WIDTH) / 2);
        top = Math.round((height / scale - HEIGHT) / 2);
        int x = left + BUTTON_X;
        int y = top + 163;
        unlock = addRenderableWidget(new FleshButton(x, y, BUTTON_WIDTH, BUTTON_HEIGHT, CommonComponents.EMPTY,
                button -> ask(Tree.UNLOCK, selected.id, 1)));
        unlockTen = addRenderableWidget(new FleshButton(x + BUTTON_WIDTH - 28, y, 28, BUTTON_HEIGHT, Component.literal("+10"),
                button -> ask(Tree.UNLOCK, selected.id, 10)));
        extra = addRenderableWidget(new FleshButton(x, y + BUTTON_HEIGHT + 2, BUTTON_WIDTH, BUTTON_HEIGHT, CommonComponents.EMPTY, button -> {
            if (selected == Mutation.CLEAVER_ARM) ask(Tree.FEED_CLEAVER, "", 1);
            else ask(Tree.TOGGLE, selected.id, 1);
        }));

        choices.clear();
        for (DnaBranch branch : DnaBranch.values()) {
            if (branch == DnaBranch.ABSORPTION) continue;
            Button choice = new FleshButton(x + choices.size() * 20, y + BUTTON_HEIGHT + 2, 19, BUTTON_HEIGHT,
                    Component.literal("■").withColor(colour(branch)), button -> ask(Tree.CHOOSE, branch.getSerializedName(), 1));
            choice.setTooltip(Tooltip.create(Component.translatable("gui.sporeaddon.mutation.choose", branchName(branch))));
            choices.add(addRenderableWidget(choice));
        }

        Button recentre = addRenderableWidget(new FleshButton(left + GRAPH_X + GRAPH_WIDTH - 15, top + GRAPH_Y + 3, 12, 12, Component.literal("⌂"),
                button -> VIEW.fit(GRAPH)));
        recentre.setTooltip(Tooltip.create(Component.translatable("gui.sporeaddon.mutation.recentre")));

        VIEW.area(left + GRAPH_X, top + GRAPH_Y, GRAPH_WIDTH, GRAPH_HEIGHT);
        if (!placed) VIEW.fit(GRAPH);
        placed = true;
        GRAPH.release();
        pressedNode = -1;
        panning = false;
        lastFrame = Util.getMillis();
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
        graphics.blit(BACKGROUND, left - BORDER_X, top - BORDER_Y, 0, 0, WIDTH + 2 * BORDER_X, HEIGHT + 2 * BORDER_Y, 512, 256);
    }

    @Override
    public void render(GuiGraphics graphics, int screenMouseX, int screenMouseY, float partialTick) {
        if (minecraft == null || minecraft.player == null) return;
        renderTransparentBackground(graphics);
        int mouseX = Mth.floor(screenMouseX / scale), mouseY = Mth.floor(screenMouseY / scale);
        graphics.pose().pushPose();
        graphics.pose().scale(scale, scale, 1);
        super.render(graphics, mouseX, mouseY, partialTick);
        Player player = minecraft.player;
        SymbiosisData data = Symbiosis.get(player);
        graphics.drawCenteredString(font, title, left + WIDTH / 2, top + 4, 0xFFFFE6CF);

        int y = top + 27;
        for (DnaBranch branch : DnaBranch.values()) {
            int colour = colour(branch);
            graphics.fill(left + 13, y, left + 16, y + 20, colour);
            Component name = branchName(branch);
            graphics.pose().pushPose();
            graphics.pose().translate(left + 19, y, 0);
            float shrink = Math.min(1, (float) NAME_WIDTH / font.width(name));
            graphics.pose().scale(shrink, shrink, 1);
            graphics.drawString(font, name, 0, 1, 0xFFD9B3A2);
            graphics.pose().popPose();
            graphics.drawString(font, shorten(data.dna(branch)), left + 19, y + 10, 0xFFFFFFFF);
            y += 25;
        }

        long now = Util.getMillis();
        GRAPH.advance((now - lastFrame) / 1000F, MutationClientConfig.GRAPH_IDLE_MOTION.get());
        lastFrame = now;
        // While something is dragged, the mouse holds on to it
        int hovered = pressedNode >= 0 ? pressedNode : panning ? -1 : VIEW.nodeAt(GRAPH, mouseX, mouseY);
        graph(graphics, data, Mutations.state(player), hovered);
        details(graphics, player, data);
        graphics.pose().popPose();
        // Tooltips keep the size they have everywhere
        if (hovered == 0) graphics.renderTooltip(font, Component.translatable("gui.sporeaddon.mutation.core"), screenMouseX, screenMouseY);
        else if (hovered > 0 && GRAPH.held() < 0) graphics.renderComponentTooltip(font, tooltip(player, data, mutation(hovered)), screenMouseX, screenMouseY);
    }

    private void graph(GuiGraphics graphics, SymbiosisData data, MutationState state, int hovered) {
        // The only thing that does not follow the pose
        graphics.enableScissor(Mth.floor((left + GRAPH_X) * scale), Mth.floor((top + GRAPH_Y) * scale),
                Mth.ceil((left + GRAPH_X + GRAPH_WIDTH) * scale), Mth.ceil((top + GRAPH_Y + GRAPH_HEIGHT) * scale));
        for (Mutation mutation : Mutation.values()) {
            int node = index(mutation);
            boolean lit = hovered < 0 || hovered == node || hovered == GRAPH.parent(node);
            link(graphics, mutation, GRAPH.parent(node), data.mutationLevel(mutation.id) > 0, lit);
            for (Mutation other : mutation.alsoNeeds()) {
                // Only while one looks at them, they would clutter the tree
                if (hovered == node || hovered < 0 && selected == mutation) {
                    link(graphics, mutation, index(other), data.mutationLevel(mutation.id) > 0, true);
                }
            }
        }
        for (int node = 0; node < GRAPH.size; node++) {
            if (node != hovered) node(graphics, node, data, state, false, hovered < 0 || GRAPH.linked(node, hovered));
        }
        // Last, so that it lies on top of its neighbours
        if (hovered >= 0) node(graphics, hovered, data, state, true, true);
        graphics.disableScissor();
    }

    /** The name and what the next level takes, for the cleaver also the enchantments it has absorbed. */
    private static List<Component> tooltip(Player player, SymbiosisData data, Mutation mutation) {
        List<Component> lines = new ArrayList<>();
        lines.add(mutation.title().copy().withColor(colour(mutation)));
        lines.add(status(player, data, mutation));
        if (mutation == Mutation.CLEAVER_ARM) {
            Cleaver.weapon(player).getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).entrySet()
                    .forEach(entry -> lines.add(Enchantment.getFullname(entry.getKey(), entry.getIntValue())));
        }
        return lines;
    }

    private static String shorten(int amount) {
        return amount < 10_000 ? String.valueOf(amount) : amount / 1000 + "k";
    }

    private static int fade(int colour, float share) {
        return 0xFF000000 | (int) ((colour >> 16 & 255) * share) << 16 | (int) ((colour >> 8 & 255) * share) << 8 | (int) ((colour & 255) * share);
    }

    /** A vessel between two nodes. Blood runs through it once the mutation has grown. */
    private void link(GuiGraphics graphics, Mutation mutation, int parent, boolean open, boolean lit) {
        int node = index(mutation);
        float x = VIEW.toScreenX(GRAPH.x(parent)), y = VIEW.toScreenY(GRAPH.y(parent));
        float dx = VIEW.toScreenX(GRAPH.x(node)) - x, dy = VIEW.toScreenY(GRAPH.y(node)) - y;
        float length = Mth.sqrt(dx * dx + dy * dy) / VIEW.zoom();
        int colour = fade(colour(mutation), (open ? 0.85F : 0.32F) * (lit ? 1 : 0.35F));
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.mulPose(Axis.ZP.rotation((float) Mth.atan2(dy, dx)));
        pose.scale(VIEW.zoom(), VIEW.zoom(), 1);
        pose.translate(0, -0.5F, 0);
        int end = Math.round(length);
        graphics.fill(0, -1, end, 2, 0xFF140B0B);
        graphics.fill(0, open ? -1 : 0, end, open ? 2 : 1, colour);
        if (open && lit) {
            float share = (Util.getMillis() % 2400) / 2400F;
            pose.translate(share * length, 0, 0);
            graphics.fill(-2, -1, 2, 2, 0xFFFFE6CF);
        }
        pose.popPose();
    }

    private void node(GuiGraphics graphics, int node, SymbiosisData data, MutationState state, boolean hovered, boolean lit) {
        Mutation mutation = mutation(node);
        int level = mutation == null ? 1 : data.mutationLevel(mutation.id);
        Mutations.Result result = mutation == null ? Mutations.Result.MAX_LEVEL : Mutations.check(data, mutation);
        boolean open = level > 0 && (mutation == null || !state.disabled().contains(mutation.id));
        boolean buyable = result == Mutations.Result.OK;
        float bright = (open ? 1 : result == Mutations.Result.PARENT_LOCKED ? 0.3F : 0.6F) * (lit ? 1 : 0.35F);
        int colour = fade(mutation == null ? 0xFFB98A7C : colour(mutation), bright);

        var pose = graphics.pose();
        pose.pushPose();
        // Items are drawn high above the page, so what lies on top has to be higher still
        pose.translate(VIEW.toScreenX(GRAPH.x(node)), VIEW.toScreenY(GRAPH.y(node)), hovered ? 170 : 0);
        float scale = VIEW.zoom() * (node == 0 ? 1.15F : 1) * (hovered ? 1.08F : 1);
        pose.scale(scale, scale, 1);
        if (mutation != null && mutation == selected) disc(graphics, buyable ? 16 : 14.5F, 0xFFFFF1E4);
        if (buyable && lit) {
            // A breathing glow: this one can be bought now
            float breath = 0.5F + 0.5F * Mth.sin((Util.getMillis() % 1600) / 1600F * Mth.TWO_PI);
            if (mutation != selected) disc(graphics, 14.5F + 2 * breath, 0x66A8E070);
            disc(graphics, 14, 0xFFA8E070);
        }

        pose.pushPose();
        // The cell is 32 pixels wide and the node 26 units
        pose.scale(26 / 32F, 26 / 32F, 1);
        float inside = open ? 1.35F * (lit ? 1 : 0.5F) : 0.75F;
        graphics.setColor(inside, inside, inside, 1);
        graphics.blit(NODE, -16, -16, 32, 0, NODE_SIZE, NODE_SIZE, 64, 32);
        graphics.setColor((colour >> 16 & 255) / 255F, (colour >> 8 & 255) / 255F, (colour & 255) / 255F, 1);
        graphics.blit(NODE, -16, -16, 0, 0, NODE_SIZE, NODE_SIZE, 64, 32);
        graphics.setColor(1, 1, 1, 1);
        pose.popPose();
        MutationIcons.draw(graphics, mutation == null ? MutationIcons.CORE : mutation.id, -8, -8, bright);

        if (mutation != null && mutation.maxLevel > 1 && level > 0) {
            String text = level + "/" + mutation.maxLevel;
            pose.translate(0, 9, 200);
            pose.scale(0.6F, 0.6F, 1);
            int half = font.width(text) / 2;
            graphics.fill(-half - 2, -1, half + 2, 9, 0xFF140B0B);
            graphics.drawString(font, text, -half, 0, fade(level >= mutation.maxLevel ? 0xFFFFD75E : 0xFFFFF1E4, lit ? 1 : 0.4F), false);
        }
        pose.popPose();
    }

    private static void disc(GuiGraphics graphics, float radius, int colour) {
        int rows = Mth.ceil(radius);
        for (int row = -rows; row < rows; row++) {
            int half = Math.round(Mth.sqrt(Math.max(0, radius * radius - (row + 0.5F) * (row + 0.5F))));
            if (half > 0) graphics.fill(-half, row, half, row + 1, colour);
        }
    }

    private void details(GuiGraphics graphics, Player player, SymbiosisData data) {
        int x = left + 14;
        int y = top + 164;
        int level = data.mutationLevel(selected.id);
        Component name = selected.maxLevel > 1
                ? Component.translatable("gui.sporeaddon.mutation.level", selected.title(), level, selected.maxLevel) : selected.title();
        graphics.drawString(font, name, x, y, colour(selected));

        List<FormattedCharSequence> lines = font.split(describe(level), TEXT_WIDTH);
        for (int i = 0; i < Math.min(DESCRIPTION_LINES, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), x, y + 10 + i * 9, 0xFFE8CFC0);
        }
        graphics.drawString(font, status(player, data, selected), x, y + 39, 0xFFFFFFFF);
        if (Mutations.check(data, selected) == Mutations.Result.OK || Mutations.check(data, selected) == Mutations.Result.NOT_ENOUGH_DNA) return;
        // The price tells how much there is, the other states do not
        Component stock = Component.translatable("gui.sporeaddon.mutation.stock", branchName(selected.branch), data.dna(selected.branch));
        graphics.drawString(font, stock, left + BUTTON_X + BUTTON_WIDTH - font.width(stock), y + 39, colour(selected.branch));
    }

    private static Component status(Player player, SymbiosisData data, Mutation mutation) {
        Mutations.Result result = Mutations.check(data, mutation);
        if (result == Mutations.Result.MAX_LEVEL) {
            if (mutation == Mutation.ABSORPTION_CONTROL) {
                return Component.translatable("gui.sporeaddon.mutation.choices", Mutations.state(player).choices()).withColor(0xFFD75E);
            }
            return Component.translatable("gui.sporeaddon.mutation.max").withColor(0xFFD75E);
        }
        Mutation missing = Mutations.missing(data, mutation);
        if (missing != null) {
            return Component.translatable("gui.sporeaddon.mutation.needs", missing.title(),
                    missing == mutation.parent ? mutation.parentLevel() : missing.maxLevel).withColor(0xFF8A6E);
        }
        return Component.translatable("gui.sporeaddon.mutation.cost", mutation.cost(data.mutationLevel(mutation.id) + 1), branchName(mutation.branch),
                        data.dna(mutation.branch))
                .withColor(result == Mutations.Result.OK ? 0xA8E070 : 0xFF8A6E);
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
            case TENTACLE -> new Object[]{number(MutationConfig.TENTACLE_MAX_HEALTH.get()), number(MutationConfig.TENTACLE_LOOT_LEVEL.get())};
            case DEVOURER -> new Object[]{MutationClient.DEVOUR.getTranslatedKeyMessage(), number(DevourerConfig.FULL_MINUTES.get())};
            case GRIP -> new Object[]{steps(level, value -> DevourerConfig.threshold(value) * 100)};
            case WEAPON_REPAIR -> new Object[]{steps(level, value -> DevourerConfig.weaponRepair(value) * 100)};
            case ARMOR_REPAIR -> new Object[]{steps(level, value -> DevourerConfig.armorRepair(value) * 100)};
            case FURY -> new Object[]{percent(Food.HOSTILE.fury()), steps(level, value -> DevourerConfig.furyCap(value) * 100)};
            case DIVINE_HUNGER -> new Object[]{DevourerConfig.DIVINE_MINUTES.get()};
            case HUNGER_BURST -> new Object[]{MutationClient.BURST.getTranslatedKeyMessage(), steps(level, HungerBurst::radius), steps(level, value -> value),
                    DevourerConfig.BURST_SHED_SECONDS.get()};
            case GROUND_SLAM -> new Object[]{skillKey(MutationClient.GROUND_SLAM), steps(level, GroundSlam::length),
                    steps(level, value -> GroundSlam.share(value) * 100), seconds(SkillConfig.SLAM_COOLDOWN.get())};
            case COCOON -> new Object[]{skillKey(MutationClient.COCOON), seconds(SkillConfig.COCOON_TIME.get()),
                    steps(level, value -> Cocoon.absorbs(value) * 100), steps(level, value -> Cocoon.damage(value, Double.MAX_VALUE)),
                    SkillConfig.COCOON_SHED_SECONDS.get()};
            case HARPOON -> new Object[]{skillKey(MutationClient.HARPOON), steps(level, Harpoon::range)};
            case HEARTBEAT -> new Object[]{skillKey(MutationClient.HEARTBEAT), steps(level, value -> Heartbeat.ticks(value) / 20.0),
                    steps(level, Heartbeat::radius)};
            case MANDARA -> new Object[]{skillKey(MutationClient.MANDARA), steps(level, Mandara::radius), steps(level, Mandara::limit),
                    steps(level, value -> Mandara.ticks(value) / 20.0), seconds(SkillConfig.MANDARA_COOLDOWN.get())};
            case ORE_SENSE -> new Object[]{skillKey(MutationClient.ORE_HAND), steps(level, OreSense::range), steps(level, OreSense::waveRange)};
            case FLESH_MEMORY -> new Object[]{skillKey(MutationClient.MEMORY), steps(level, value -> value)};
            case OFFSPRING -> new Object[]{skillKey(MutationClient.OFFSPRING), percent(SkillConfig.OFFSPRING_COST.get()),
                    seconds(SkillConfig.OFFSPRING_TIME.get()),
                    steps(level, value -> SkillConfig.grow(SkillConfig.OFFSPRING_HEALTH, SkillConfig.OFFSPRING_HEALTH_PER_LEVEL, value)),
                    steps(level, value -> SkillConfig.grow(SkillConfig.OFFSPRING_DAMAGE, SkillConfig.OFFSPRING_DAMAGE_PER_LEVEL, value))};
            default -> new Object[0];
        };
        if (selected == Mutation.DIGESTION) {
            return Component.translatable("mutation.sporeaddon.digestion.desc" + Math.clamp(level + 1, 1, 3));
        }
        return Component.translatable("mutation.sporeaddon." + selected.id + ".desc", numbers);
    }

    /** Its own key, or the wheel as long as it has none. */
    private static Component skillKey(KeyMapping key) { return (key.isUnbound() ? MutationClient.WHEEL : key).getTranslatedKeyMessage(); }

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

    @Override
    public boolean mouseClicked(double screenX, double screenY, int button) {
        double mouseX = screenX / scale, mouseY = screenY / scale;
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (pressedNode >= 0 || panning || !VIEW.contains(mouseX, mouseY)) return false;
        pressedNode = button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? VIEW.nodeAt(GRAPH, mouseX, mouseY) : -1;
        panning = pressedNode < 0;
        VIEW.press(mouseX, mouseY);
        if (pressedNode >= 0) {
            gripX = GRAPH.x(pressedNode) - VIEW.toGraphX(mouseX);
            gripY = GRAPH.y(pressedNode) - VIEW.toGraphY(mouseY);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double screenX, double screenY, int button, double screenDX, double screenDY) {
        double mouseX = screenX / scale, mouseY = screenY / scale, dragX = screenDX / scale, dragY = screenDY / scale;
        if (pressedNode < 0 && !panning) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        if (!VIEW.move(mouseX, mouseY)) return true;
        if (panning) {
            VIEW.pan(dragX, dragY, GRAPH);
        } else {
            // Only as far as the window goes, or the node would be lost behind its edge
            double x = Mth.clamp(mouseX, left + GRAPH_X, left + GRAPH_X + GRAPH_WIDTH);
            double y = Mth.clamp(mouseY, top + GRAPH_Y, top + GRAPH_Y + GRAPH_HEIGHT);
            GRAPH.hold(pressedNode, VIEW.toGraphX(x) + gripX, VIEW.toGraphY(y) + gripY);
        }
        return true;
    }

    /** Only a press and release in one place selects. A drag just lets go. */
    @Override
    public boolean mouseReleased(double screenX, double screenY, int button) {
        double mouseX = screenX / scale, mouseY = screenY / scale;
        if (pressedNode < 0 && !panning) return super.mouseReleased(mouseX, mouseY, button);
        Mutation clicked = mutation(pressedNode);
        if (VIEW.release(mouseX, mouseY) && clicked != null) {
            selected = clicked;
            refreshButtons();
        }
        GRAPH.release();
        pressedNode = -1;
        panning = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double screenX, double screenY, double scrollX, double scrollY) {
        double mouseX = screenX / scale, mouseY = screenY / scale;
        if (!VIEW.contains(mouseX, mouseY)) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        VIEW.zoomAt(mouseX, mouseY, scrollY);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (MutationClient.TREE.matches(key, scanCode)) {
            onClose();
            return true;
        }
        if (key == GLFW.GLFW_KEY_C) {
            VIEW.fit(GRAPH);
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
