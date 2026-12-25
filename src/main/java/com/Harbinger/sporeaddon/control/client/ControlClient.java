package com.Harbinger.sporeaddon.control.client;

import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public final class ControlClient {
    private ControlClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AddonEntities.ALPHA_DOPPELGANGER.get(), PlayerCopyRenderer::new);
        event.registerEntityRenderer(AddonEntities.DEVOURED_HOST.get(), PlayerCopyRenderer::new);
        event.registerEntityRenderer(AddonEntities.SUPER_NEST_HEART.get(), SuperNestHeartRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SuperNestHeartRenderer.LAYER, SuperNestHeartRenderer::createLayer);
    }
}
