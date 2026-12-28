package com.Harbinger.sporeaddon.mutation.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What a mob leaves behind, without killing it. */
@Mixin(LivingEntity.class)
public interface DeathLootInvoker {
    @Invoker("dropAllDeathLoot")
    void sporeaddon$dropAllDeathLoot(ServerLevel level, DamageSource source);
}
