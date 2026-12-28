package com.Harbinger.sporeaddon.backpack;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.p3pp3rf1y.sophisticatedcore.upgrades.IUpgradeCountLimitConfig;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeGroup;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeItemBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeType;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class SurgeryUpgradeItem extends UpgradeItemBase<SurgeryUpgradeWrapper> {
    private static final UpgradeType<SurgeryUpgradeWrapper> TYPE = new UpgradeType<>(SurgeryUpgradeWrapper::new);
    private static final IUpgradeCountLimitConfig ONE = new IUpgradeCountLimitConfig() {
        @Override
        public int getMaxUpgradesPerStorage(String storageType, @Nullable ResourceLocation upgrade) { return 1; }

        @Override
        public int getMaxUpgradesInGroupPerStorage(String storageType, UpgradeGroup group) { return Integer.MAX_VALUE; }
    };

    public SurgeryUpgradeItem() { super(ONE); }

    @Override
    public UpgradeType<SurgeryUpgradeWrapper> getType() { return TYPE; }

    @Override
    public List<UpgradeConflictDefinition> getUpgradeConflicts() { return List.of(); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.sporeaddon.surgery_upgrade").withStyle(ChatFormatting.GRAY));
    }
}
