package com.Harbinger.sporeaddon.compat;

import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Optional;

/** Optional access to Curios slots without a compile-time dependency. */
public final class CuriosCompat {
    private static boolean initialised = false;
    private static Method getInventory;
    private static Method getEquipped;

    private CuriosCompat() {}

    @Nullable
    public static IItemHandler equipped(Player player) {
        if (!initialised) init();
        if (getEquipped == null) return null;
        try {
            Optional<?> inventory = (Optional<?>) getInventory.invoke(null, player);
            return inventory.isPresent() ? (IItemHandler) getEquipped.invoke(inventory.get()) : null;
        } catch (ReflectiveOperationException e) {
            getEquipped = null;
            SporeAddon.LOGGER.warn("Curios integration stopped working and is now off", e);
            return null;
        }
    }

    private static void init() {
        initialised = true;
        if (!ModList.get().isLoaded("curios")) return;
        try {
            getInventory = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosInventory", LivingEntity.class);
            getEquipped = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler").getMethod("getEquippedCurios");
        } catch (ReflectiveOperationException e) {
            SporeAddon.LOGGER.warn("Curios is installed but its API was not recognised", e);
        }
    }
}
