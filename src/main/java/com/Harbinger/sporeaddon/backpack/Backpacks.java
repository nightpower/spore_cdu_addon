package com.Harbinger.sporeaddon.backpack;

import net.neoforged.fml.ModList;

/** Safe to use without Sophisticated Backpacks. Ask here before touching anything else in this package. */
public final class Backpacks {
    private Backpacks() {}

    public static boolean isInstalled() { return ModList.get().isLoaded("sophisticatedbackpacks"); }
}
