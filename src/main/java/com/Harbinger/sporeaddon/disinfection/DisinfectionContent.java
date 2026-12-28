package com.Harbinger.sporeaddon.disinfection;

import com.Harbinger.sporeaddon.AddonCreativeTabs;
import com.Harbinger.sporeaddon.SporeAddon;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** The block that does the work of the disinfector over and over, as long as it has supplies. */
public final class DisinfectionContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, SporeAddon.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, SporeAddon.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, SporeAddon.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(BuiltInRegistries.MENU, SporeAddon.MODID);

    public static final Supplier<Block> STATION = BLOCKS.register("disinfection_station",
            () -> new DisinfectionStationBlock(BlockBehaviour.Properties.of().strength(4, 9).noOcclusion().sound(SoundType.NETHERITE_BLOCK).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(DisinfectionStationBlock.LIT) ? 7 : 0)));
    public static final Supplier<Item> STATION_ITEM = ITEMS.register("disinfection_station",
            () -> new BlockItem(STATION.get(), new Item.Properties()));
    public static final Supplier<BlockEntityType<DisinfectionStationBlockEntity>> STATION_BE = BLOCK_ENTITIES.register("disinfection_station",
            () -> BlockEntityType.Builder.of(DisinfectionStationBlockEntity::new, STATION.get()).build(null));
    public static final Supplier<MenuType<DisinfectionStationMenu>> STATION_MENU = MENUS.register("disinfection_station",
            () -> IMenuTypeExtension.create(DisinfectionStationMenu::new));

    private static ModConfigSpec.IntValue CHARGES;

    private DisinfectionContent() {}

    public static int treatmentsPerSet() { return CHARGES.get(); }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        MENUS.register(modEventBus);
        modEventBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTab() == AddonCreativeTabs.SPORE_ADDON_TAB.get()) event.accept(STATION_ITEM.get());
        });
        modEventBus.addListener((RegisterCapabilitiesEvent event) -> event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK, STATION_BE.get(), (station, side) -> station.getSupplies()));
    }

    public static void defineConfig(ModConfigSpec.Builder builder) {
        builder.push("disinfection_station");
        CHARGES = builder.comment("Treatments from one golden apple, one symbiotic reagent and one ice canister",
                "How much one treatment removes is overload.disinfectorPower").defineInRange("treatmentsPerSet", 4, 1, 64);
        builder.pop();
    }
}
