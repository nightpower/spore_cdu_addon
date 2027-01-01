package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.mutation.skill.SkillEffect;
import net.minecraft.world.entity.player.Player;

/** What the skills look like. */
public final class SkillEffects {
    private SkillEffects() {}

    public static void show(SkillEffect effect) {}

    /** Whether the shell is closed around that player right now. */
    static boolean isInCocoon(Player player) { return false; }

    /** Whether that player hangs on a harpoon right now. */
    static boolean isHooked(Player player) { return false; }
}
