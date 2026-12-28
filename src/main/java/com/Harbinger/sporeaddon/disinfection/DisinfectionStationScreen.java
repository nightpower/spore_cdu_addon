package com.Harbinger.sporeaddon.disinfection;

import com.Harbinger.Spore.core.Sitems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.client.MachineHelp;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class DisinfectionStationScreen extends AbstractContainerScreen<DisinfectionStationMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/disinfection_station_gui.png");
    private static final int TEXT = 0xE0E0E0;
    /** Must match the picture, which is made by the same numbers. */
    private static final int TANK_X = 95, TANK_Y = 26, TANK_WIDTH = 64, TANK_HEIGHT = 18;
    private static final int BAR_X = 17, BAR_Y = 64, BAR_WIDTH = 142, BAR_HEIGHT = 7;
    private static final int BUTTON_X = 16, BUTTON_Y = 80, BUTTON_WIDTH = 144, BUTTON_HEIGHT = 18;

    private float overload;

    public DisinfectionStationScreen(DisinfectionStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 200;
        inventoryLabelY = 107;
    }

    private boolean isUseful() { return menu.getTreatments() > 0 && overload > 0; }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        overload = Symbiosis.get(minecraft.player).overload();
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        graphics.blit(TEXTURE, leftPos + BAR_X, topPos + BAR_Y, 0, 240, Math.round(BAR_WIDTH * overload / 100), BAR_HEIGHT);
        int row = !isUseful() ? 0 : isHovering(BUTTON_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT, mouseX, mouseY) ? 2 : 1;
        if (row > 0) graphics.blit(TEXTURE, leftPos + BUTTON_X, topPos + BUTTON_Y, 0, 182 + row * 20, BUTTON_WIDTH, BUTTON_HEIGHT);
        for (int slot = 0; slot < DisinfectionStationBlockEntity.SLOTS; slot++) {
            if (!menu.getSlot(slot).hasItem()) ghost(graphics, slot);
        }
    }

    private void ghost(GuiGraphics graphics, int slot) {
        int x = leftPos + DisinfectionStationMenu.SLOT_X + slot * DisinfectionStationMenu.SLOT_STEP, y = topPos + DisinfectionStationMenu.SLOT_Y;
        graphics.renderFakeItem(new ItemStack(wanted(slot)), x, y);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 200);
        graphics.fill(x, y, x + 16, y + 16, 0xB0242429);
        graphics.pose().popPose();
    }

    private static Item wanted(int slot) {
        return switch (slot) {
            case DisinfectionStationBlockEntity.SLOT_APPLE -> Items.GOLDEN_APPLE;
            case DisinfectionStationBlockEntity.SLOT_REAGENT -> Sitems.SYMBIOTIC_REAGENT.get();
            default -> Sitems.ICE_CANISTER.get();
        };
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        Component left = text("treatments", menu.getTreatments());
        graphics.drawString(font, left, TANK_X + (TANK_WIDTH - font.width(left)) / 2, TANK_Y + 5, menu.getTreatments() > 0 ? 0xBFE6EC : 0xFF6050, false);
        graphics.drawString(font, text("overload", Math.round(overload)), BAR_X, BAR_Y - 11, TEXT, false);
        Component button = text("treat");
        graphics.drawString(font, button, BUTTON_X + (BUTTON_WIDTH - font.width(button)) / 2, BUTTON_Y + 5, isUseful() ? 0xFFF0E8 : 0x8A7470, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        renderTooltip(graphics, mouseX, mouseY);
        if (hoveredSlot != null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty() && hoveredSlot.index < DisinfectionStationBlockEntity.SLOTS) {
            graphics.renderTooltip(font, wanted(hoveredSlot.index).getDescription(), mouseX, mouseY);
        } else if (isHovering(TANK_X, TANK_Y, TANK_WIDTH, TANK_HEIGHT, mouseX, mouseY)) {
            graphics.renderTooltip(font, text("charges", menu.getCharges()), mouseX, mouseY);
        } else if (isHovering(BUTTON_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT, mouseX, mouseY) && !isUseful()) {
            graphics.renderTooltip(font, Component.translatable(overload <= 0 ? "message.sporeaddon.disinfector.not_needed"
                    : "message.sporeaddon.disinfection_station.empty"), mouseX, mouseY);
        }
        MachineHelp.render(graphics, font, "disinfection_station", leftPos + 159, topPos + 5, mouseX, mouseY, DisinfectionContent.treatmentsPerSet());
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.sporeaddon.disinfection_station." + key, args);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isUseful() && isHovering(BUTTON_X, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT, mouseX, mouseY)) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, DisinfectionStationMenu.BUTTON_TREAT);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
