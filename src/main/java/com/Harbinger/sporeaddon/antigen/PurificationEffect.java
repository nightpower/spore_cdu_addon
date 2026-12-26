package com.Harbinger.sporeaddon.antigen;

import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.protection.Protective;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/** Cures the living of the infection and keeps it away, burns what belongs to it. */
public class PurificationEffect extends MobEffect {
    /** Not a constant: Spore's effects are looked up when they are needed. */
    static List<Holder<MobEffect>> cured() { return List.of(Seffects.MYCELIUM, Seffects.MADNESS, Seffects.BILED); }

    public PurificationEffect() { super(MobEffectCategory.BENEFICIAL, 0xE86A4E); }

    static void cure(LivingEntity entity) { cured().forEach(entity::removeEffect); }

    /** For the sprayer: burns Spore mobs, cures everything else. */
    public static boolean treat(ServerLevel level, LivingEntity entity) {
        if (SporeMobs.isSpore(entity)) {
            Protective.purify(level, entity);
            return true;
        }
        boolean ill = cured().stream().anyMatch(entity::hasEffect);
        cure(entity);
        return ill;
    }

    @Override
    public void onEffectStarted(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide && !SporeMobs.isSpore(entity)) cure(entity);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) { return duration % (amplifier > 0 ? 10 : 20) == 0; }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel level && SporeMobs.isSpore(entity)) Protective.purify(level, entity);
        return true;
    }
}
