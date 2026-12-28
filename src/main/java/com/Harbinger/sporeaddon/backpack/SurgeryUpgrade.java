package com.Harbinger.sporeaddon.backpack;

import com.Harbinger.sporeaddon.AddonCreativeTabs;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.backpack.client.SurgeryUpgradeClient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerRegistry;
import net.p3pp3rf1y.sophisticatedcore.common.gui.UpgradeContainerType;

/** Spore's surgery table as an upgrade for Sophisticated Backpacks. Nothing here is loaded without that mod. */
public final class SurgeryUpgrade {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, SporeAddon.MODID);
    public static final DeferredHolder<Item, SurgeryUpgradeItem> ITEM = ITEMS.register("surgery_upgrade", SurgeryUpgradeItem::new);
    public static final UpgradeContainerType<SurgeryUpgradeWrapper, SurgeryUpgradeContainer> CONTAINER =
            new UpgradeContainerType<>(SurgeryUpgradeContainer::new);

    private SurgeryUpgrade() {}

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        modEventBus.addListener((FMLCommonSetupEvent event) ->
                event.enqueueWork(() -> UpgradeContainerRegistry.register(ITEM.getId(), CONTAINER)));
        modEventBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTab() == AddonCreativeTabs.SPORE_ADDON_TAB.get()) event.accept(ITEM.get());
        });
        if (FMLEnvironment.dist.isClient()) SurgeryUpgradeClient.register(modEventBus);
    }
}
