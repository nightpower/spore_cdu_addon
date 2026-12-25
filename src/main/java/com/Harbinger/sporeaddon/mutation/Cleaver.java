package com.Harbinger.sporeaddon.mutation;

import com.Harbinger.sporeaddon.AddonItems;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.HashMap;
import java.util.Map;

/** Damage and enchantments of the cleaver arm. */
public final class Cleaver {
    /**
     * Never put into an inventory. Vanilla reads the enchantments and the behaviour of a weapon from an item,
     * so a hit of the arm shows this one.
     */
    public static class ArmItem extends Item {
        public ArmItem(Properties properties) { super(properties); }

        @Override
        public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) { return true; }

        @Override
        public int getEnchantmentValue(ItemStack stack) { return 0; }
    }

    private Cleaver() {}

    /** Damage of one full hit, for a player with the given share of health. */
    public static double damage(int level, double healthShare) {
        double base = scale(level, Mutation.CLEAVER_ARM.maxLevel, MutationConfig.CLEAVER_DAMAGE.get(), MutationConfig.CLEAVER_MAX_DAMAGE.get());
        double low = MutationConfig.CLEAVER_LOW_HEALTH.get();
        return base * (low + (1 - low) * Math.clamp(healthShare, 0, 1));
    }

    static double scale(int level, int maxLevel, double first, double last) {
        return maxLevel <= 1 ? last : first + (last - first) * (level - 1) / (maxLevel - 1);
    }

    /** The arm as a weapon, with everything it has absorbed. */
    public static ItemStack weapon(Player player) {
        ItemStack stack = new ItemStack(AddonItems.CLEAVER_ARM.get());
        Map<String, Integer> absorbed = Mutations.state(player).enchantments();
        if (absorbed.isEmpty()) return stack;
        var registry = player.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        absorbed.forEach((id, level) -> {
            ResourceLocation location = ResourceLocation.tryParse(id);
            if (location != null) {
                registry.getHolder(ResourceKey.create(Registries.ENCHANTMENT, location)).ifPresent(holder -> enchantments.set(holder, level));
            }
        });
        stack.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        return stack;
    }

    public static int enchantmentLevel(Player player, Holder<Enchantment> enchantment) {
        return enchantment.unwrapKey().map(key -> Mutations.state(player).enchantments().getOrDefault(key.location().toString(), 0)).orElse(0);
    }

    /** What the arm would take from the item: supported by the arm, better than what it has and not in conflict with it. */
    static Map<String, Integer> absorbable(Player player, ItemStack food) {
        Map<String, Integer> gained = new HashMap<>();
        Map<String, Integer> owned = Mutations.state(player).enchantments();
        ItemStack weapon = weapon(player);
        ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(weapon.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(food).entrySet()) {
            Holder<Enchantment> holder = entry.getKey();
            String id = holder.unwrapKey().map(key -> key.location().toString()).orElse(null);
            if (id == null || !holder.value().isSupportedItem(weapon) || owned.getOrDefault(id, 0) >= entry.getIntValue()) continue;
            boolean conflict = all.keySet().stream().anyMatch(other -> !other.equals(holder) && !Enchantment.areCompatible(holder, other));
            if (conflict || !owned.containsKey(id) && all.keySet().size() >= MutationConfig.CLEAVER_ENCHANTMENTS.get()) continue;
            all.set(holder, entry.getIntValue());
            gained.put(id, entry.getIntValue());
        }
        return gained;
    }

    /** Feeds the item in the off hand to the arm. The item is used up only if the arm took something. */
    public static boolean absorb(ServerPlayer player) {
        if (!Mutations.has(player, Mutation.CLEAVER_ARM)) return false;
        ItemStack food = player.getOffhandItem();
        Map<String, Integer> gained = absorbable(player, food);
        if (gained.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.sporeaddon.cleaver.nothing_to_absorb"), true);
            return false;
        }
        MutationState state = Mutations.state(player);
        Map<String, Integer> merged = new HashMap<>(state.enchantments());
        merged.putAll(gained);
        // Not consume(): in creative the item would stay, which is not what the button says
        food.shrink(1);
        Mutations.setState(player, state.withEnchantments(merged));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1, 0.5F);
        player.displayClientMessage(Component.translatable("message.sporeaddon.cleaver.absorbed", gained.size()), true);
        return true;
    }
}
