package com.Harbinger.sporeaddon;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisCommand;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisEvents;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisNetwork;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(SporeAddon.MODID)
public class SporeAddon {
    public static final String MODID = "sporeaddon";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SporeAddon(IEventBus modEventBus, ModContainer modContainer) {
        com.Harbinger.sporeaddon.protection.ProtectiveShapes.register();
        AddonBlocks.BLOCKS.register(modEventBus);
        AddonItems.ITEMS.register(modEventBus);
        AddonBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        AddonMenus.MENUS.register(modEventBus);
        AddonCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        AddonEntities.ENTITIES.register(modEventBus);
        AddonAttachments.ATTACHMENTS.register(modEventBus);
        com.Harbinger.sporeaddon.industry.defence.DefenceContent.register(modEventBus);
        com.Harbinger.sporeaddon.industry.reactor.ReactorContent.register(modEventBus);
        com.Harbinger.sporeaddon.industry.living.LivingContent.register(modEventBus);
        com.Harbinger.sporeaddon.antigen.AntigenContent.register(modEventBus);
        com.Harbinger.sporeaddon.disinfection.DisinfectionContent.register(modEventBus);
        if (com.Harbinger.sporeaddon.backpack.Backpacks.isInstalled()) com.Harbinger.sporeaddon.backpack.SurgeryUpgrade.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.SERVER, AddonConfig.SPEC);
        modEventBus.addListener(SymbiosisNetwork::register);

        modEventBus.addListener(this::registerCapabilities);
        modEventBus.addListener(this::registerAttributes);

        modEventBus.addListener(com.Harbinger.sporeaddon.mutation.MutationNetwork::register);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.mutation.MutationEvents.class);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.mutation.skill.SkillEvents.class);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.mutation.skill.Mandara.class);
        AddonParticles.PARTICLES.register(modEventBus);
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
            modContainer.registerConfig(ModConfig.Type.CLIENT, com.Harbinger.sporeaddon.client.mutation.MutationClientConfig.SPEC);
            com.Harbinger.sporeaddon.client.AddonSettingsScreen.register(modContainer);
        }

        NeoForge.EVENT_BUS.register(AddonEvents.class);
        NeoForge.EVENT_BUS.register(InfectionDelay.class);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.protection.Protection.class);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.unknown.UnknownVictims.class);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.industry.MachineInfection.class);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.industry.FactoryNoise.class);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.industry.InfectedCargo.class);
        NeoForge.EVENT_BUS.register(SymbiosisEvents.class);
        NeoForge.EVENT_BUS.addListener(SymbiosisCommand::register);

        com.Harbinger.sporeaddon.control.LossOfControl.register(modEventBus);
        com.Harbinger.sporeaddon.devourer.Infection.register(modEventBus);
        NeoForge.EVENT_BUS.register(com.Harbinger.sporeaddon.devourer.Starvation.class);
    }

    private void registerAttributes(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(AddonEntities.CDU_DECOY.get(), CDUDecoyEntity.createAttributes().build());
        event.put(AddonEntities.ALPHA_DOPPELGANGER.get(), com.Harbinger.sporeaddon.control.AlphaDoppelganger.createAttributes().build());
        event.put(AddonEntities.DEVOURED_HOST.get(), com.Harbinger.sporeaddon.devourer.DevouredHost.createAttributes().build());
        event.put(AddonEntities.SUPER_NEST_HEART.get(), com.Harbinger.sporeaddon.control.SuperNestHeart.createAttributes().build());
        event.put(AddonEntities.UNKNOWN_CREATURE.get(), com.Harbinger.sporeaddon.unknown.UnknownCreature.createAttributes().build());
        event.put(AddonEntities.FLESH_CHUNK.get(), com.Harbinger.sporeaddon.unknown.FleshChunk.createAttributes().build());
        event.put(AddonEntities.FLESH_WORM.get(), com.Harbinger.sporeaddon.unknown.FleshWorm.createAttributes().build());
        event.put(AddonEntities.WORM_BOSS.get(), com.Harbinger.sporeaddon.unknown.WormBoss.createAttributes().build());
        event.put(AddonEntities.OFFSPRING.get(), com.Harbinger.sporeaddon.mutation.skill.OffspringEntity.createAttributes().build());
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                AddonBlockEntities.MODULAR_CDU_BE.get(),
                (be, side) -> be.getEnergyStorage()
        );
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                AddonBlockEntities.SPORE_RADAR_BE.get(),
                (be, side) -> be.getEnergyStorage()
        );
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                AddonBlockEntities.MODULAR_CDU_BE.get(),
                (be, side) -> be.getFluidHandler()
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                AddonBlockEntities.MODULAR_CDU_BE.get(),
                (be, side) -> be.getItemHandler()
        );
        event.registerBlockEntity(
                Capabilities.EnergyStorage.BLOCK,
                AddonBlockEntities.DNA_EXTRACTOR_BE.get(),
                (be, side) -> be.getEnergyStorage()
        );
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                AddonBlockEntities.DNA_EXTRACTOR_BE.get(),
                (be, side) -> be.getAutomationHandler()
        );
        event.registerItem(
                Capabilities.EnergyStorage.ITEM,
                (stack, ctx) -> new net.neoforged.neoforge.energy.IEnergyStorage() {
                    @Override
                    public int receiveEnergy(int maxReceive, boolean simulate) {
                        int currentEnergy = BlasterCleanerItem.getEnergy(stack);
                        int energyReceived = Math.min(BlasterCleanerItem.MAX_ENERGY - currentEnergy, maxReceive);
                        if (!simulate) {
                            BlasterCleanerItem.setEnergy(stack, currentEnergy + energyReceived);
                        }
                        return energyReceived;
                    }
                    @Override
                    public int extractEnergy(int maxExtract, boolean simulate) {
                        int currentEnergy = BlasterCleanerItem.getEnergy(stack);
                        int energyExtracted = Math.min(currentEnergy, maxExtract);
                        if (!simulate) {
                            BlasterCleanerItem.setEnergy(stack, currentEnergy - energyExtracted);
                        }
                        return energyExtracted;
                    }
                    @Override
                    public int getEnergyStored() { return BlasterCleanerItem.getEnergy(stack); }
                    @Override
                    public int getMaxEnergyStored() { return BlasterCleanerItem.MAX_ENERGY; }
                    @Override
                    public boolean canExtract() { return true; }
                    @Override
                    public boolean canReceive() { return true; }
                },
                AddonItems.BLASTER_CLEANER.get()
        );
    }
}
