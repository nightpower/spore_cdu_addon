package com.Harbinger.sporeaddon.industry.defence;

import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonCreativeTabs;
import com.Harbinger.sporeaddon.SporeAddon;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.api.stress.BlockStressValues;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Supplier;

/** Spore filter, sprayer and seismic sensor. */
public final class DefenceContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, SporeAddon.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, SporeAddon.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, SporeAddon.MODID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(BuiltInRegistries.FLUID, SporeAddon.MODID);
    private static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, SporeAddon.MODID);

    public static final Supplier<SporeFilterBlock> SPORE_FILTER = BLOCKS.register("spore_filter", () -> new SporeFilterBlock(machine()
            .lightLevel(state -> state.getValue(SporeFilterBlock.LIT) ? 5 : 0)));
    public static final Supplier<SprayerBlock> SPRAYER = BLOCKS.register("sprayer", () -> new SprayerBlock(machine()));
    public static final Supplier<SeismicSensorBlock> SEISMIC_SENSOR = BLOCKS.register("seismic_sensor", () -> new SeismicSensorBlock(machine().noOcclusion()));

    public static final Supplier<Item> SPORE_FILTER_ITEM = item("spore_filter", SPORE_FILTER);
    public static final Supplier<Item> SPRAYER_ITEM = item("sprayer", SPRAYER);
    public static final Supplier<Item> SEISMIC_SENSOR_ITEM = item("seismic_sensor", SEISMIC_SENSOR);

    public static final Supplier<BlockEntityType<SporeFilterBlockEntity>> SPORE_FILTER_BE = BLOCK_ENTITIES.register("spore_filter",
            () -> BlockEntityType.Builder.of(DefenceContent::newFilter, SPORE_FILTER.get()).build(null));
    public static final Supplier<BlockEntityType<SprayerBlockEntity>> SPRAYER_BE = BLOCK_ENTITIES.register("sprayer",
            () -> BlockEntityType.Builder.of(DefenceContent::newSprayer, SPRAYER.get()).build(null));

    public static final Supplier<FluidType> ANTISEPTIC_TYPE = FLUID_TYPES.register("antiseptic", () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid_type.sporeaddon.antiseptic").canExtinguish(true).supportsBoating(true)
            .sound(SoundActions.BUCKET_FILL, net.minecraft.sounds.SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, net.minecraft.sounds.SoundEvents.BUCKET_EMPTY)));
    public static final Supplier<FlowingFluid> ANTISEPTIC = FLUIDS.register("antiseptic", () -> new BaseFlowingFluid.Source(antiseptic()));
    public static final Supplier<FlowingFluid> FLOWING_ANTISEPTIC = FLUIDS.register("flowing_antiseptic", () -> new BaseFlowingFluid.Flowing(antiseptic()));
    public static final Supplier<LiquidBlock> ANTISEPTIC_BLOCK = BLOCKS.register("antiseptic", () -> new LiquidBlock(ANTISEPTIC.get(),
            BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).replaceable().noCollission().strength(100).pushReaction(PushReaction.DESTROY)
                    .noLootTable().liquid().sound(SoundType.EMPTY)));
    public static final Supplier<Item> ANTISEPTIC_BUCKET = ITEMS.register("antiseptic_bucket",
            () -> new BucketItem(ANTISEPTIC.get(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    private DefenceContent() {}

    private static BlockBehaviour.Properties machine() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.5F, 6).requiresCorrectToolForDrops().sound(SoundType.STONE);
    }

    private static BaseFlowingFluid.Properties antiseptic() {
        return new BaseFlowingFluid.Properties(ANTISEPTIC_TYPE, ANTISEPTIC, FLOWING_ANTISEPTIC).bucket(ANTISEPTIC_BUCKET).block(ANTISEPTIC_BLOCK);
    }

    private static SporeFilterBlockEntity newFilter(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        return new SporeFilterBlockEntity(SPORE_FILTER_BE.get(), pos, state);
    }

    private static SprayerBlockEntity newSprayer(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        return new SprayerBlockEntity(SPRAYER_BE.get(), pos, state);
    }

    private static Supplier<Item> item(String name, Supplier<? extends Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
                super.appendHoverText(stack, context, lines, flag);
                for (int i = 1; i <= 2; i++) {
                    lines.add(Component.translatable("tooltip.sporeaddon." + name + "." + i).withStyle(ChatFormatting.GRAY));
                }
            }
        });
    }

    /** Called from the mod's constructor. */
    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(DefenceContent::setup);
        modEventBus.addListener(DefenceContent::capabilities);
        modEventBus.addListener(DefenceContent::fillTab);
    }

    /** Adds this part's section to the server config. */
    public static void defineConfig(ModConfigSpec.Builder builder) { DefenceConfig.define(builder); }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // Item tooltips may ask before a world with its config is loaded
            BlockStressValues.IMPACTS.register(SPORE_FILTER.get(), () -> AddonConfig.SPEC.isLoaded()
                    ? DefenceConfig.FILTER_STRESS.get() : DefenceConfig.FILTER_STRESS.getDefault());
            MovementBehaviour.REGISTRY.register(SPRAYER.get(), new SprayerMovement());
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SPRAYER_BE.get(), SprayerBlockEntity::getFluidHandler);
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != AddonCreativeTabs.SPORE_ADDON_TAB.get()) return;
        event.accept(SPORE_FILTER_ITEM.get());
        event.accept(SPRAYER_ITEM.get());
        event.accept(SEISMIC_SENSOR_ITEM.get());
        event.accept(ANTISEPTIC_BUCKET.get());
    }
}
