package com.Harbinger.sporeaddon.client.jei;

import com.Harbinger.Spore.Compat.GraftingCraftingCategory;
import com.Harbinger.Spore.Compat.SurgeryCraftingCategory;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.AddonMenus;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.backpack.Backpacks;
import com.Harbinger.sporeaddon.backpack.SurgeryUpgrade;
import com.Harbinger.sporeaddon.devourer.DevourerConfig;
import com.Harbinger.sporeaddon.devourer.Infection;
import com.Harbinger.sporeaddon.disinfection.DisinfectionContent;
import com.Harbinger.sporeaddon.dna.DnaExtractorBlockEntity;
import com.Harbinger.sporeaddon.dna.DnaExtractorMenu;
import com.Harbinger.sporeaddon.dna.DnaExtractorScreen;
import com.Harbinger.sporeaddon.protection.ProtectiveShapes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.category.extensions.vanilla.smithing.ISmithingCategoryExtension;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.IVanillaCategoryExtensionRegistration;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/** Shows in JEI everything that is not made on a crafting table. Only JEI loads this class. */
@JeiPlugin
public class SporeJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new ExtractionCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerVanillaCategoryExtensions(IVanillaCategoryExtensionRegistration registration) {
        registration.getSmithingCategory().addExtension(Infection.Recipe.class, new InfectWeaponExtension());
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(ExtractionCategory.TYPE, ExtractionRecipe.all());
        info(registration, AddonItems.DNA_EXTRACTOR.get(), "dna_extractor");
        info(registration, AddonItems.MODULAR_CDU.get(), "modular_cdu");
        info(registration, AddonItems.SPORE_RADAR.get(), "spore_radar");
        info(registration, DisinfectionContent.STATION_ITEM.get(), "disinfection_station", DisinfectionContent.treatmentsPerSet());
        if (Backpacks.isInstalled()) info(registration, SurgeryUpgrade.ITEM.get(), "surgery_upgrade");
        for (var block : List.of(AddonItems.STERILE_BLOCK, AddonItems.REINFORCED_STERILE_BLOCK, AddonItems.PURIFYING_BLOCK)) {
            info(registration, block.get(), "protective");
        }
        for (var shapes : ProtectiveShapes.all()) {
            for (var block : shapes.blocks()) info(registration, block.get(), block == shapes.door() ? "protective_door" : "protective");
        }
        info(registration, AddonItems.BIO_SLAG.get(), "bio_slag");
        info(registration, AddonItems.CLEAVER_ARM.get(), "cleaver_arm");
        info(registration, AddonItems.MUTAGEN_CATALYST.get(), "mutagen_catalyst");
        info(registration, AddonItems.HUNGER_SEED.get(), "hunger_seed");
        info(registration, AddonItems.DEVOURER_STRAIN.get(), "devourer_strain", DevourerConfig.STRAIN_COST.get());
    }

    private static void info(IRecipeRegistration registration, ItemLike item, String key, Object... args) {
        registration.addIngredientInfo(item, Component.translatable("jei.sporeaddon.info." + key, args));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(AddonItems.DNA_EXTRACTOR.get(), ExtractionCategory.TYPE);
        if (Backpacks.isInstalled()) {
            registration.addRecipeCatalyst(SurgeryUpgrade.ITEM.get(), SurgeryCraftingCategory.SURGERY_TYPE, GraftingCraftingCategory.GRAFTING_TYPE);
        }
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        registration.addRecipeTransferHandler(DnaExtractorMenu.class, AddonMenus.DNA_EXTRACTOR_MENU.get(), ExtractionCategory.TYPE,
                DnaExtractorBlockEntity.SLOT_BIOMATERIAL, 2, DnaExtractorBlockEntity.SLOTS, 36);
        if (Backpacks.isInstalled()) {
            SurgeryTransferHandler.register(registration, SurgeryCraftingCategory.SURGERY_TYPE);
            SurgeryTransferHandler.register(registration, GraftingCraftingCategory.GRAFTING_TYPE);
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(DnaExtractorScreen.class, new IGuiContainerHandler<>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(DnaExtractorScreen screen, double mouseX, double mouseY) {
                return List.of(new ArrowArea(screen));
            }
        });
    }

    /** A click on the arrow opens the recipes, as in a furnace. The tooltip keeps the chance and the time. */
    private record ArrowArea(DnaExtractorScreen screen) implements IGuiClickableArea {
        @Override
        public Rect2i getArea() { return screen.arrowArea(); }

        @Override
        public void getTooltip(ITooltipBuilder tooltip) {
            tooltip.addAll(screen.arrowTooltip());
            tooltip.add(Component.translatable("jei.tooltip.show.recipes"));
        }

        @Override
        public void onClick(IFocusFactory focuses, IRecipesGui gui) { gui.showTypes(List.of(ExtractionCategory.TYPE)); }
    }

    private static class InfectWeaponExtension implements ISmithingCategoryExtension<Infection.Recipe> {
        @Override
        public <T extends IIngredientAcceptor<T>> void setTemplate(Infection.Recipe recipe, T slot) {}

        @Override
        public <T extends IIngredientAcceptor<T>> void setBase(Infection.Recipe recipe, T slot) {
            slot.addIngredients(Ingredient.of(Infection.INFECTABLE));
        }

        @Override
        public <T extends IIngredientAcceptor<T>> void setAddition(Infection.Recipe recipe, T slot) {
            slot.addIngredients(recipe.strain());
        }

        @Override
        public <T extends IIngredientAcceptor<T>> void setOutput(Infection.Recipe recipe, T slot) {
            slot.addItemStacks(Arrays.stream(Ingredient.of(Infection.INFECTABLE).getItems()).map(ItemStack::copy)
                    .peek(stack -> stack.set(Infection.INFECTED.get(), true)).toList());
        }
    }
}
