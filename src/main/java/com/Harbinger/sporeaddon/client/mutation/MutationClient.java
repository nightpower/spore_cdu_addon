package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationConfig;
import com.Harbinger.sporeaddon.mutation.MutationMovement;
import com.Harbinger.sporeaddon.mutation.MutationNetwork.Ability;
import com.Harbinger.sporeaddon.mutation.MutationNetwork.AbilityRequest;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.Tentacle;
import com.Harbinger.sporeaddon.mutation.skill.OreSense;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Keys and render hooks of the mutations. */
public final class MutationClient {
    private static final String CATEGORY = "key.categories.sporeaddon";
    static final KeyMapping TREE = key("mutation_tree", GLFW.GLFW_KEY_K);
    static final KeyMapping CLEAVER = key("cleaver", GLFW.GLFW_KEY_V);
    static final KeyMapping NIGHT_VISION = key("night_vision", GLFW.GLFW_KEY_N);
    static final KeyMapping DASH = key("dash", GLFW.GLFW_KEY_R);
    static final KeyMapping PHEROMONES = key("pheromones", GLFW.GLFW_KEY_B);
    static final KeyMapping DEVOUR = key("devour", GLFW.GLFW_KEY_G);

    /** J is free in the game itself and in most packs. */
    static final KeyMapping BURST = key("hunger_burst", GLFW.GLFW_KEY_J);

    /** The thumb reaches it while the other hand walks. */
    static final KeyMapping WHEEL = new KeyMapping("key.sporeaddon.skill_wheel", KeyConflictContext.IN_GAME, InputConstants.Type.MOUSE,
            GLFW.GLFW_MOUSE_BUTTON_4, CATEGORY);
    // These are meant for the wheel, a key of their own is up to the player
    static final KeyMapping HARPOON = key("harpoon", GLFW.GLFW_KEY_UNKNOWN);
    /** Held like the burst. */
    static final KeyMapping COCOON = key("cocoon", GLFW.GLFW_KEY_UNKNOWN);
    static final KeyMapping HEARTBEAT = key("heartbeat", GLFW.GLFW_KEY_UNKNOWN);
    static final KeyMapping GROUND_SLAM = key("ground_slam", GLFW.GLFW_KEY_UNKNOWN);
    static final KeyMapping MEMORY = key("flesh_memory", GLFW.GLFW_KEY_UNKNOWN);
    static final KeyMapping OFFSPRING = key("offspring", GLFW.GLFW_KEY_UNKNOWN);

    /** Held until the flower is open. H and P already open screens in many packs. */
    static final KeyMapping MANDARA = key("mandara", GLFW.GLFW_KEY_O);

    /** Brings the hand of roots out. It works with the button that uses blocks. */
    static final KeyMapping ORE_HAND = key("ore_sense", GLFW.GLFW_KEY_SEMICOLON);

    private static boolean jumpHeld, sneakHeld;
    private static boolean wasInAir;

