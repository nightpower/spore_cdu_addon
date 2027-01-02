package com.Harbinger.sporeaddon.client.mutation;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.industry.defence.ShipSpace;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.skill.GroundSlam;
import com.Harbinger.sporeaddon.mutation.MutationMovement;
import com.Harbinger.sporeaddon.mutation.MutationNetwork;
import com.Harbinger.sporeaddon.mutation.skill.Harpoon;
import com.Harbinger.sporeaddon.mutation.skill.Heartbeat;
import com.Harbinger.sporeaddon.mutation.skill.SkillConfig;
import com.Harbinger.sporeaddon.mutation.skill.SkillEffect;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Keeps track of what the skills look like, and moves the player who hangs on a harpoon. */
@EventBusSubscriber(modid = SporeAddon.MODID, value = Dist.CLIENT)
public final class SkillEffects {
    static final class Hook {
        /** Blocks the tentacle flies each tick, and how long it takes to come back. */
        static final float FLIGHT = 7, RETRACT = 6;
        /** The server lets go long before that. This is only for the case that its word never comes. */
        private static final int LONGEST = 80;

        final int player, target;
        final Vec3 pos;
        final boolean pullsTarget;
        int age, endedAt = -1;
        boolean arrived;
        /** Where its end was seen last. */
        @Nullable
        Vec3 anchor;

        Hook(SkillEffect effect) {
            player = effect.player();
            target = effect.target();
            pos = effect.pos();
            pullsTarget = effect.value() == 1;
        }

        /** Null if the mob has never been seen here. */
        @Nullable
        Vec3 anchor(ClientLevel level, float partialTick) {
            if (target < 0) return isLost(level) ? anchor : (anchor = ShipSpace.toScreen(level, pos, partialTick));
            Entity mob = level.getEntity(target);
            if (mob != null) anchor = mob.getPosition(partialTick).add(0, mob.getBbHeight() * 0.55, 0);
            return anchor;
        }

        boolean isLost(ClientLevel level) { return target < 0 && ShipSpace.isLost(level, pos); }

        void end() { if (endedAt < 0) endedAt = age; }
    }

    /** Over the side of a ship, which may fly and turn meanwhile. Both places are in the coordinates of the ship. */
    private static final class Climb {
        final Vec3 goal;
        int left = 24;

        Climb(Vec3 goal) { this.goal = goal; }
    }

    static final class Shell {
        static final float CLOSE = 7, OPEN = 7, FLY = 20;
        final int longest;
        int age, endedAt = -1;
        boolean blast;
        /** How full it is, 0 to 1, and the jolt of the last hit, which fades. */
        float fill, shownFill, jolt;

        Shell(int ticks) { longest = ticks + 40; }

        /** 0 to 1. Stays at 1 while the scutes fly. */
        float closed(float partialTick) {
            float in = Mth.clamp((age + partialTick) / CLOSE, 0, 1);
            return endedAt < 0 || blast ? in : Math.min(in, 1 - Mth.clamp((age + partialTick - endedAt) / OPEN, 0, 1));
        }

        /** Ticks since the scutes have flown off, or -1. */
        float flying(float partialTick) { return endedAt >= 0 && blast ? age + partialTick - endedAt : -1; }

        boolean isOver() { return endedAt >= 0 && age - endedAt > (blast ? FLY : OPEN) || age > longest; }
    }

    static final class Spike {
        static final float RISE = 2.5F, STAND = 14, SINK = 9;
        final Vec3 at;
        final float height, width, yaw, lean;
        int age;

        Spike(Vec3 at, float height, float width, float yaw, float lean) {
            this.at = at;
            this.height = height;
            this.width = width;
            this.yaw = yaw;
            this.lean = lean;
        }

        /** How far it is out of the ground. Shoots a little too far and springs back. */
        float out(float partialTick) {
            float time = age + partialTick;
            if (time < RISE) return 1.12F * Mth.sin(time / RISE * Mth.HALF_PI);
            if (time < RISE + 3) return Mth.lerp((time - RISE) / 3, 1.12F, 1);
            return 1 - Mth.square(Mth.clamp((time - RISE - STAND) / SINK, 0, 1));
        }
    }

    private static final class Row {
        final Vec3 step;
        Vec3 at;
        int left, done;

        Row(SkillEffect effect) {
            step = GroundSlam.direction(effect.value() / 10F).scale(GroundSlam.STEP);
            at = effect.pos();
            left = (int) Math.round(effect.target() / 10.0 / GroundSlam.STEP);
        }
    }

    static final class Pulse {
        static final int SIDES = 72;
        /** Blocks the wave runs each tick, and the ticks after which the second beat follows. */
        static final float SPEED = 1.5F;
        static final int SECOND = 6;
        final int player, ticks;
        final double radius;
        final Vec3 middle;
        /** Height of the ground below the front wave, now and one tick before, and how it was when the second one gets there. */
        final List<float[]> ground = new ArrayList<>();
        int age;

