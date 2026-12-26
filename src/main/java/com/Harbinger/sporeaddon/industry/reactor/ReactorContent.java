package com.Harbinger.sporeaddon.industry.reactor;

import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Bioreactor and flesh engine. */
public final class ReactorContent {
    /** What the bioreactor digests: spore:biomass counts 100, its blocks 400, the rest 50. */
    public static final TagKey<Item> REACTOR_FOOD = tag("bioreactor_food");
    public static final TagKey<Item> ENGINE_FOOD = tag("flesh_engine_food");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SporeAddon.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SporeAddon.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SporeAddon.MODID);

    public static final DeferredBlock<BioreactorBlock> BIOREACTOR = BLOCKS.register("bioreactor",
            () -> new BioreactorBlock(BlockBehaviour.Properties.of().strength(4, 6).requiresCorrectToolForDrops().noOcclusion().sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(BioreactorBlock.ACTIVE) ? 6 : 0)));
    public static final DeferredBlock<FleshEngineBlock> FLESH_ENGINE = BLOCKS.register("flesh_engine",
            () -> new FleshEngineBlock(BlockBehaviour.Properties.of().strength(2.5F, 4).noOcclusion().sound(SoundType.SLIME_BLOCK)
                    .lightLevel(state -> state.getValue(FleshEngineBlock.MOOD) == FleshEngineBlock.Mood.FED ? 5 : 0)));

    public static final DeferredItem<Item> BIOREACTOR_ITEM = ITEMS.register("bioreactor", () -> new DescribedItem(BIOREACTOR.get()));
    public static final DeferredItem<Item> FLESH_ENGINE_ITEM = ITEMS.register("flesh_engine", () -> new DescribedItem(FLESH_ENGINE.get()));
    /** Burns in furnaces and blaze burners, see the data map neoforge:furnace_fuels. */
    public static final DeferredItem<Item> BIO_FUEL = ITEMS.registerSimpleItem("bio_fuel");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BioreactorBlockEntity>> BIOREACTOR_BE = BLOCK_ENTITIES.register("bioreactor",
            () -> BlockEntityType.Builder.of(BioreactorBlockEntity::new, BIOREACTOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FleshEngineBlockEntity>> FLESH_ENGINE_BE = BLOCK_ENTITIES.register("flesh_engine",
            () -> BlockEntityType.Builder.of(FleshEngineBlockEntity::new, FLESH_ENGINE.get()).build(null));

    private ReactorContent() {}

    /** Called from the mod's constructor. */
    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(ReactorContent::registerCapabilities);
        modEventBus.addListener(ReactorContent::fillTab);
    }

    /** Adds this part's section to the server config. */
    public static void defineConfig(ModConfigSpec.Builder builder) { ReactorConfig.define(builder); }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BIOREACTOR_BE.get(), (reactor, side) -> reactor.items());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FLESH_ENGINE_BE.get(), (engine, side) -> engine.items());
    }

    private static void fillTab(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().equals(ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("sporeaddon_tab")))) return;
        event.accept(BIOREACTOR_ITEM.get());
        event.accept(FLESH_ENGINE_ITEM.get());
        event.accept(BIO_FUEL.get());
    }

    private static TagKey<Item> tag(String path) { return ItemTags.create(id(path)); }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, path); }

    /** A block whose item tells what it does (gray) and what is dangerous about it (red). */
    private static final class DescribedItem extends BlockItem {
        private DescribedItem(net.minecraft.world.level.block.Block block) { super(block, new Item.Properties()); }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(getDescriptionId() + ".danger").withStyle(ChatFormatting.RED));
        }
    }
}
