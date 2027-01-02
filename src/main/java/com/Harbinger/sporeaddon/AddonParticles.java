package com.Harbinger.sporeaddon;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class AddonParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, SporeAddon.MODID);

    /** Seeds, petals and pollen of the mandara. */
    public static final Supplier<SimpleParticleType> MANDARA = PARTICLES.register("mandara", () -> new SimpleParticleType(false));

    private AddonParticles() {}
}
