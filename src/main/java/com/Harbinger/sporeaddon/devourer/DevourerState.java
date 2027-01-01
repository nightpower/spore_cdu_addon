package com.Harbinger.sporeaddon.devourer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * Hunger and damage bonus of one player. Not kept after death. Immutable, change it through {@link Devourer#set}.
 *
 * @param hunger what is left of the bar, 1 is full
 * @param fury   collected damage bonus before the divine stage
 * @param clock  ticks this player has spent as a devourer. Stands still while they are offline, and the stacks with it
 * @param stacks bonuses of the divine stage, sorted by expiry
 * @param charge of the burst, 1 is full
 */
public record DevourerState(double hunger, double fury, long clock, List<Stack> stacks, double charge) {
    /** Mobs eaten within this time share one entry, so hundreds of them stay cheap. */
    static final int BUCKET = 200;

    public record Stack(long expires, double bonus) {
        static final Codec<Stack> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("expires").forGetter(Stack::expires),
                Codec.DOUBLE.fieldOf("bonus").forGetter(Stack::bonus)
        ).apply(instance, Stack::new));
    }

    public static final DevourerState NONE = new DevourerState(1, 0, 0, List.of(), 0);

    public static final Codec<DevourerState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("hunger", 1.0).forGetter(DevourerState::hunger),
            Codec.DOUBLE.optionalFieldOf("fury", 0.0).forGetter(DevourerState::fury),
            Codec.LONG.optionalFieldOf("clock", 0L).forGetter(DevourerState::clock),
            Stack.CODEC.listOf().optionalFieldOf("stacks", List.of()).forGetter(DevourerState::stacks),
            Codec.DOUBLE.optionalFieldOf("charge", 0.0).forGetter(DevourerState::charge)
    ).apply(instance, DevourerState::new));

    public DevourerState withHunger(double value) { return new DevourerState(Mth.clamp(value, 0, 1), fury, clock, stacks, charge); }

    public DevourerState withFury(double value) { return new DevourerState(hunger, Math.max(0, value), clock, stacks, charge); }

    public DevourerState withCharge(double value) { return new DevourerState(hunger, fury, clock, stacks, Mth.clamp(value, 0, 1)); }

    /** Lets time pass and drops the stacks that have run out. */
    public DevourerState advance(int ticks) {
        long now = clock + ticks;
        return new DevourerState(hunger, fury, now, stacks.stream().filter(stack -> stack.expires > now).toList(), charge);
    }

    public DevourerState withStack(double bonus, int duration) {
        // Rounded up, no bonus lasts shorter than promised
        long expires = Mth.positiveCeilDiv(Math.toIntExact(clock % BUCKET) + duration, BUCKET) * (long) BUCKET + clock / BUCKET * BUCKET;
        List<Stack> copy = new ArrayList<>(stacks);
        int last = copy.size() - 1;
        if (last >= 0 && copy.get(last).expires == expires) copy.set(last, new Stack(expires, copy.get(last).bonus + bonus));
        else copy.add(new Stack(expires, bonus));
        return new DevourerState(hunger, fury, clock, List.copyOf(copy), charge);
    }

    public double stackBonus() {
        double sum = 0;
        for (Stack stack : stacks) sum += stack.bonus;
        return sum;
    }

    /** Ticks until the next stack runs out, 0 without stacks. */
    public int nextExpiry() {
        long next = Long.MAX_VALUE;
        for (Stack stack : stacks) next = Math.min(next, stack.expires);
        return stacks.isEmpty() ? 0 : (int) Math.max(0, next - clock);
    }
}
