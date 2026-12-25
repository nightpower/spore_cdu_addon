package com.Harbinger.sporeaddon;

import com.Harbinger.sporeaddon.client.MachineHelp;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class ModularCDUScreen extends AbstractContainerScreen<ModularCDUMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "textures/gui/cdu_gui.png");

    public ModularCDUScreen(ModularCDUMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
        int relX = (this.width - this.imageWidth) / 2;
        int relY = (this.height - this.imageHeight) / 2;
        guiGraphics.blit(TEXTURE, relX, relY, 0, 0, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 4210752, false);
        label(guiGraphics, Component.translatable("gui.sporeaddon.cdu.modules"), 114, 6, 4210752);
        label(guiGraphics, Component.translatable("gui.sporeaddon.cdu.energy", this.menu.getEnergy(), ModularCDUBlockEntity.MAX_ENERGY), 8, 20, 4210752);
        label(guiGraphics, Component.translatable("gui.sporeaddon.cdu.water", this.menu.getFluidAmount()), 8, 30, 4210752);
        label(guiGraphics, Component.translatable("gui.sporeaddon.cdu.consumes"), 8, 45, 4210752);
        label(guiGraphics, Component.translatable("gui.sporeaddon.cdu.energy_cost", this.menu.getEnergyCost()), 8, 55, 16733525);
        label(guiGraphics, Component.translatable("gui.sporeaddon.cdu.water_cost", this.menu.getWaterCost()), 8, 65, 16733525);
    }

    private void label(GuiGraphics guiGraphics, Component text, int x, int y, int color) {
        guiGraphics.drawString(this.font, text, x, y, color, false);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTicks) {
        super.render(guiGraphics, mouseX, mouseY, partialTicks);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
        MachineHelp.render(guiGraphics, this.font, "modular_cdu", this.leftPos + 159, this.topPos + 5, mouseX, mouseY);
    }
}
