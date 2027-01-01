package com.Harbinger.sporeaddon;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public class AddonEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, SporeAddon.MODID);

    public static final Supplier<EntityType<CDUDecoyEntity>> CDU_DECOY = ENTITIES.register("cdu_decoy",
            () -> EntityType.Builder.<CDUDecoyEntity>of(CDUDecoyEntity::new, MobCategory.MISC)
                    .sized(3.0f, 3.0f)
                    .clientTrackingRange(4)
                    .updateInterval(20)
                    .noSave()
                    .build("cdu_decoy"));

    public static final Supplier<EntityType<com.Harbinger.sporeaddon.control.AlphaDoppelganger>> ALPHA_DOPPELGANGER = ENTITIES.register("alpha_doppelganger",
            () -> EntityType.Builder.<com.Harbinger.sporeaddon.control.AlphaDoppelganger>of(com.Harbinger.sporeaddon.control.AlphaDoppelganger::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f)
                    .eyeHeight(1.62f)
                    .clientTrackingRange(10)
                    .build("alpha_doppelganger"));

    public static final Supplier<EntityType<com.Harbinger.sporeaddon.devourer.DevouredHost>> DEVOURED_HOST = ENTITIES.register("devoured_host",
            () -> EntityType.Builder.<com.Harbinger.sporeaddon.devourer.DevouredHost>of(com.Harbinger.sporeaddon.devourer.DevouredHost::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f)
                    .eyeHeight(1.62f)
                    .clientTrackingRange(10)
                    .build("devoured_host"));

    public static final Supplier<EntityType<com.Harbinger.sporeaddon.control.SuperNestHeart>> SUPER_NEST_HEART = ENTITIES.register("super_nest_heart",
            () -> EntityType.Builder.<com.Harbinger.sporeaddon.control.SuperNestHeart>of(com.Harbinger.sporeaddon.control.SuperNestHeart::new, MobCategory.MISC)
                    .sized(3.0f, 3.5f)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build("super_nest_heart"));

    public static final Supplier<EntityType<com.Harbinger.sporeaddon.unknown.UnknownCreature>> UNKNOWN_CREATURE = ENTITIES.register("unknown_creature",
            () -> EntityType.Builder.<com.Harbinger.sporeaddon.unknown.UnknownCreature>of(com.Harbinger.sporeaddon.unknown.UnknownCreature::new, MobCategory.MONSTER)
                    .sized(0.9f, 1.7f)
                    .eyeHeight(1.4f)
                    .clientTrackingRange(8)
                    .build("unknown_creature"));

    public static final Supplier<EntityType<com.Harbinger.sporeaddon.unknown.FleshChunk>> FLESH_CHUNK = ENTITIES.register("flesh_chunk",
            () -> EntityType.Builder.<com.Harbinger.sporeaddon.unknown.FleshChunk>of(com.Harbinger.sporeaddon.unknown.FleshChunk::new, MobCategory.MISC)
                    .sized(0.9f, 0.8f)
                    .clientTrackingRange(8)
                    .build("flesh_chunk"));

    public static final Supplier<EntityType<com.Harbinger.sporeaddon.unknown.FleshWorm>> FLESH_WORM = ENTITIES.register("flesh_worm",
            () -> EntityType.Builder.<com.Harbinger.sporeaddon.unknown.FleshWorm>of(com.Harbinger.sporeaddon.unknown.FleshWorm::new, MobCategory.MONSTER)
                    .sized(0.9f, 0.8f)
                    .eyeHeight(0.5f)
                    .clientTrackingRange(8)
                    .build("flesh_worm"));

    public static final Supplier<EntityType<com.Harbinger.sporeaddon.unknown.WormBoss>> WORM_BOSS = ENTITIES.register("worm_boss",
            () -> EntityType.Builder.<com.Harbinger.sporeaddon.unknown.WormBoss>of(com.Harbinger.sporeaddon.unknown.WormBoss::new, MobCategory.MONSTER)
                    .sized(4.2f, 3.8f)
                    .eyeHeight(2.5f)
                    .clientTrackingRange(10)
                    .build("worm_boss"));

    public static final Supplier<EntityType<com.Harbinger.sporeaddon.mutation.skill.OffspringEntity>> OFFSPRING = ENTITIES.register("offspring",
            () -> EntityType.Builder.<com.Harbinger.sporeaddon.mutation.skill.OffspringEntity>of(com.Harbinger.sporeaddon.mutation.skill.OffspringEntity::new, MobCategory.MISC)
                    .sized(0.6f, 0.5f)
                    .eyeHeight(0.3f)
                    .clientTrackingRange(8)
                    .build("offspring"));
}
