package com.Harbinger.sporeaddon.industry.living;

import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.simibubi.create.content.kinetics.simpleRelays.SimpleKineticBlockEntity;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** Biomass processing and machines that are alive. */
public final class LivingContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, SporeAddon.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, SporeAddon.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, SporeAddon.MODID);
    private static final ResourceKey<CreativeModeTab> TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, "sporeaddon_tab"));

    public static final Supplier<Block> SPINE_SHAFT = BLOCKS.register("spine_shaft", () -> new SpineShaftBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.SAND).strength(0.8F).sound(SoundType.BONE_BLOCK).noOcclusion().randomTicks()));
    public static final Supplier<Block> TENDON = BLOCKS.register("tendon", () -> new TendonBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_RED).strength(0.5F).sound(SoundType.SLIME_BLOCK).noOcclusion().randomTicks().pushReaction(PushReaction.BLOCK)));

    public static final Supplier<Item> SPINE_SHAFT_ITEM = item("spine_shaft", SPINE_SHAFT);
    public static final Supplier<Item> TENDON_ITEM = item("tendon", TENDON);
    /** What lies on the belt while DNA is put together. */
    public static final Supplier<Item> INCOMPLETE_DNA = ITEMS.register("incomplete_dna", () -> new SequencedAssemblyItem(new Item.Properties()));

    public static final Supplier<BlockEntityType<SimpleKineticBlockEntity>> SPINE_SHAFT_BE = BLOCK_ENTITIES.register("spine_shaft",
            () -> BlockEntityType.Builder.of((pos, state) -> new SimpleKineticBlockEntity(LivingContent.SPINE_SHAFT_BE.get(), pos, state), SPINE_SHAFT.get()).build(null));
    public static final Supplier<BlockEntityType<TendonBlockEntity>> TENDON_BE = BLOCK_ENTITIES.register("tendon",
            () -> BlockEntityType.Builder.of(TendonBlockEntity::new, TENDON.get()).build(null));

    private LivingContent() {}

    private static Supplier<Item> item(String id, Supplier<Block> block) {
        return ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
                lines.add(Component.translatable("tooltip.sporeaddon." + id).withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("tooltip.sporeaddon." + id + ".growth").withStyle(ChatFormatting.RED));
                lines.add(Component.translatable("tooltip.sporeaddon.living.control").withStyle(ChatFormatting.DARK_GRAY));
            }
        });
    }

    /** Called from the mod's constructor. */
    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener((RegisterCapabilitiesEvent event) ->
                event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TENDON_BE.get(), TendonBlockEntity::handler));
        modEventBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() != TAB) return;
            ItemStack before = new ItemStack(AddonItems.ORGANIC_STEEL.get());
            for (Supplier<Item> item : List.of(TENDON_ITEM, SPINE_SHAFT_ITEM)) {
                event.insertAfter(before, new ItemStack(item.get()), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            }
        });
    }

    /** Adds this part's section to the server config. */
    public static void defineConfig(ModConfigSpec.Builder builder) { LivingConfig.define(builder); }
}
