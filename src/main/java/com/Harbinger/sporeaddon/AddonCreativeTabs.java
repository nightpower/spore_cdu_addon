package com.Harbinger.sporeaddon;

import com.Harbinger.sporeaddon.protection.ProtectiveShapes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class AddonCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SporeAddon.MODID);

    public static final Supplier<CreativeModeTab> SPORE_ADDON_TAB = CREATIVE_MODE_TABS.register("sporeaddon_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.sporeaddon_tab"))
                    .icon(() -> new ItemStack(AddonItems.MODULAR_CDU.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(AddonItems.MODULAR_CDU.get());
                        output.accept(AddonItems.STERILE_BLOCK.get());
                        output.accept(AddonItems.REINFORCED_STERILE_BLOCK.get());
                        output.accept(AddonItems.PURIFYING_BLOCK.get());
                        ProtectiveShapes.all().forEach(shapes -> shapes.blocks().forEach(block -> output.accept(block.get())));
                        output.accept(AddonItems.BLASTER_CLEANER.get());
                        output.accept(AddonItems.REINFORCED_COMPOUND_PLATE.get());
                        output.accept(AddonItems.RADIUS_MODIFIER.get());
                        output.accept(AddonItems.SPEED_MODIFIER.get());
                        output.accept(AddonItems.EFFICIENCY_MODIFIER.get());
                        output.accept(AddonItems.FIRE_DAMAGE_MODIFIER.get());
                        output.accept(AddonItems.SUFFOCATION_DAMAGE_MODIFIER.get());
                        output.accept(AddonItems.FROST_DAMAGE_MODIFIER.get());
                        output.accept(AddonItems.DESTRUCTION_DAMAGE_MODIFIER.get());
                        output.accept(AddonItems.IMMUNITY_MODIFIER.get());
                        output.accept(AddonItems.SPORE_RADAR.get());
                        output.accept(AddonItems.FREEZING_MACHINE_GUN_ROUND.get());
                        output.accept(AddonItems.SPORE_SYRINGE.get());
                        output.accept(AddonItems.DISINFECTOR.get());
                        output.accept(AddonItems.DNA_EXTRACTOR.get());
                        output.accept(AddonItems.NETHER_CATALYST.get());
                        output.accept(AddonItems.RESONANCE_MODULE.get());
                        output.accept(AddonItems.ENERGY_OPTIMIZER.get());
                        output.accept(AddonItems.PREDATOR_DNA.get());
                        output.accept(AddonItems.CARAPACE_DNA.get());
                        output.accept(AddonItems.MOBILITY_DNA.get());
                        output.accept(AddonItems.PERCEPTION_DNA.get());
                        output.accept(AddonItems.BIO_SLAG.get());
                        output.accept(AddonItems.ORGANIC_STEEL.get());
                        output.accept(AddonItems.MUTAGEN_CATALYST.get());
                        output.accept(AddonItems.HUNGER_SEED.get());
                        output.accept(AddonItems.DEVOURER_STRAIN.get());
                        output.accept(AddonItems.UNKNOWN_CREATURE_SPAWN_EGG.get());
                        output.accept(AddonItems.FLESH_CHUNK_SPAWN_EGG.get());
                        output.accept(AddonItems.FLESH_WORM_SPAWN_EGG.get());
                        output.accept(AddonItems.WORM_BOSS_SPAWN_EGG.get());
                    }).build());
}
