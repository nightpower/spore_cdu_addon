package com.Harbinger.sporeaddon.backpack.client;

import com.Harbinger.sporeaddon.backpack.SurgeryUpgrade;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.p3pp3rf1y.sophisticatedcore.client.gui.UpgradeGuiManager;

public final class SurgeryUpgradeClient {
    private SurgeryUpgradeClient() {}

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener((RegisterMenuScreensEvent event) ->
                UpgradeGuiManager.registerTab(SurgeryUpgrade.CONTAINER, SurgeryUpgradeTab::new));
    }
}