        Pulse(Player source, int ticks, double radius) {
            player = source.getId();
            this.ticks = ticks;
            this.radius = radius;
            middle = source.position();
            float[] first = new float[SIDES];
            java.util.Arrays.fill(first, (float) middle.y);
            ground.add(first);
        }

        static float angle(int side) { return Mth.TWO_PI * side / SIDES; }

        boolean isRunning() { return (age - SECOND) * SPEED < radius; }

        void tick(ClientLevel level) {
            age++;
            if (age * SPEED > radius + 2 * SPEED) return;
            float[] before = ground.getLast(), now = new float[SIDES];
            for (int i = 0; i < SIDES; i++) {
                float angle = angle(i);
                Vec3 found = GroundSlam.ground(level, new Vec3(middle.x + Mth.cos(angle) * age * SPEED, before[i], middle.z + Mth.sin(angle) * age * SPEED));
                now[i] = found == null ? before[i] : (float) found.y;
            }
            ground.add(now);
        }
    }

    static final List<Hook> HOOKS = new ArrayList<>();
    static final Map<Integer, Shell> SHELLS = new HashMap<>();
    static final List<Spike> SPIKES = new ArrayList<>();
    private static final List<Row> ROWS = new ArrayList<>();
    static final List<Pulse> PULSES = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    @Nullable
    private static ClientLevel level;
    @Nullable
    private static Climb climb;

    private SkillEffects() {}

