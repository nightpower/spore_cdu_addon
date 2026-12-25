package com.Harbinger.sporeaddon.mutation.mixin;

import com.Harbinger.sporeaddon.mutation.MutationMovement;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Asks the server to start gliding on the second press of jump, as with an elytra. */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;canElytraFly(Lnet/minecraft/world/entity/LivingEntity;)Z"))
    private boolean sporeaddon$wings(ItemStack chest, LivingEntity entity, Operation<Boolean> original) {
        return original.call(chest, entity) || MutationMovement.hasWings(entity);
    }
}
