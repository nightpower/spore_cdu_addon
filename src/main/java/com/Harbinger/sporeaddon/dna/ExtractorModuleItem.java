package com.Harbinger.sporeaddon.dna;

import com.Harbinger.sporeaddon.AddonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** A module for the DNA extractor. Each type has its own slot, whose size is the limit of that module. */
public class ExtractorModuleItem extends Item {
    public enum Type {
        NETHER_CATALYST, RESONANCE, ENERGY_OPTIMIZER;

        public int limit() {
            return switch (this) {
                case NETHER_CATALYST -> AddonConfig.CATALYST_LIMIT.get();
                case RESONANCE -> AddonConfig.RESONANCE_LIMIT.get();
                case ENERGY_OPTIMIZER -> AddonConfig.OPTIMIZER_LIMIT.get();
            };
        }
    }

    public final Type type;

    public ExtractorModuleItem(Properties properties, Type type) {
        super(properties);
        this.type = type;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (!AddonConfig.SPEC.isLoaded()) return; // no world, so no server config yet
        tooltip.add(switch (type) {
            case NETHER_CATALYST -> chance(AddonConfig.CATALYST_BONUS.get());
            case RESONANCE -> chance(AddonConfig.RESONANCE_BONUS.get());
            case ENERGY_OPTIMIZER -> Component.translatable("tooltip.sporeaddon.energy_optimizer.desc",
                    DnaExtractorBlockEntity.formatPercent(AddonConfig.OPTIMIZER_ENERGY_SAVING.get()),
                    DnaExtractorBlockEntity.formatPercent(AddonConfig.OPTIMIZER_TIME_PENALTY.get())).withStyle(ChatFormatting.AQUA);
        });
        tooltip.add(Component.translatable("tooltip.sporeaddon.extractor_module.limit", type.limit()).withStyle(ChatFormatting.GRAY));
    }

    private static Component chance(double percent) {
        return Component.translatable("tooltip.sporeaddon.extractor_module.chance",
                DnaExtractorBlockEntity.formatPercent(percent)).withStyle(ChatFormatting.GREEN);
    }
}
