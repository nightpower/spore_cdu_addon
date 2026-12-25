package com.Harbinger.sporeaddon.mutation.mixin;

import com.Harbinger.sporeaddon.mutation.Cleaver;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Loot tables look for Looting in the equipment slots, and the cleaver is in none of them. */
@Mixin(EnchantmentHelper.class)
abstract class EnchantmentHelperMixin {
    @ModifyReturnValue(method = "getEnchantmentLevel(Lnet/minecraft/core/Holder;Lnet/minecraft/world/entity/LivingEntity;)I", at = @At("RETURN"))
    private static int sporeaddon$cleaverEnchantments(int original, Holder<Enchantment> enchantment, LivingEntity entity) {
        return entity instanceof Player player && Mutations.isCleaverOut(player)
                ? Math.max(original, Cleaver.enchantmentLevel(player, enchantment)) : original;
    }
}
