package com.Harbinger.sporeaddon.mutation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a player is doing with their mutations. Levels and DNA are in
 * {@link com.Harbinger.sporeaddon.symbiosis.SymbiosisData}. Immutable, change it through {@link Mutations#setState}.
 *
 * @param cleaver      the arm is turned into a cleaver
 * @param disabled     ids of mutations the player switched off
 * @param enchantments what the cleaver has absorbed, by enchantment id
 * @param readyAt      game time when a cooldown or a timed effect ends
 * @param choices      absorbed mobs whose DNA branch the player may still pick
 * @param memories     abilities the flesh remembers, the newest last
 */
public record MutationState(boolean cleaver, Set<String> disabled, Map<String, Integer> enchantments,
                            Map<String, Long> readyAt, int choices, List<String> memories) {
    public static final MutationState NONE = new MutationState(false, Set.of(), Map.of(), Map.of(), 0, List.of());

    public static final Codec<MutationState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("cleaver", false).forGetter(MutationState::cleaver),
            Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, List::copyOf).optionalFieldOf("disabled", Set.of()).forGetter(MutationState::disabled),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("enchantments", Map.of()).forGetter(MutationState::enchantments),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ready_at", Map.of()).forGetter(MutationState::readyAt),
            Codec.INT.optionalFieldOf("choices", 0).forGetter(MutationState::choices),
            Codec.STRING.listOf().optionalFieldOf("memories", List.of()).forGetter(MutationState::memories)
    ).apply(instance, MutationState::new));

    public MutationState withCleaver(boolean value) {
        return new MutationState(value, disabled, enchantments, readyAt, choices, memories);
    }

    public MutationState withDisabled(String id, boolean value) {
        Set<String> copy = new HashSet<>(disabled);
        if (value) copy.add(id);
        else copy.remove(id);
        return new MutationState(cleaver, Set.copyOf(copy), enchantments, readyAt, choices, memories);
    }

    public MutationState withEnchantments(Map<String, Integer> value) {
        return new MutationState(cleaver, disabled, Map.copyOf(value), readyAt, choices, memories);
    }

    public MutationState withReadyAt(String id, long time) {
        Map<String, Long> copy = new HashMap<>(readyAt);
        copy.put(id, time);
        return new MutationState(cleaver, disabled, enchantments, Map.copyOf(copy), choices, memories);
    }

    public MutationState withChoices(int value) {
        return new MutationState(cleaver, disabled, enchantments, readyAt, Math.max(0, value), memories);
    }

    public MutationState withMemories(List<String> value) {
        return new MutationState(cleaver, disabled, enchantments, readyAt, choices, List.copyOf(value));
    }

    /** Ticks until the given cooldown or effect ends. */
    public long remaining(String id, long gameTime) {
        return Math.max(0, readyAt.getOrDefault(id, 0L) - gameTime);
    }
}
