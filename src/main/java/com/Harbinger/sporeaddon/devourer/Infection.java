package com.Harbinger.sporeaddon.devourer;

import com.Harbinger.sporeaddon.SporeAddon;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Ordinary melee weapons grown over with the devourer strain. A component, so it works on swords of any mod. */
public final class Infection {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SporeAddon.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, SporeAddon.MODID);

    public static final Supplier<DataComponentType<Boolean>> INFECTED = COMPONENTS.registerComponentType("devourer_infected",
            builder -> builder.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));
    public static final Supplier<RecipeSerializer<Recipe>> SERIALIZER = SERIALIZERS.register("infect_weapon", Serializer::new);
    public static final TagKey<Item> INFECTABLE =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "infectable"));

    private Infection() {}

    public static void register(IEventBus bus) {
        COMPONENTS.register(bus);
        SERIALIZERS.register(bus);
    }

    public static boolean isInfected(ItemStack stack) { return stack.getOrDefault(INFECTED.get(), false); }

    /** Melee weapons that are not infected yet. Spore's own are mutated by nature. */
    public static boolean canInfect(ItemStack stack) {
        Item item = stack.getItem();
        return !stack.isEmpty() && !isInfected(stack) && !LivingRepair.isSporeWeapon(stack) && !(item instanceof ProjectileWeaponItem)
                && (stack.is(INFECTABLE) || item instanceof SwordItem || item instanceof AxeItem || item instanceof MaceItem);
    }

    /** Smithing table: weapon and strain, no template. Everything else on the weapon stays. */
    public record Recipe(Ingredient strain) implements SmithingRecipe {
        @Override
        public boolean matches(SmithingRecipeInput input, Level level) {
            return input.template().isEmpty() && canInfect(input.base()) && strain.test(input.addition());
        }

        @Override
        public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
            ItemStack result = input.base().copyWithCount(1);
            result.set(INFECTED.get(), true);
            return result;
        }

        @Override
        public ItemStack getResultItem(HolderLookup.Provider registries) { return ItemStack.EMPTY; }

        @Override
        public boolean isSpecial() { return true; }

        @Override
        public boolean isTemplateIngredient(ItemStack stack) { return false; }

        @Override
        public boolean isBaseIngredient(ItemStack stack) { return canInfect(stack); }

        @Override
        public boolean isAdditionIngredient(ItemStack stack) { return strain.test(stack); }

        @Override
        public RecipeSerializer<?> getSerializer() { return SERIALIZER.get(); }
    }

    private static final class Serializer implements RecipeSerializer<Recipe> {
        private static final MapCodec<Recipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("addition").forGetter(Recipe::strain)).apply(instance, Recipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, Recipe> STREAM_CODEC =
                StreamCodec.composite(Ingredient.CONTENTS_STREAM_CODEC, Recipe::strain, Recipe::new);

        @Override
        public MapCodec<Recipe> codec() { return CODEC; }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, Recipe> streamCodec() { return STREAM_CODEC; }
    }
}
