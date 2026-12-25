package com.Harbinger.sporeaddon.dna;

import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.client.MachineHelp;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Locale;

public class DnaExtractorScreen extends AbstractContainerScreen<DnaExtractorMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/dna_extractor_gui.png");
    private static final int TEXT = 0xE0E0E0;

    /** Parts of the picture, relative to the window. The moving ones are stored right of the window in the texture. */
    private record Area(int x, int y, int width, int height) {}
    private static final Area ENERGY = new Area(10, 22, 12, 62);
    private static final Area ARROW = new Area(59, 24, 44, 36);
    private static final Area RISK = new Area(127, 5, 43, 18);
    private static final Area BUTTON = new Area(144, 28, 18, 18);
    private static final Area REDSTONE = new Area(145, 50, 16, 16);
    private static final Area HELP = new Area(147, 71, MachineHelp.SIZE, MachineHelp.SIZE);
    private static final int SPRITES = 180;

    public DnaExtractorScreen(DnaExtractorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 200;
        inventoryLabelY = 107;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);

        int full = scaled(menu.getEnergy(), menu.getCapacity(), ENERGY.height);
        graphics.blit(TEXTURE, leftPos + ENERGY.x, topPos + ENERGY.y + ENERGY.height - full,
                SPRITES, ENERGY.height - full, ENERGY.width, full);
        graphics.blit(TEXTURE, leftPos + ARROW.x, topPos + ARROW.y, SPRITES, 64,
                scaled(menu.getProgress(), menu.getCycleTicks(), ARROW.width), ARROW.height);
        graphics.blit(TEXTURE, leftPos + BUTTON.x, topPos + BUTTON.y,
                SPRITES + (menu.isTurnedOn() ? BUTTON.width : 0), 102, BUTTON.width, BUTTON.height);
        graphics.blit(TEXTURE, leftPos + REDSTONE.x, topPos + REDSTONE.y,
                SPRITES + (menu.isPowered() ? REDSTONE.width : 0), 122, REDSTONE.width, REDSTONE.height);
    }

    private static int scaled(int value, int max, int size) {
        return max <= 0 ? 0 : (int) Math.min(size, (long) value * size / max);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        graphics.drawString(font, percent(menu.getExplosionChance()), RISK.x + 18, RISK.y + 5, 0xFF6050, false);
        graphics.drawString(font, statusText(), 8, 94, menu.getStatus() == DnaExtractorBlockEntity.Status.WORKING ? 0x7BE04A : 0xFFC04A, false);
    }

    private static String percent(double value) {
        return DnaExtractorBlockEntity.formatPercent(value) + "%";
    }

    private Component statusText() {
        return Component.translatable("gui.sporeaddon.dna_extractor.status." + menu.getStatus().name().toLowerCase(Locale.ROOT));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.render(graphics, mouseX, mouseY, partialTicks);
        renderTooltip(graphics, mouseX, mouseY);

        List<Component> tooltip = tooltipAt(mouseX, mouseY);
        if (!tooltip.isEmpty()) graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        MachineHelp.render(graphics, font, "dna_extractor", leftPos + HELP.x, topPos + HELP.y, mouseX, mouseY,
                percent(AddonConfig.EXPLOSION_CHANCE.get()));
    }

    private List<Component> tooltipAt(int mouseX, int mouseY) {
        if (over(ENERGY, mouseX, mouseY)) {
            return List.of(Component.translatable("tooltip.sporeaddon.energy", menu.getEnergy(), menu.getCapacity()),
                    text("energy_use", menu.getEnergyPerTick()));
        }
        if (over(ARROW, mouseX, mouseY)) {
            // JEI makes the arrow a button and shows these lines itself
            return ModList.get().isLoaded("jei") ? List.of() : arrowTooltip();
        }
        if (over(RISK, mouseX, mouseY)) return List.of(text("risk", percent(menu.getExplosionChance())), text("risk.hint"));
        if (over(BUTTON, mouseX, mouseY)) return List.of(text(menu.isTurnedOn() ? "turn_off" : "turn_on"));
        if (over(REDSTONE, mouseX, mouseY)) return List.of(text(menu.isPowered() ? "redstone.on" : "redstone.off"));
        if (hoveredSlot != null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty()
                && hoveredSlot.index < DnaExtractorBlockEntity.SLOTS) {
            return List.of(text("slot." + hoveredSlot.index));
        }
        return List.of();
    }

    public List<Component> arrowTooltip() {
        return List.of(text("chance", percent(menu.getChance())),
                text("time", menu.getProgress() / 20.0, menu.getCycleTicks() / 20.0));
    }

    public Rect2i arrowArea() {
        return new Rect2i(ARROW.x, ARROW.y, ARROW.width, ARROW.height);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.sporeaddon.dna_extractor." + key, args);
    }

    private boolean over(Area area, double mouseX, double mouseY) {
        return isHovering(area.x, area.y, area.width, area.height, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && over(BUTTON, mouseX, mouseY) && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, DnaExtractorMenu.BUTTON_TOGGLE);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
