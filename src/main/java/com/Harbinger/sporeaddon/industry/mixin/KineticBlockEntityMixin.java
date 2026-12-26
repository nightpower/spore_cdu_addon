package com.Harbinger.sporeaddon.industry.mixin;

import com.Harbinger.sporeaddon.industry.MachineInfection;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Lets flesh on a machine count as stress and shows it through goggles. */
@Mixin(KineticBlockEntity.class)
public abstract class KineticBlockEntityMixin {
    @Shadow
    protected float lastStressApplied;

    // Also remembered as the last stress, which Create subtracts when the machine is loaded again
    @Inject(method = "calculateStressApplied", at = @At("RETURN"), cancellable = true)
    private void sporeaddon$addFlesh(CallbackInfoReturnable<Float> cir) {
        float extra = MachineInfection.extraStress((BlockEntity) (Object) this);
        if (extra == 0) return;
        lastStressApplied += extra;
        cir.setReturnValue(cir.getReturnValue() + extra);
    }

    @Inject(method = "addToGoggleTooltip", at = @At("RETURN"), cancellable = true)
    private void sporeaddon$showFlesh(List<Component> tooltip, boolean sneaking, CallbackInfoReturnable<Boolean> cir) {
        int amount = MachineInfection.overgrowth((BlockEntity) (Object) this);
        if (amount == 0) return;
        String key = amount >= MachineInfection.JAMMED ? "tooltip.sporeaddon.overgrowth.jammed" : "tooltip.sporeaddon.overgrowth";
        tooltip.add(Component.literal("    ").append(Component.translatable(key, amount).withStyle(ChatFormatting.RED)));
        tooltip.add(Component.literal("    ").append(Component.translatable("tooltip.sporeaddon.overgrowth.clean").withStyle(ChatFormatting.DARK_GRAY)));
        cir.setReturnValue(true);
    }
}