    private MutationClient() {}

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.sporeaddon." + name, KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, code, CATEGORY);
    }

    static void ask(Ability ability, float forward, float left) {
        PacketDistributor.sendToServer(new AbilityRequest(ability, (byte) Math.signum(forward), (byte) Math.signum(left)));
    }

    @EventBusSubscriber(modid = SporeAddon.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            for (KeyMapping mapping : new KeyMapping[]{TREE, CLEAVER, NIGHT_VISION, DASH, PHEROMONES, DEVOUR, BURST, WHEEL,
                    HARPOON, COCOON, HEARTBEAT, GROUND_SLAM, MEMORY, OFFSPRING, MANDARA, ORE_HAND}) event.register(mapping);
        }

        @SubscribeEvent
        public static void registerHud(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "mutations"), MutationHud::render);
            event.registerAbove(VanillaGuiLayers.ARMOR_LEVEL, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "devourer"), DevourerClient::render);
            event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "skill_wheel"), SkillWheel::render);
        }

        @SubscribeEvent
        public static void registerModels(EntityRenderersEvent.RegisterLayerDefinitions event) { MutationModels.register(event); }

        @SubscribeEvent
        public static void addLayers(EntityRenderersEvent.AddLayers event) {
            MutationModels.bake(event.getEntityModels());
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new MutationLayer(renderer));
            }
        }
    }

    @EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
    public static final class Game {
        @SubscribeEvent
        public static void onTick(ClientTickEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            TentacleRenderer.tick(minecraft);
            LocalPlayer player = minecraft.player;
            if (player == null || minecraft.level == null) {
                SkillWheel.close();
                return;
            }
            if (!minecraft.isPaused()) {
                GrowthAnimation.tick(minecraft.level);
                move(player);
            }
            while (TREE.consumeClick()) {
                if (Symbiosis.isSymbiote(player)) minecraft.setScreen(new MutationTreeScreen());
                else player.displayClientMessage(Component.translatable("message.sporeaddon.mutation.not_symbiote"), true);
            }
            while (CLEAVER.consumeClick()) ask(Ability.CLEAVER, 0, 0);
            while (NIGHT_VISION.consumeClick()) ask(Ability.NIGHT_VISION, 0, 0);
            while (DASH.consumeClick()) ask(Ability.DASH, player.input.forwardImpulse, player.input.leftImpulse);
            while (PHEROMONES.consumeClick()) ask(Ability.PHEROMONES, 0, 0);
            while (HARPOON.consumeClick()) ask(Ability.HARPOON, 0, 0);
            while (HEARTBEAT.consumeClick()) ask(Ability.HEARTBEAT, 0, 0);
            while (GROUND_SLAM.consumeClick()) ask(Ability.SLAM, 0, 0);
            while (MEMORY.consumeClick()) ask(Ability.MEMORY, 0, 0);
            while (OFFSPRING.consumeClick()) ask(Ability.OFFSPRING, 0, 0);
            while (ORE_HAND.consumeClick()) ask(Ability.ORE_HAND, 0, 0);
            SkillWheel.tick(minecraft, player);
            devour(player);
            burst(player);
            cocoon(player);
            mandara(player);
        }

        private static boolean devouring, bursting, inCocoon, blooming;

        /** The server counts how long the key is held. */
        private static void burst(LocalPlayer player) {
            boolean held = BURST.isDown() && Minecraft.getInstance().screen == null && Mutations.has(player, Mutation.HUNGER_BURST);
            if (held != bursting) ask(held ? Ability.BURST : Ability.BURST_STOP, 0, 0);
            bursting = held;
        }

        private static void cocoon(LocalPlayer player) {
            boolean held = COCOON.isDown() && Minecraft.getInstance().screen == null && Mutations.has(player, Mutation.COCOON);
            if (held != inCocoon) ask(held ? Ability.COCOON : Ability.COCOON_STOP, 0, 0);
            inCocoon = held;
        }

        private static void mandara(LocalPlayer player) {
            boolean held = MANDARA.isDown() && Minecraft.getInstance().screen == null && Mutations.has(player, Mutation.MANDARA);
            if (held != blooming) ask(held ? Ability.MANDARA : Ability.MANDARA_STOP, 0, 0);
            blooming = held;
        }

        /** Held, not pressed: letting go of the key lets go of the mob. */
        private static void devour(LocalPlayer player) {
            boolean held = DEVOUR.isDown() && Minecraft.getInstance().screen == null && Mutations.has(player, Mutation.DEVOURER);
            if (held && player.tickCount % 4 == 0 && !TentacleRenderer.isBusy(player)
                    && Mutations.state(player).remaining(Mutation.DEVOURER.id, player.level().getGameTime()) == 0) {
                ask(Ability.DEVOUR, 0, 0);
            }
            if (devouring && !held) ask(Ability.DEVOUR_STOP, 0, 0);
            devouring = held;
        }

        private static void move(LocalPlayer player) {
            boolean jump = player.input.jumping, sneak = player.input.shiftKeyDown, hooked = SkillEffects.isHooked(player);
            if (hooked && (jump && !jumpHeld || sneak && !sneakHeld)) ask(Ability.HARPOON_STOP, 0, 0);
            sneakHeld = sneak;
            boolean inAir = !player.onGround() && !player.isInWater() && !player.onClimbable();
            if (jump && !jumpHeld && !hooked && inAir && wasInAir && !player.getAbilities().flying && MutationMovement.hasWings(player)
                    && Mutations.state(player).remaining(Mutation.WINGS.id, player.level().getGameTime()) == 0) {
                ask(Ability.WING_BURST, 0, 0);
            }
            jumpHeld = jump;
            wasInAir = inAir;

            // Vanilla has just set the speed of a ladder
            if (player.horizontalCollision && player.getDeltaMovement().y > 0 && MutationMovement.isClimbing(player)) {
                Vec3 motion = player.getDeltaMovement();
                player.setDeltaMovement(motion.x, MutationConfig.CLIMBING_SPEED.get(), motion.z);
            }
        }

        @SubscribeEvent
        public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
            LocalPlayer player = Minecraft.getInstance().player;
            // The mouse belongs to the wheel, and a click ends what runs on by itself
            if (SkillWheel.isOpen() || player != null && event.isUseItem() && SkillWheel.stop(player)) {
                event.setSwingHand(false);
                event.setCanceled(true);
                return;
            }
            // Sneaking uses the block as always
            if (player != null && event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND && OreSense.isOut(player) && !player.isShiftKeyDown()
                    && Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
                boolean ready = Mutations.state(player).remaining(Mutation.ORE_SENSE.id, player.level().getGameTime()) == 0;
                if (ready) ask(Ability.ORE_TOUCH, 0, 0);
                event.setSwingHand(ready);
                event.setCanceled(true);
                return;
            }
            if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || player == null
                    || Mutations.state(player).remaining(Mutation.TENTACLE.id, player.level().getGameTime()) > 0
                    || Tentacle.findTarget(player) == null) return;
            ask(Ability.TENTACLE, 0, 0);
            event.setSwingHand(false);
            event.setCanceled(true);
        }

        /** The view stands still while the mouse moves over the wheel. */
        @SubscribeEvent
        public static void onTurn(CalculatePlayerTurnEvent event) {
            // Vanilla multiplies it by 0.6 and adds 0.2
            if (SkillWheel.isOpen()) event.setMouseSensitivity(-1 / 3.0);
        }

        /** Drawn on top of the ordinary arm, which vanilla renders right after this. */
        @SubscribeEvent
        public static void onArm(RenderArmEvent event) {
            if (event.getArm() == event.getPlayer().getMainArm()) MutationLayer.renderFirstPerson(event);
        }

        @SubscribeEvent
        public static void onHand(RenderHandEvent event) { MutationLayer.renderChop(event); }

        @SubscribeEvent
        public static void onPlayer(RenderPlayerEvent.Pre event) {
            // A blade that heavy is held forward like a sword
            if (GrowthAnimation.cleaver(event.getEntity(), event.getPartialTick()) <= 0) return;
            var model = event.getRenderer().getModel();
            if (event.getEntity().getMainArm() == HumanoidArm.RIGHT) model.rightArmPose = HumanoidModel.ArmPose.ITEM;
            else model.leftArmPose = HumanoidModel.ArmPose.ITEM;
        }

        // Last of all, because nobody would take the pose back if someone else cancelled the mob after this
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void beforeMob(RenderLivingEvent.Pre<?, ?> event) { TentacleRenderer.beforeMob(event); }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void afterMob(RenderLivingEvent.Post<?, ?> event) { TentacleRenderer.afterMob(event); }

        @SubscribeEvent
        public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) { TentacleCamera.distance(event); }

        @SubscribeEvent
        public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) { TentacleCamera.angles(event); }

        /** Tooltips over the tree take its colours. */
        @SubscribeEvent
        public static void onTooltipColour(RenderTooltipEvent.Color event) {
            if (!(Minecraft.getInstance().screen instanceof MutationTreeScreen)) return;
            event.setBackground(0xF41D1010);
            event.setBorderStart(0xFFB98A7C);
            event.setBorderEnd(0xFF7E3A34);
        }

        @SubscribeEvent
        public static void onRenderLevel(RenderLevelStageEvent event) {
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) TentacleRenderer.render(event);
        }
    }
}
