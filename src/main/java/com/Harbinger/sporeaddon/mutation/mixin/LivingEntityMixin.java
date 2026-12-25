package com.Harbinger.sporeaddon.mutation.mixin;

import com.Harbinger.sporeaddon.mutation.Cleaver;
import com.Harbinger.sporeaddon.mutation.MutationMovement;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets vanilla do the climbing, gliding and weapon effects, there are no events for these. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
    @ModifyReturnValue(method = "onClimbable", at = @At("RETURN"))
    private boolean sporeaddon$climbWalls(boolean original) {
        return original || (Object) this instanceof Player player && MutationMovement.isClimbing(player);
    }

    @WrapOperation(method = "updateFallFlying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;canElytraFly(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean sporeaddon$keepGliding(ItemStack chest, LivingEntity entity, Operation<Boolean> original) {
        return original.call(chest, entity) || MutationMovement.hasWings(entity);
    }

    @WrapOperation(method = "updateFallFlying", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;elytraFlightTick(Lnet/minecraft/world/entity/LivingEntity;I)Z"))
    private boolean sporeaddon$glideWithoutElytra(ItemStack chest, LivingEntity entity, int ticks, Operation<Boolean> original) {
        return chest.canElytraFly(entity) ? original.call(chest, entity, ticks) : MutationMovement.hasWings(entity);
    }

    @ModifyReturnValue(method = "getWeaponItem", at = @At("RETURN"))
    private ItemStack sporeaddon$cleaverAsWeapon(ItemStack original) {
        return (Object) this instanceof Player player && Mutations.isCleaverOut(player) ? Cleaver.weapon(player) : original;
    }
}
