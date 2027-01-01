package com.Harbinger.sporeaddon.mutation.skill;

import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.devourer.Food;
import com.Harbinger.sporeaddon.industry.defence.ShipSpace;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.MutationConfig;
import com.Harbinger.sporeaddon.mutation.MutationState;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The flesh remembers what it has absorbed and can do its trick once. Nothing here changes a block. */
public final class FleshMemory {
    /** The ids are saved. Mobs of #sporeaddon:flesh_memory/&lt;id&gt; always give that ability. */
    public enum Ability {
        WEB("web"), BONES("bones"), EXPLOSION("explosion"), BLINK("blink"), FIRE("fire"), ACID("acid"), ROAR("roar");

        public final String id;
        private final TagKey<EntityType<?>> tag;

        Ability(String id) {
            this.id = id;
            tag = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "flesh_memory/" + id));
        }

        @Nullable
        static Ability byId(String id) {
            for (Ability ability : values()) if (ability.id.equals(id)) return ability;
            return null;
        }
    }

    private static final double WEB_RANGE = 14, WEB_RADIUS = 2.5, SPRAY_RANGE = 7, BLAST_RADIUS = 4.5, ROAR_RADIUS = 8, BLINK_RANGE = 20;
    private static final int WEB_TICKS = 100, ROAR_TICKS = 160, BONES = 9, MAX_DROP = 6;
    /** Cosine of half the angle of a spray. */
    private static final double SPRAY_ANGLE = 0.8;
    private static final float BONE_SPEED = 2;

    private FleshMemory() {}

    /** What that mob leaves behind, null for nothing. */
    @Nullable
    public static Ability of(LivingEntity eaten) {
        for (Ability ability : Ability.values()) if (eaten.getType().is(ability.tag)) return ability;
        if (!(eaten instanceof Mob mob)) return null;
        boolean elite = Food.of(mob) == Food.ELITE;
        if (SporeMobs.isSpore(mob)) return elite ? Ability.ROAR : Ability.ACID;
        if (mob instanceof Spider) return Ability.WEB;
        if (mob.getType().is(EntityTypeTags.SKELETONS)) return Ability.BONES;
        if (mob instanceof Creeper) return Ability.EXPLOSION;
        if (mob instanceof EnderMan) return Ability.BLINK;
        if (mob instanceof Blaze || mob instanceof MagmaCube) return Ability.FIRE;
        return elite ? Ability.ROAR : null;
    }

    public static void remember(ServerPlayer player, LivingEntity eaten) {
        int room = Mutations.level(player, Mutation.FLESH_MEMORY);
        Ability ability = room > 0 ? of(eaten) : null;
        if (ability == null) return;
        MutationState state = Mutations.state(player);
        List<String> memories = new ArrayList<>(state.memories());
        memories.add(ability.id);
        while (memories.size() > room) memories.removeFirst();
        Mutations.setState(player, state.withMemories(memories));
        player.displayClientMessage(Component.translatable("message.sporeaddon.memory.learned",
                Component.translatable("memory.sporeaddon." + ability.id)), true);
    }

    /** Uses up the newest memory. One that finds no target or no place stays. */
    public static boolean use(ServerPlayer player) {
        if (!MutationAbilities.isReady(player, Mutation.FLESH_MEMORY)) return false;
        List<String> memories = new ArrayList<>(Mutations.state(player).memories());
        // Left over from another version
        memories.removeIf(id -> Ability.byId(id) == null);
        if (memories.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.memory.empty"), true);
            return false;
        }
        boolean done = switch (Ability.byId(memories.getLast())) {
            case WEB -> web(player);
            case BONES -> bones(player);
            case EXPLOSION -> explosion(player);
            case BLINK -> blink(player);
            case FIRE -> fire(player);
            case ACID -> acid(player);
            case ROAR -> roar(player);
        };
        if (!done) {
            player.playNotifySound(SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.5F, 0.6F);
            return false;
        }
        memories.removeLast();
        Mutations.setState(player, Mutations.state(player).withMemories(memories));
        MutationAbilities.spend(player, Mutation.FLESH_MEMORY, SkillConfig.MEMORY_COOLDOWN.get());
        return true;
    }

    private static float damage() { return SkillConfig.MEMORY_DAMAGE.get().floatValue(); }

    /** Snares the mob closest to the line of sight and everything next to it. */
    private static boolean web(ServerPlayer player) {
        Mob target = inFront(player, WEB_RANGE, 0.94).stream().min(Comparator.comparingDouble(mob -> -aim(player, mob))).orElse(null);
        if (target == null) return false;
        ParticleOptions threads = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState());
        for (Mob mob : around(player, target.getBoundingBox().getCenter(), WEB_RADIUS)) {
            if (!mayHit(player, mob)) continue;
            // Six levels of slowness leave nothing of the speed
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, WEB_TICKS, 6), player);
            mob.setDeltaMovement(0, Math.min(0, mob.getDeltaMovement().y), 0);
            mob.hurtMarked = true;
            player.serverLevel().sendParticles(threads, mob.getX(), mob.getY(0.5), mob.getZ(), 40, mob.getBbWidth() / 2, mob.getBbHeight() / 3, mob.getBbWidth() / 2, 0);
        }
        line(player, target.getBoundingBox().getCenter(), threads);
        sound(player, SoundEvents.SPIDER_AMBIENT, 0.7F);
        sound(player, SoundEvents.COBWEB_PLACE, 0.8F);
        return true;
    }

    private static boolean bones(ServerPlayer player) {
        for (int i = 0; i < BONES; i++) {
            Arrow bone = new Arrow(player.level(), player, new ItemStack(Items.ARROW), null) {
                @Override
                protected boolean canHitEntity(Entity target) {
                    return super.canHitEntity(target) && target instanceof Mob mob && isVictim(mob) && mayHit(player, mob);
                }
            };
            bone.pickup = AbstractArrow.Pickup.DISALLOWED;
            // An arrow does its base damage times its speed
            bone.setBaseDamage(damage() / BONE_SPEED);
            bone.shootFromRotation(player, player.getXRot(), player.getYRot() + (i - BONES / 2) * 4, 0, BONE_SPEED, 1.5F);
            player.level().addFreshEntity(bone);
        }
        sound(player, SoundEvents.SKELETON_SHOOT, 0.6F);
        sound(player, SoundEvents.BONE_BLOCK_BREAK, 0.7F);
        return true;
    }

    private static boolean explosion(ServerPlayer player) {
        Vec3 middle = player.getBoundingBox().getCenter();
        for (Mob mob : around(player, middle, BLAST_RADIUS)) {
            if (!mayHit(player, mob)) continue;
            double near = 1 - mob.distanceTo(player) / (BLAST_RADIUS * 2);
            mob.hurt(player.damageSources().explosion(player, player), (float) (damage() * 3 * Math.max(0.5, near)));
            push(player, mob, 1.2);
        }
        player.serverLevel().sendParticles(ParticleTypes.EXPLOSION_EMITTER, middle.x, middle.y, middle.z, 1, 0, 0, 0, 0);
        sound(player, SoundEvents.GENERIC_EXPLODE.value(), 0.9F);
        return true;
    }

    private static boolean blink(ServerPlayer player) {
        Vec3 spot = blinkSpot(player);
        if (spot == null) return false;
        EntityTeleportEvent.EnderEntity event = EventHooks.onEnderTeleport(player, spot.x, spot.y, spot.z);
        if (event.isCanceled()) return false;
        player.stopRiding();
        sound(player, SoundEvents.ENDERMAN_TELEPORT, 0.8F);
        player.serverLevel().sendParticles(ParticleTypes.CRIMSON_SPORE, player.getX(), player.getY(0.5), player.getZ(), 30, 0.3, 0.6, 0.3, 0.02);
        player.teleportTo(event.getTargetX(), event.getTargetY(), event.getTargetZ());
        player.resetFallDistance();
        sound(player, SoundEvents.ENDERMAN_TELEPORT, 0.8F);
        return true;
    }

    /** The farthest place along the line of sight with room to stand and ground below it, null if there is none. */
    @Nullable
    public static Vec3 blinkSpot(ServerPlayer player) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        Vec3 end = clip(player, eye, eye.add(look.scale(BLINK_RANGE)));
        double far = end == null ? BLINK_RANGE : end.distanceTo(eye);
        // A block of a ship that could not be found in the world
        if (far > BLINK_RANGE + 1) return null;
        for (double way = far; way > 2; way -= 0.5) {
            Vec3 at = eye.add(look.scale(way));
            // Looking up at a ledge or down at the ground, the feet go to where the eyes point
            Vec3 floor = clip(player, at.add(0, 0.1, 0), at.add(0, -MAX_DROP, 0));
            if (floor == null) continue;
            Vec3 spot = new Vec3(at.x, floor.y + 0.01, at.z);
            if (spot.distanceTo(player.position()) > 1.5 && isSafe(player, spot)) return spot;
        }
        return null;
    }

    private static boolean isSafe(ServerPlayer player, Vec3 spot) {
        AABB body = player.getDimensions(player.getPose()).makeBoundingBox(spot);
        return player.level().getWorldBorder().isWithinBounds(body) && player.level().noCollision(player, body)
                && player.level().getBlockStates(body.inflate(0, 0.1, 0)).noneMatch(state -> state.getFluidState().is(FluidTags.LAVA)
                || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS));
    }

    /** Where the way is blocked, as seen in the world. */
    @Nullable
    private static Vec3 clip(ServerPlayer player, Vec3 from, Vec3 to) {
        BlockHitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? null : ShipSpace.toWorld(player.level(), hit.getLocation());
    }

    private static boolean fire(ServerPlayer player) {
        for (Mob mob : inFront(player, SPRAY_RANGE, SPRAY_ANGLE)) {
            if (mob.fireImmune() || !mayHit(player, mob)) continue;
            mob.hurt(player.damageSources().indirectMagic(player, player), damage());
            mob.igniteForSeconds(6);
        }
        spray(player, ParticleTypes.FLAME);
        sound(player, SoundEvents.BLAZE_SHOOT, 0.7F);
        return true;
    }

    private static boolean acid(ServerPlayer player) {
        for (Mob mob : inFront(player, SPRAY_RANGE, SPRAY_ANGLE)) {
            if (!mayHit(player, mob)) continue;
            mob.hurt(player.damageSources().indirectMagic(player, player), damage() / 2);
            mob.addEffect(new MobEffectInstance(Seffects.CORROSION, 200, MutationConfig.ACID_AMPLIFIER.get()), player);
            MobEffectInstance poison = new MobEffectInstance(MobEffects.POISON, 100, 1);
            mob.addEffect(mob.canBeAffected(poison) ? poison : new MobEffectInstance(MobEffects.WITHER, 100, 1), player);
        }
        spray(player, ParticleTypes.SNEEZE);
        sound(player, SoundEvents.LLAMA_SPIT, 0.6F);
        return true;
    }

    private static boolean roar(ServerPlayer player) {
        for (Mob mob : around(player, player.getBoundingBox().getCenter(), ROAR_RADIUS)) {
            if (!mayHit(player, mob)) continue;
            push(player, mob, 1.8);
            mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ROAR_TICKS, 1), player);
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ROAR_TICKS, 1), player);
        }
        player.serverLevel().sendParticles(ParticleTypes.POOF, player.getX(), player.getY(0.5), player.getZ(), 60, 0.6, 0.4, 0.6, 0.4);
        sound(player, SoundEvents.RAVAGER_ROAR, 0.8F);
        return true;
    }

    private static boolean isVictim(Mob mob) {
        return mob.isAlive() && !(mob instanceof OwnableEntity pet && pet.getOwnerUUID() != null);
    }

    private static boolean mayHit(ServerPlayer player, Mob mob) { return !player.isAlliedTo(mob) && CommonHooks.onPlayerAttackTarget(player, mob); }

    private static List<Mob> around(ServerPlayer player, Vec3 middle, double radius) {
        return player.serverLevel().getEntitiesOfClass(Mob.class, AABB.ofSize(middle, radius * 2, radius * 2, radius * 2),
                mob -> isVictim(mob) && mob.getBoundingBox().distanceToSqr(middle) <= radius * radius && player.hasLineOfSight(mob));
    }

    private static List<Mob> inFront(ServerPlayer player, double range, double angle) {
        Vec3 eye = player.getEyePosition();
        return around(player, eye, range).stream().filter(mob -> aim(player, mob) >= angle || mob.getBoundingBox().contains(eye)).toList();
    }

    /** How exactly the player looks at it, 1 at its middle. */
    private static double aim(ServerPlayer player, Mob mob) {
        return mob.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize().dot(player.getLookAngle());
    }

    private static void push(ServerPlayer player, Mob mob, double strength) {
        mob.knockback(strength, player.getX() - mob.getX(), player.getZ() - mob.getZ());
        mob.hurtMarked = true;
    }

    private static void spray(ServerPlayer player, ParticleOptions particle) {
        Vec3 look = player.getLookAngle(), mouth = player.getEyePosition().add(0, -0.25, 0);
        for (double way = 1; way <= SPRAY_RANGE; way += 0.5) {
            Vec3 at = mouth.add(look.scale(way));
            double spread = way * 0.18;
            player.serverLevel().sendParticles(particle, at.x, at.y, at.z, 7, spread, spread, spread, 0.02);
        }
    }

    private static void line(ServerPlayer player, Vec3 to, ParticleOptions particle) {
        Vec3 from = player.getEyePosition().add(0, -0.3, 0), way = to.subtract(from);
        int steps = (int) Math.ceil(way.length() * 2);
        for (int i = 2; i < steps; i++) {
            Vec3 at = from.add(way.scale((double) i / steps));
            player.serverLevel().sendParticles(particle, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
        }
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float pitch) {
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1, pitch);
    }
}
