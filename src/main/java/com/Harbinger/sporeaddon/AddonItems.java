package com.Harbinger.sporeaddon;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class AddonItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, SporeAddon.MODID);

    public static final Supplier<Item> MODULAR_CDU = ITEMS.register("modular_cdu",
            () -> new com.Harbinger.sporeaddon.client.item.ModularCDUItem(new Item.Properties()));

    public static final Supplier<Item> RADIUS_MODIFIER = ITEMS.register("radius_modifier",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.radius_modifier.desc").withStyle(net.minecraft.ChatFormatting.GREEN));
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.module.cost").withStyle(net.minecraft.ChatFormatting.RED));
                }
            });

    public static final Supplier<Item> SPEED_MODIFIER = ITEMS.register("speed_modifier",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.speed_modifier.desc").withStyle(net.minecraft.ChatFormatting.YELLOW));
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.module.cost").withStyle(net.minecraft.ChatFormatting.RED));
                }
            });

    public static final Supplier<Item> EFFICIENCY_MODIFIER = ITEMS.register("efficiency_modifier",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.efficiency_modifier.desc").withStyle(net.minecraft.ChatFormatting.AQUA));
                }
            });

    public static final Supplier<Item> FIRE_DAMAGE_MODIFIER = ITEMS.register("fire_damage_modifier",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.fire_damage_modifier.desc").withStyle(net.minecraft.ChatFormatting.GOLD));
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.module.cost").withStyle(net.minecraft.ChatFormatting.RED));
                }
            });

    public static final Supplier<Item> SUFFOCATION_DAMAGE_MODIFIER = ITEMS.register("suffocation_damage_modifier",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.suffocation_damage_modifier.desc").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.module.cost").withStyle(net.minecraft.ChatFormatting.RED));
                }
            });

    public static final Supplier<Item> FROST_DAMAGE_MODIFIER = ITEMS.register("frost_damage_modifier",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.frost_damage_modifier.desc").withStyle(net.minecraft.ChatFormatting.BLUE));
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.module.cost").withStyle(net.minecraft.ChatFormatting.RED));
                }
            });

    public static final Supplier<Item> DESTRUCTION_DAMAGE_MODIFIER = ITEMS.register("destruction_damage_modifier",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.destruction_damage_modifier.desc").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.module.cost").withStyle(net.minecraft.ChatFormatting.RED));
                }
            });

    public static final Supplier<Item> IMMUNITY_MODIFIER = ITEMS.register("immunity_modifier",
            () -> new Item(new Item.Properties().stacksTo(64)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.immunity_modifier.desc").withStyle(net.minecraft.ChatFormatting.DARK_GREEN));
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.immunity.cost").withStyle(net.minecraft.ChatFormatting.RED));
                }
            });

    public static final Supplier<Item> REINFORCED_COMPOUND_PLATE = ITEMS.register("reinforced_compound_plate",
            () -> new Item(new Item.Properties().stacksTo(64)));

    public static final Supplier<Item> BLASTER_CLEANER = ITEMS.register("blaster_cleaner",
            () -> new BlasterCleanerItem(new Item.Properties().stacksTo(1)));

    public static final Supplier<Item> SPORE_RADAR = ITEMS.register("spore_radar",
            () -> new com.Harbinger.sporeaddon.client.item.SporeRadarItem(new Item.Properties()));

    public static final Supplier<Item> FREEZING_MACHINE_GUN_ROUND = ITEMS.register("freezing_machine_gun_round",
            () -> new FreezingMachineGunRoundItem(new Item.Properties().stacksTo(64)));

    public static final Supplier<Item> SPORE_SYRINGE = ITEMS.register("spore_syringe",
            () -> new com.Harbinger.sporeaddon.symbiosis.SporeSyringeItem(new Item.Properties().stacksTo(16)));

    public static final Supplier<Item> DISINFECTOR = ITEMS.register("disinfector",
            () -> new com.Harbinger.sporeaddon.symbiosis.DisinfectorItem(new Item.Properties().stacksTo(16)));

    /** Stands for the mutated arm in weapon checks, never obtainable. */
    public static final Supplier<Item> CLEAVER_ARM = ITEMS.register("cleaver_arm",
            () -> new com.Harbinger.sporeaddon.mutation.Cleaver.ArmItem(new Item.Properties().stacksTo(1)));
    public static final Supplier<Item> DNA_EXTRACTOR = ITEMS.register("dna_extractor",
            () -> new BlockItem(AddonBlocks.DNA_EXTRACTOR.get(), new Item.Properties()));

    public static final Supplier<Item> STERILE_BLOCK = ITEMS.register("sterile_block",
            () -> new BlockItem(AddonBlocks.STERILE_BLOCK.get(), new Item.Properties()));

    public static final Supplier<Item> REINFORCED_STERILE_BLOCK = ITEMS.register("reinforced_sterile_block",
            () -> new BlockItem(AddonBlocks.REINFORCED_STERILE_BLOCK.get(), new Item.Properties()));

    public static final Supplier<Item> PURIFYING_BLOCK = ITEMS.register("purifying_block",
            () -> new BlockItem(AddonBlocks.PURIFYING_BLOCK.get(), new Item.Properties().fireResistant()));

    /** Steel grown with biomass, made on Create's machines. Most machines of the infection era need it. */
    public static final Supplier<Item> ORGANIC_STEEL = ITEMS.register("organic_steel", () -> new Item(new Item.Properties()));

    public static final Supplier<Item> PREDATOR_DNA = ITEMS.register("predator_dna",
            () -> new com.Harbinger.sporeaddon.dna.DnaItem(new Item.Properties(), com.Harbinger.sporeaddon.symbiosis.DnaBranch.PREDATOR));

    public static final Supplier<Item> CARAPACE_DNA = ITEMS.register("carapace_dna",
            () -> new com.Harbinger.sporeaddon.dna.DnaItem(new Item.Properties(), com.Harbinger.sporeaddon.symbiosis.DnaBranch.CARAPACE));

    public static final Supplier<Item> MOBILITY_DNA = ITEMS.register("mobility_dna",
            () -> new com.Harbinger.sporeaddon.dna.DnaItem(new Item.Properties(), com.Harbinger.sporeaddon.symbiosis.DnaBranch.MOBILITY));

    public static final Supplier<Item> PERCEPTION_DNA = ITEMS.register("perception_dna",
            () -> new com.Harbinger.sporeaddon.dna.DnaItem(new Item.Properties(), com.Harbinger.sporeaddon.symbiosis.DnaBranch.PERCEPTION));

    public static final Supplier<Item> BIO_SLAG = ITEMS.register("bio_slag", () -> new Item(new Item.Properties()));

    public static final Supplier<Item> NETHER_CATALYST = ITEMS.register("nether_catalyst",
            () -> new com.Harbinger.sporeaddon.dna.ExtractorModuleItem(new Item.Properties(), com.Harbinger.sporeaddon.dna.ExtractorModuleItem.Type.NETHER_CATALYST));

    public static final Supplier<Item> RESONANCE_MODULE = ITEMS.register("resonance_module",
            () -> new com.Harbinger.sporeaddon.dna.ExtractorModuleItem(new Item.Properties(), com.Harbinger.sporeaddon.dna.ExtractorModuleItem.Type.RESONANCE));

    public static final Supplier<Item> ENERGY_OPTIMIZER = ITEMS.register("energy_optimizer",
            () -> new com.Harbinger.sporeaddon.dna.ExtractorModuleItem(new Item.Properties(), com.Harbinger.sporeaddon.dna.ExtractorModuleItem.Type.ENERGY_OPTIMIZER));
    public static final Supplier<Item> HUNGER_SEED = ITEMS.register("hunger_seed",
            () -> new com.Harbinger.sporeaddon.devourer.HungerSeedItem(new Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    public static final Supplier<Item> DEVOURER_STRAIN = ITEMS.register("devourer_strain",
            () -> new Item(new Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.RARE)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.devourer_strain").withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    public static final Supplier<Item> MUTAGEN_CATALYST = ITEMS.register("mutagen_catalyst",
            () -> new Item(new Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack stack, Item.TooltipContext context, java.util.List<net.minecraft.network.chat.Component> tooltipComponents, net.minecraft.world.item.TooltipFlag tooltipFlag) {
                    tooltipComponents.add(net.minecraft.network.chat.Component.translatable("tooltip.sporeaddon.mutagen_catalyst.desc").withStyle(net.minecraft.ChatFormatting.GOLD));
                }
            });

    public static final Supplier<Item> UNKNOWN_CREATURE_SPAWN_EGG = ITEMS.register("unknown_creature_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(AddonEntities.UNKNOWN_CREATURE, 0x7A2E28, 0xD9B9A0, new Item.Properties()));

    public static final Supplier<Item> FLESH_CHUNK_SPAWN_EGG = ITEMS.register("flesh_chunk_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(AddonEntities.FLESH_CHUNK, 0x5A1C1A, 0xB5483C, new Item.Properties()));

    public static final Supplier<Item> FLESH_WORM_SPAWN_EGG = ITEMS.register("flesh_worm_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(AddonEntities.FLESH_WORM, 0xC79F88, 0x7A211C, new Item.Properties()));

    public static final Supplier<Item> WORM_BOSS_SPAWN_EGG = ITEMS.register("worm_boss_spawn_egg",
            () -> new net.neoforged.neoforge.common.DeferredSpawnEggItem(AddonEntities.WORM_BOSS, 0x2A2020, 0xA32A20, new Item.Properties()));
}
