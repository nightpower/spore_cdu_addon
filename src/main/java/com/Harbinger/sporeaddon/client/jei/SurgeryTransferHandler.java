package com.Harbinger.sporeaddon.client.jei;

import com.Harbinger.sporeaddon.backpack.SurgeryUpgradeContainer;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The "+" of JEI for Spore's recipes in a backpack with the surgery upgrade. Only loaded with Sophisticated Backpacks. */
final class SurgeryTransferHandler<R extends Recipe<?>> implements IRecipeTransferHandler<BackpackContainer, R> {
    private final IRecipeTransferHandlerHelper helper;
    private final RecipeType<R> type;

    private SurgeryTransferHandler(IRecipeTransferHandlerHelper helper, RecipeType<R> type) {
        this.helper = helper;
        this.type = type;
    }

    static <R extends Recipe<?>> void register(IRecipeTransferRegistration registration, RecipeType<R> type) {
        registration.addRecipeTransferHandler(new SurgeryTransferHandler<>(registration.getTransferHelper(), type), type);
    }

    @Override
    public Class<? extends BackpackContainer> getContainerClass() { return BackpackContainer.class; }

    @Override
    public Optional<MenuType<BackpackContainer>> getMenuType() { return Optional.empty(); }

    @Override
    public RecipeType<R> getRecipeType() { return type; }

    @Nullable
    @Override
    public IRecipeTransferError transferRecipe(BackpackContainer menu, R recipe, IRecipeSlotsView view, Player player,
                                               boolean maxTransfer, boolean doTransfer) {
        SurgeryUpgradeContainer table = menu.getUpgradeContainers().values().stream()
                .filter(SurgeryUpgradeContainer.class::isInstance).map(SurgeryUpgradeContainer.class::cast).findFirst().orElse(null);
        if (table == null) return helper.createInternalError();

        List<IRecipeSlotView> missing = missing(menu, table, recipe, view);
        if (!missing.isEmpty()) {
            return helper.createUserErrorForMissingSlots(Component.translatable("jei.tooltip.error.recipe.transfer.missing"), missing);
        }
        // JEI only has the recipe, the server needs its name
        RecipeHolder<?> holder = player.level().getRecipeManager().getRecipes().stream()
                .filter(candidate -> candidate.value() == recipe).findFirst().orElse(null);
        if (holder == null) return helper.createInternalError();
        if (doTransfer) {
            if (!table.isOpen()) {
                menu.getOpenContainer().ifPresent(open -> open.setIsOpen(false));
                table.setIsOpen(true);
                menu.setOpenTabId(table.getUpgradeContainerId());
            }
            table.requestFill(holder.id(), maxTransfer);
        }
        return null;
    }

    private static List<IRecipeSlotView> missing(BackpackContainer menu, SurgeryUpgradeContainer table, Recipe<?> recipe, IRecipeSlotsView view) {
        List<ItemStack> available = new ArrayList<>();
        for (Slot slot : menu.slots) if (slot.hasItem()) available.add(slot.getItem().copy());
        // What already lies there goes back first
        for (int input : SurgeryUpgradeContainer.inputsOf(recipe)) {
            if (table.input(input).hasItem()) available.add(table.input(input).getItem().copy());
        }
        List<IRecipeSlotView> missing = new ArrayList<>();
        for (IRecipeSlotView slot : view.getSlotViews(RecipeIngredientRole.INPUT)) {
            List<ItemStack> wanted = slot.getIngredients(VanillaTypes.ITEM_STACK).toList();
            if (wanted.isEmpty()) continue;
            ItemStack found = available.stream().filter(stack -> !stack.isEmpty()
                    && wanted.stream().anyMatch(option -> ItemStack.isSameItem(option, stack))).findFirst().orElse(ItemStack.EMPTY);
            if (found.isEmpty()) missing.add(slot);
            else found.shrink(1);
        }
        return missing;
    }
}
