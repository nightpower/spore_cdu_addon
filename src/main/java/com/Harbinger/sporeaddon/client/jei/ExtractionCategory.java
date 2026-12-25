package com.Harbinger.sporeaddon.client.jei;

import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.dna.DnaExtractorBlockEntity;
import com.Harbinger.sporeaddon.dna.DnaItem;
import com.Harbinger.sporeaddon.dna.DnaTags;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

public class ExtractionCategory extends AbstractRecipeCategory<ExtractionRecipe> {
    public static final RecipeType<ExtractionRecipe> TYPE = RecipeType.create(SporeAddon.MODID, "dna_extraction", ExtractionRecipe.class);
    private static final int WIDTH = 170;
    private static final int TEXT = 0xFF404040;

    public ExtractionCategory(IGuiHelper gui) {
        super(TYPE, Component.translatable("jei.sporeaddon.extraction"), gui.createDrawableItemLike(AddonItems.DNA_EXTRACTOR.get()), WIDTH, 92);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ExtractionRecipe recipe, IFocusGroup focuses) {
        // The first two are the inputs in the order of the machine's slots, the "+" button relies on it
        builder.addInputSlot(1, 1).setStandardSlotBackground()
                .addIngredients(Ingredient.of(recipe.rare() ? DnaTags.RARE_BIOMATERIAL : DnaTags.COMMON_BIOMATERIAL))
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(text(recipe.rare() ? "rare" : "common")));
        builder.addInputSlot(1, 23).setStandardSlotBackground()
                .addIngredients(Ingredient.of(DnaTags.lootOf(recipe.branch())))
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(text("loot")));

        builder.addOutputSlot(61, 12).setOutputSlotBackground()
                .addItemStack(new ItemStack(DnaItem.of(recipe.branch()), AddonConfig.DNA_PER_EXTRACTION.get()))
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(text("dna")));
        builder.addOutputSlot(88, 12).setStandardSlotBackground().addItemStack(new ItemStack(AddonItems.BIO_SLAG.get()))
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(text("slag")));

        module(builder, 113, AddonItems.NETHER_CATALYST.get(), AddonConfig.CATALYST_LIMIT.get());
        module(builder, 132, AddonItems.RESONANCE_MODULE.get(), AddonConfig.RESONANCE_LIMIT.get());
        module(builder, 151, AddonItems.ENERGY_OPTIMIZER.get(), AddonConfig.OPTIMIZER_LIMIT.get());
    }

    private static void module(IRecipeLayoutBuilder builder, int x, ItemLike item, int count) {
        builder.addSlot(RecipeIngredientRole.CATALYST, x, 12).setStandardSlotBackground().addItemStack(new ItemStack(item, count))
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(text("module")));
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, ExtractionRecipe recipe, IFocusGroup focuses) {
        builder.addAnimatedRecipeArrow(AddonConfig.EXTRACTOR_CYCLE_TICKS.get()).setPosition(26, 12);
    }

    @Override
    public void draw(ExtractionRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        line(graphics, 0, text("chance", percent(recipe.baseChance())));
        line(graphics, 1, text("chance.modules", percent(recipe.bestChance())));
        line(graphics, 2, text("energy", AddonConfig.EXTRACTOR_ENERGY_PER_TICK.get(), percent(AddonConfig.EXTRACTOR_CYCLE_TICKS.get() / 20.0)));
        line(graphics, 3, text("risk", percent(AddonConfig.EXPLOSION_CHANCE.get())));
    }

    private static void line(GuiGraphics graphics, int row, Component text) {
        graphics.drawString(Minecraft.getInstance().font, text, 0, 48 + row * 11, row == 3 ? 0xFFA02020 : TEXT, false);
    }

    private static String percent(double value) { return DnaExtractorBlockEntity.formatPercent(value); }

    private static Component text(String key, Object... args) {
        return Component.translatable("jei.sporeaddon.extraction." + key, args);
    }
}
