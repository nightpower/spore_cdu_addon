package com.Harbinger.sporeaddon.antigen;

import com.Harbinger.sporeaddon.AddonCreativeTabs;
import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Supplier;

/** The antigen, the parts for it from the ruined bunkers, its solution and its potions. */
public final class AntigenContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, SporeAddon.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, SporeAddon.MODID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(BuiltInRegistries.FLUID, SporeAddon.MODID);
    private static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, SporeAddon.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(BuiltInRegistries.MOB_EFFECT, SporeAddon.MODID);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(BuiltInRegistries.POTION, SporeAddon.MODID);

    public static final int USES = 16;

    public static final Supplier<Item> CULTURE = part("antibody_culture");
    public static final Supplier<Item> CASING = part("antigen_casing");
    public static final Supplier<Item> STABILIZER = part("antigen_stabilizer");
    public static final Supplier<Item> ANTIGEN = ITEMS.register("antigen",
            () -> new AntigenItem(new Item.Properties().durability(USES).rarity(Rarity.RARE)));

    public static final Supplier<FluidType> SOLUTION_TYPE = FLUID_TYPES.register("antigen_solution", () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid_type.sporeaddon.antigen_solution").canExtinguish(true).supportsBoating(true)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
    public static final Supplier<FlowingFluid> SOLUTION = FLUIDS.register("antigen_solution", () -> new BaseFlowingFluid.Source(solution()));
    public static final Supplier<FlowingFluid> FLOWING_SOLUTION = FLUIDS.register("flowing_antigen_solution", () -> new BaseFlowingFluid.Flowing(solution()));
    public static final Supplier<LiquidBlock> SOLUTION_BLOCK = BLOCKS.register("antigen_solution", () -> new LiquidBlock(SOLUTION.get(),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).replaceable().noCollission().strength(100).pushReaction(PushReaction.DESTROY)
                    .noLootTable().liquid().sound(SoundType.EMPTY)));
    public static final Supplier<Item> SOLUTION_BUCKET = ITEMS.register("antigen_solution_bucket",
            () -> new BucketItem(SOLUTION.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    public static final Holder<MobEffect> PURIFICATION = EFFECTS.register("purification", PurificationEffect::new);
    public static final Holder<Potion> POTION = potion("purification", 3600, 0);
    public static final Holder<Potion> LONG_POTION = potion("long_purification", 9600, 0);
    public static final Holder<Potion> STRONG_POTION = potion("strong_purification", 1800, 1);

    private AntigenContent() {}

    private static BaseFlowingFluid.Properties solution() {
        return new BaseFlowingFluid.Properties(SOLUTION_TYPE, SOLUTION, FLOWING_SOLUTION).bucket(SOLUTION_BUCKET).block(SOLUTION_BLOCK);
    }

    private static Holder<Potion> potion(String name, int ticks, int amplifier) {
        return POTIONS.register(name, () -> new Potion("sporeaddon.purification", new MobEffectInstance(PURIFICATION, ticks, amplifier)));
    }

    private static Supplier<Item> part(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
                lines.add(Component.translatable("tooltip.sporeaddon.antigen_part").withStyle(ChatFormatting.GRAY));
            }
        });
    }

    /** Called from the mod's constructor. */
    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        EFFECTS.register(modEventBus);
        POTIONS.register(modEventBus);
        modEventBus.addListener(AntigenContent::fillTab);
        NeoForge.EVENT_BUS.register(AntigenEvents.class);
    }

    public static void defineConfig(ModConfigSpec.Builder builder) { AntigenConfig.define(builder); }

    /** Every use costs the antigen some durability, see {@link AntigenItem#getCraftingRemainingItem}. */
    static void brewing(net.minecraft.world.item.alchemy.PotionBrewing.Builder builder) {
        builder.addMix(Potions.AWKWARD, ANTIGEN.get(), POTION);
        builder.addMix(POTION, Items.REDSTONE, LONG_POTION);
        builder.addMix(POTION, Items.GLOWSTONE_DUST, STRONG_POTION);
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != AddonCreativeTabs.SPORE_ADDON_TAB.get()) return;
        event.accept(ANTIGEN.get());
        event.accept(CULTURE.get());
        event.accept(CASING.get());
        event.accept(STABILIZER.get());
        event.accept(SOLUTION_BUCKET.get());
    }
}
