package com.Harbinger.sporeaddon.client;

import com.Harbinger.sporeaddon.client.mutation.MutationClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.ModConfigSpec;

/** The player's own settings, behind the config button in the list of mods. Rules of the world stay in the server file. */
public final class AddonSettingsScreen extends OptionsSubScreen {
    private AddonSettingsScreen(Screen last) {
        super(last, Minecraft.getInstance().options, Component.translatable("gui.sporeaddon.settings"));
    }

    public static void register(ModContainer mod) {
        mod.registerExtensionPoint(IConfigScreenFactory.class, (container, last) -> new AddonSettingsScreen(last));
    }

    @Override
    protected void addOptions() {
        list.addBig(toggle("absorb_camera", MutationClientConfig.ABSORB_CAMERA));
        list.addBig(toggle("graph_motion", MutationClientConfig.GRAPH_IDLE_MOTION));
    }

    private static OptionInstance<Boolean> toggle(String name, ModConfigSpec.BooleanValue value) {
        String key = "gui.sporeaddon.settings." + name;
        return OptionInstance.createBoolean(key, on -> Tooltip.create(Component.translatable(key + ".desc")), value.get(), on -> {
            value.set(on);
            value.save();
        });
    }
}