    public static void show(SkillEffect effect) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        if (minecraft.level != level) clear(minecraft.level);
        int id = effect.player();
        switch (effect.kind()) {
            case HARPOON -> {
                HOOKS.removeIf(hook -> hook.player == id);
                HOOKS.add(new Hook(effect));
            }
            case HARPOON_END -> HOOKS.forEach(hook -> { if (hook.player == id) hook.end(); });
            case COCOON -> SHELLS.put(id, new Shell(effect.value()));
            case COCOON_HIT -> {
                Shell shell = SHELLS.get(id);
                if (shell == null) return;
                shell.fill = effect.value() / 100F;
                shell.jolt = 1;
            }
            case COCOON_END -> {
                Shell shell = SHELLS.get(id);
                if (shell == null || shell.endedAt >= 0) return;
                shell.endedAt = shell.age;
                shell.blast = effect.value() == 1;
            }
            case HEARTBEAT -> {
                PULSES.removeIf(pulse -> pulse.player == id);
                if (level.getEntity(id) instanceof Player player) {
                    PULSES.add(new Pulse(player, effect.value(), Heartbeat.radius(Mutations.level(player, Mutation.HEARTBEAT))));
                }
            }
            case SLAM -> ROWS.add(new Row(effect));
            case ORE_TOUCH, ORE_WAVE -> {
                if (level.getEntity(id) instanceof Player player) OreScans.start(level, player, effect, effect.kind() == SkillEffect.Kind.ORE_WAVE);
            }
        }
    }

    /** Whether the shell is closed around that player right now. */
    static boolean isInCocoon(Player player) {
        Shell shell = SHELLS.get(player.getId());
        return shell != null && shell.endedAt < 0;
    }

    /** Whether that player hangs on a harpoon right now. */
    static boolean isHooked(Player player) { return hook(player) != null; }

    @Nullable
    private static Hook hook(Player player) {
        for (Hook hook : HOOKS) if (hook.player == player.getId() && hook.endedAt < 0) return hook;
        return null;
    }

    private static void clear(@Nullable ClientLevel now) {
        level = now;
        climb = null;
        HOOKS.clear();
        SHELLS.clear();
        SPIKES.clear();
        ROWS.clear();
        PULSES.clear();
        OreScans.SCANS.clear();
        HeartPace.clear();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != level) clear(minecraft.level);
        if (level == null || minecraft.isPaused()) return;
        HeartPace.tick(level);

        for (Hook hook : HOOKS) {
            hook.age++;
            if (isGone(hook.player) || hook.target >= 0 && level.getEntity(hook.target) == null || hook.isLost(level)) hook.end();
        }
        HOOKS.removeIf(hook -> hook.age > Hook.LONGEST || hook.endedAt >= 0 && hook.age - hook.endedAt > Hook.RETRACT);

        SHELLS.entrySet().removeIf(entry -> {
            Shell shell = entry.getValue();
            shell.age++;
            shell.jolt *= 0.75F;
            shell.shownFill += (shell.fill - shell.shownFill) * 0.25F;
            return shell.isOver() || shell.endedAt < 0 && isGone(entry.getKey());
        });

        ROWS.removeIf(row -> {
            Vec3 next = GroundSlam.ground(level, row.at.add(row.step));
            if (next == null || --row.left < 0) return true;
            row.at = next;
            grow(row);
            return false;
        });
        SPIKES.forEach(spike -> spike.age++);
        SPIKES.removeIf(spike -> spike.age > Spike.RISE + Spike.STAND + Spike.SINK);

        OreScans.tick(level);
        PULSES.forEach(pulse -> pulse.tick(level));
        PULSES.removeIf(pulse -> pulse.age > pulse.ticks && !pulse.isRunning());
    }

    private static boolean isGone(int id) { return level.getEntity(id) instanceof LivingEntity living && !living.isAlive(); }

    /** One large spike and a few small ones beside it, all leaning forward. */
    private static void grow(Row row) {
        float yaw = (float) Mth.atan2(row.step.x, row.step.z);
        Vec3 beside = new Vec3(row.step.z, 0, -row.step.x).normalize();
        float size = Math.min(1, 0.65F + row.done++ * 0.09F);
        int small = 2 + RANDOM.nextInt(2);
        for (int i = 0; i <= small; i++) {
            boolean large = i == 0;
            double side = large ? (RANDOM.nextDouble() - 0.5) * 0.4 : (i % 2 == 0 ? 1 : -1) * (0.45 + RANDOM.nextDouble() * 0.6);
            Vec3 near = row.at.add(beside.scale(side)).add(row.step.scale(RANDOM.nextDouble() * 0.7 - 0.35));
            Vec3 at = GroundSlam.ground(level, near);
            if (at == null) continue;
            SPIKES.add(new Spike(at, size * (large ? 1.5F + RANDOM.nextFloat() * 0.6F : 0.6F + RANDOM.nextFloat() * 0.5F),
                    size * (large ? 0.42F : 0.24F) * (0.9F + RANDOM.nextFloat() * 0.25F),
                    yaw + (float) side * 0.7F + (RANDOM.nextFloat() - 0.5F) * 0.5F, 0.15F + RANDOM.nextFloat() * 0.35F));
        }
        BlockState block = level.getBlockState(BlockPos.containing(row.at.x, row.at.y - 0.1, row.at.z));
        if (block.isAir()) return;
        for (int i = 0; i < 12; i++) {
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, block), row.at.x + (RANDOM.nextDouble() - 0.5) * 1.4, row.at.y + 0.1,
                    row.at.z + (RANDOM.nextDouble() - 0.5) * 1.4, 0, 0.25 + RANDOM.nextDouble() * 0.2, 0);
        }
    }

    // ---- The player of this client ----

    /** Before the player moves. */
    @SubscribeEvent
    public static void onTickStart(ClientTickEvent.Pre event) {
        MutationMovement.carried = null;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.level() != level || minecraft.isPaused()) return;
        if (isInCocoon(player)) {
            player.setDeltaMovement(0, Math.min(0, player.getDeltaMovement().y), 0);
            return;
        }
        if (climb != null) {
            climb(player);
            return;
        }
        Hook hook = hook(player);
        if (hook == null || hook.pullsTarget || hook.arrived || player.isPassenger() || !player.isAlive()) return;
        boolean ship = hook.target < 0 && ShipSpace.isPlot(level, hook.pos);
        if (ship && hook.isLost(level)) return;
        Vec3 anchor = ship ? ShipSpace.toWorld(level, hook.pos) : hook.anchor(level, 1);
        if (anchor == null) return;
        // A flying ship takes along whoever hangs on it
        Vec3 drift = ship ? ShipSpace.speed(level, hook.pos) : Vec3.ZERO;
        Vec3 way = anchor.subtract(player.getBoundingBox().getCenter());
        double distance = way.length();
        // It has to get there first
        if (hook.age * Hook.FLIGHT < distance) return;
        if (player.onGround() && way.y > -0.5) player.setOnGround(false);
        player.resetFallDistance();
        if (distance >= Harpoon.ARRIVED) {
            MutationMovement.carried = player;
            player.setDeltaMovement(Harpoon.pull(way, SkillConfig.HARPOON_SPEED.get()).add(drift));
            return;
        }
        hook.arrived = true;
        // The server sees the player and the ship a little later and waits for this
        MutationClient.ask(MutationNetwork.Ability.HARPOON_STOP, 0, 0);
        if (ship) {
            Vec3 goal = deck(player, hook.pos, anchor, way);
            if (goal != null) {
                climb = new Climb(goal);
                climb(player);
            } else player.setDeltaMovement(way.scale(0.15).add(drift));
            return;
        }
        player.setDeltaMovement(hook.target >= 0 ? player.getDeltaMovement().scale(0.3) : landing(player, anchor, way));
    }

    /** Where to stand right above the anchor, in the coordinates of the ship. Null if there is nothing. */
    @Nullable
    private static Vec3 deck(LocalPlayer player, Vec3 pos, Vec3 anchor, Vec3 way) {
        Vec3 flat = way.multiply(1, 0, 1);
        // Pressed against the side there is hardly any way left
        if (flat.length() < 0.05) return null;
        Vec3 onto = anchor.add(flat.normalize().scale(0.45));
        for (double rise = 0; rise <= 3; rise += 0.1) {
            Vec3 feet = ShipSpace.toShip(player.level(), pos, new Vec3(onto.x, player.getY() + rise, onto.z));
            Vec3 below = ShipSpace.toShip(player.level(), pos, player.position().add(0, rise, 0));
            // Under the hull there is no way up
            if (feet == null || below == null || !isFree(player, below, 0.2)) return null;
            if (isFree(player, feet, 0)) return feet;
        }
        return null;
    }

    private static boolean isFree(LocalPlayer player, Vec3 feet, double less) {
        return !level.getBlockCollisions(null, player.getDimensions(player.getPose()).makeBoundingBox(feet).deflate(less)).iterator().hasNext();
    }

    /** First up along the side, then over the edge. */
    private static void climb(LocalPlayer player) {
        if (--climb.left < 0 || ShipSpace.isLost(level, climb.goal) || player.isShiftKeyDown() || player.isPassenger() || !player.isAlive()) {
            climb = null;
            return;
        }
        Vec3 drift = ShipSpace.speed(level, climb.goal), way = ShipSpace.toWorld(level, climb.goal).subtract(player.position());
        Vec3 flat = way.multiply(1, 0, 1);
        player.resetFallDistance();
        MutationMovement.carried = player;
        if (way.y > 0.08) player.setDeltaMovement(drift.add(0, Math.min(0.42, way.y + 0.05), 0));
        else if (flat.length() > 0.15) player.setDeltaMovement(drift.add(flat.scale(Math.min(1, 0.32 / flat.length()))));
        else {
            player.setDeltaMovement(0, -0.1, 0);
            climb = null;
        }
    }

    /** Over the edge if there is one to stand on right above the anchor, otherwise it just stops. */
    private static Vec3 landing(LocalPlayer player, Vec3 anchor, Vec3 way) {
        Vec3 flat = way.multiply(1, 0, 1);
        if (flat.length() < 0.3) return way.scale(0.15);
        Vec3 ahead = flat.normalize();
        AABB box = player.getBoundingBox();
        Vec3 onto = anchor.add(ahead.scale(0.45));
        for (double rise = 0; rise <= 2.4; rise += 0.1) {
            AABB there = box.move(onto.x - player.getX(), rise, onto.z - player.getZ());
            if (!level.noCollision(player, there)) continue;
            return rise == 0 ? ahead.scale(0.25) : ahead.scale(0.32).add(0, 0.08 + Math.sqrt(0.17 * rise), 0);
        }
        return new Vec3(0, 0.1, 0);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onInput(MovementInputUpdateEvent event) {
        if (!isInCocoon(event.getEntity())) return;
        var input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = input.jumping = input.shiftKeyDown = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !isInCocoon(player)) return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHand(RenderHandEvent event) {
        Player player = Minecraft.getInstance().player;
        if (player != null && isInCocoon(player)) event.setCanceled(true);
    }

    /** Behind closed scutes nothing of the body is left to see, and nothing may stick out of them. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayer(RenderPlayerEvent.Pre event) {
        Shell shell = SHELLS.get(event.getEntity().getId());
        // Not in the inventory, where there is no shell around it
        if (shell != null && shell.endedAt < 0 && shell.closed(event.getPartialTick()) >= 1 && Minecraft.getInstance().screen == null) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || level == null || MutationModels.baked == null) return;
        SkillRenderer.render(event, level);
        CocoonRenderer.render(event, level);
        OreRenderer.render(event, level);
    }

    // ---- The wave of the heart ----

    /** Whether the player's last heartbeat has reached it and still shows it. */
    static boolean revealsByHeart(Player player, Entity entity) {
        if (PULSES.isEmpty() || entity == player || !(entity instanceof LivingEntity living) || living.isDeadOrDying() || entity instanceof ArmorStand) return false;
        for (Pulse pulse : PULSES) {
            if (pulse.player != player.getId() || pulse.age > pulse.ticks) continue;
            double reach = Math.min(pulse.radius, pulse.age * Pulse.SPEED);
            return entity.distanceToSqr(pulse.middle) <= reach * reach;
        }
        return false;
    }

    /** Gold for what can be eaten, the red of a fleshy fungus for enemies, bone for the rest. */
    static int heartColour(Player player, Entity entity) {
        if (Heartbeat.isPrey(player, entity)) return 0xEDA853;
        return entity instanceof Enemy || SporeMobs.isSpore(entity) ? 0xB0442C : 0xE2DFDF;
    }
}
