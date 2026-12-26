package com.Harbinger.sporeaddon.industry.mixin;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.TorquePropagator;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

/** Create keeps the list of all kinetic networks to itself. */
@Mixin(TorquePropagator.class)
public interface TorquePropagatorAccessor {
    @Accessor("networks")
    static Map<LevelAccessor, Map<Long, KineticNetwork>> getNetworks() { throw new AssertionError(); }
}
