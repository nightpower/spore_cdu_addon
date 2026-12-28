package com.Harbinger.sporeaddon.backpack.client;

import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.sporeaddon.backpack.SurgeryUpgradeContainer;
import com.Harbinger.sporeaddon.backpack.SurgeryUpgradeWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeSettingsTab;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Dimension;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.GuiHelper;
import net.p3pp3rf1y.sophisticatedcore.client.gui.utils.Position;

/** The grid of the surgery table with the stitches and agents beside it, below them grafting. */
public class SurgeryUpgradeTab extends UpgradeSettingsTab<SurgeryUpgradeContainer> {
    private static final int SLOT = 18;
    private static final int GRID_X = 4, GRID_Y = 24;
    private static final int EXTRA_X = GRID_X + 4 * SLOT + 5;
    private static final int RESULT_X = GRID_X + 23, RESULT_Y = GRID_Y + 4 * SLOT + 12;
    private static final int GRAFT_Y = RESULT_Y + 26 + 8;
    private static final int GRAFT_RESULT_X = EXTRA_X - 5;
    private static final int WIDTH = EXTRA_X + SLOT + 8, HEIGHT = GRAFT_Y + 26 + 6;
    private static final int INK = 0xFF6E2A24;

    public SurgeryUpgradeTab(SurgeryUpgradeContainer container, Position position, StorageScreenBase<?> screen) {
        super(container, position, screen, Component.translatable("gui.sporeaddon.surgery_upgrade"),
                Component.translatable("gui.sporeaddon.surgery_upgrade.tooltip"));
        openTabDimension = new Dimension(WIDTH, HEIGHT);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, Minecraft minecraft, int mouseX, int mouseY) {
        super.renderBg(graphics, minecraft, mouseX, mouseY);
        if (!getContainer().isOpen()) return;
        GuiHelper.renderSlotsBackground(graphics, x + GRID_X, y + GRID_Y, 4, 4);
        GuiHelper.renderSlotsBackground(graphics, x + EXTRA_X, y + GRID_Y, 1, 4);
        GuiHelper.blit(graphics, x + RESULT_X, y + RESULT_Y, GuiHelper.CRAFTING_RESULT_SLOT);
        GuiHelper.renderSlotsBackground(graphics, x + GRID_X, y + GRAFT_Y + 4, 3, 1);
        GuiHelper.blit(graphics, x + GRAFT_RESULT_X, y + GRAFT_Y, GuiHelper.CRAFTING_RESULT_SLOT);

        for (int row = 0; row < 5; row++) { // the arrow down to the result
            graphics.fill(x + RESULT_X + 8 + row, y + RESULT_Y - 8 + row, x + RESULT_X + 18 - row, y + RESULT_Y - 7 + row, INK);
        }
        for (int column = 0; column < 5; column++) { // and the one to the right
            int left = x + GRID_X + 3 * SLOT + 6 + column;
            graphics.fill(left, y + GRAFT_Y + 8 + column, left + 1, y + GRAFT_Y + 18 - column, INK);
        }
        graphics.fill(x + GRID_X, y + GRAFT_Y - 4, x + WIDTH - 8, y + GRAFT_Y - 3, 0xFF8B8B8B);
        for (int i = 0; i < 4; i++) {
            if (!getContainer().input(SurgeryUpgradeWrapper.STITCHES + i).hasItem()) {
                ghost(graphics, wanted(i), x + EXTRA_X + 1, y + GRID_Y + 1 + i * SLOT);
            }
        }
    }

    private static ItemStack wanted(int extra) {
        return switch (extra) {
            case 0 -> {
                ItemStack[] stitches = Ingredient.of(SurgeryUpgradeContainer.STITCHES).getItems();
                yield stitches.length == 0 ? ItemStack.EMPTY : stitches[0];
            }
            case 1 -> new ItemStack(Sitems.HARDENING_AGENT.get());
            case 2 -> new ItemStack(Sitems.SHARPENING_AGENT.get());
            default -> new ItemStack(Sitems.INTEGRATING_AGENT.get());
        };
    }

    /** A faded picture of what belongs in an empty slot. */
    private static void ghost(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.renderFakeItem(stack, x, y);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.fill(x, y, x + 16, y + 16, 0xB08B8B8B);
        graphics.pose().popPose();
    }

    @Override
    public void renderTooltip(Screen parent, GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(parent, graphics, mouseX, mouseY);
        if (!getContainer().isOpen() || !screen.getMenu().getCarried().isEmpty()) return;
        String hint = hintAt(mouseX, mouseY);
        if (hint != null) {
            graphics.renderTooltip(parent.getMinecraft().font,
                    parent.getMinecraft().font.split(Component.translatable("gui.sporeaddon.surgery_upgrade." + hint), 180), mouseX, mouseY);
        }
    }

    private String hintAt(int mouseX, int mouseY) {
        for (int i = 0; i < 4; i++) {
            if (emptyAt(getContainer().input(SurgeryUpgradeWrapper.STITCHES + i), mouseX, mouseY)) {
                return new String[]{"stitches", "hardening", "sharpening", "integrating"}[i];
            }
        }
        for (int i = 0; i < 3; i++) {
            if (emptyAt(getContainer().input(SurgeryUpgradeWrapper.GRAFT + i), mouseX, mouseY)) return "graft." + i;
        }
        if (emptyAt(getContainer().surgeryResult(), mouseX, mouseY)) return "result";
        return emptyAt(getContainer().graftResult(), mouseX, mouseY) ? "graft.result" : null;
    }

    private boolean emptyAt(Slot slot, int mouseX, int mouseY) {
        int left = screen.getGuiLeft() + slot.x, top = screen.getGuiTop() + slot.y;
        return !slot.hasItem() && mouseX >= left && mouseX < left + 16 && mouseY >= top && mouseY < top + 16;
    }

    @Override
    protected void moveSlotsToTab() {
        // Spore counts the grid down the columns
        for (int i = 0; i < SurgeryUpgradeWrapper.GRID; i++) {
            place(getContainer().input(i), GRID_X + 1 + i / 4 * SLOT, GRID_Y + 1 + i % 4 * SLOT);
        }
        for (int i = 0; i < 4; i++) {
            place(getContainer().input(SurgeryUpgradeWrapper.STITCHES + i), EXTRA_X + 1, GRID_Y + 1 + i * SLOT);
        }
        for (int i = 0; i < 3; i++) {
            place(getContainer().input(SurgeryUpgradeWrapper.GRAFT + i), GRID_X + 1 + i * SLOT, GRAFT_Y + 5);
        }
        place(getContainer().surgeryResult(), RESULT_X + 5, RESULT_Y + 5);
        place(getContainer().graftResult(), GRAFT_RESULT_X + 5, GRAFT_Y + 5);
    }

    private void place(Slot slot, int left, int top) {
        slot.x = x + left - screen.getGuiLeft();
        slot.y = y + top - screen.getGuiTop();
    }
}
