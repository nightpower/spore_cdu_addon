package com.Harbinger.sporeaddon.antigen;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;

public final class AntigenEvents {
    private AntigenEvents() {}

    @SubscribeEvent
    public static void brewing(RegisterBrewingRecipesEvent event) { AntigenContent.brewing(event.getBuilder()); }

    @SubscribeEvent
    public static void immunity(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance() != null && event.getEntity().hasEffect(AntigenContent.PURIFICATION)
                && PurificationEffect.cured().contains(event.getEffectInstance().getEffect())) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** A thrown potion also cleans the ground where it breaks. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void splash(ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof ThrownPotion thrown) || !(thrown.level() instanceof ServerLevel level)
                || event.getRayTraceResult().getType() == HitResult.Type.MISS) return;
        PotionContents contents = thrown.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
        for (MobEffectInstance effect : contents.getAllEffects()) {
            if (!effect.is(AntigenContent.PURIFICATION)) continue;
            int radius = AntigenConfig.SPLASH_RADIUS.get();
            if (radius > 0) AntigenItem.cleanAround(level, event.getRayTraceResult().getLocation(), radius + effect.getAmplifier());
            return;
        }
    }
}
