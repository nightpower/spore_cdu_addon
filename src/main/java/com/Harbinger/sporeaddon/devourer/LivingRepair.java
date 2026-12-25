package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.Spore.Sitems.BaseWeapons.SporeArmorData;
import com.Harbinger.Spore.Sitems.BaseWeapons.SporeWeaponData;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.Mutations;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Meals mend Spore's gear, its additional durability included. */
public final class LivingRepair {
    private static final TagKey<Item> ARMOR = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("spore", "enchantable_armor_items"));
    private static final TagKey<Item> WEAPONS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("spore", "enchantable_weapon_items"));

    private LivingRepair() {}

    public static boolean isSporeArmor(ItemStack stack) { return stack.is(ARMOR) || stack.getItem() instanceof SporeArmorData; }

    public static boolean isSporeWeapon(ItemStack stack) { return stack.is(WEAPONS) || stack.getItem() instanceof SporeWeaponData; }

    static void repair(Player player, Food food) {
        double weapon = DevourerConfig.weaponRepair(Mutations.level(player, Mutation.WEAPON_REPAIR));
        for (ItemStack held : player.getHandSlots()) {
            if (isSporeWeapon(held) || Infection.isInfected(held)) repair(held, weapon);
        }
        // Otherwise a few chickens would do for a whole set
        double armor = food != Food.NORMAL && Mutations.has(player, Mutation.FULL_RESTORATION) ? 1
                : DevourerConfig.armorRepair(Mutations.level(player, Mutation.ARMOR_REPAIR));
        for (ItemStack worn : player.getArmorSlots()) {
            if (isSporeArmor(worn)) repair(worn, armor);
        }
    }

    /** Ordinary durability first, what is left goes into Spore's additional one. A share of 1 fills both. */
    static void repair(ItemStack stack, double share) {
        if (share <= 0 || !stack.isDamageableItem()) return;
        int points = (int) Math.ceil(stack.getMaxDamage() * share);
        int mended = Math.min(points, stack.getDamageValue());
        if (mended > 0) stack.setDamageValue(stack.getDamageValue() - mended);
        int rest = share >= 1 ? Integer.MAX_VALUE : points - mended;
        if (rest <= 0) return;
        if (stack.getItem() instanceof SporeArmorData data) {
            int missing = data.getMaxTrueAdditionalDurability(stack) - data.getAdditionalDurability(stack);
            if (missing > 0) data.setAdditionalDurability(data.getAdditionalDurability(stack) + Math.min(rest, missing), stack);
        } else if (stack.getItem() instanceof SporeWeaponData data) {
            int missing = data.getMaxTrueAdditionalDurability(stack) - data.getAdditionalDurability(stack);
            if (missing > 0) data.setAdditionalDurability(data.getAdditionalDurability(stack) + Math.min(rest, missing), stack);
        }
    }
}
