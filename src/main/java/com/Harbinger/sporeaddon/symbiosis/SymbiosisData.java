package com.Harbinger.sporeaddon.symbiosis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/**
 * Everything the addon remembers about a player. Immutable: change it through {@link Symbiosis}, which also syncs it.
 *
 * @param overload     mutation overload in percent, 0 to 100
 * @param contactTicks how long a not yet infected player has been standing in biomass
 * @param dna          DNA collected per branch
 * @param mutations    level of every unlocked mutation
 */
public record SymbiosisData(boolean symbiote, float overload, int contactTicks,
                            Map<DnaBranch, Integer> dna, Map<String, Integer> mutations) {
    public static final float MAX_OVERLOAD = 100;
    public static final SymbiosisData NONE = new SymbiosisData(false, 0, 0, Map.of(), Map.of());

    public static final Codec<SymbiosisData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("symbiote", false).forGetter(SymbiosisData::symbiote),
            Codec.FLOAT.optionalFieldOf("overload", 0F).forGetter(SymbiosisData::overload),
            Codec.INT.optionalFieldOf("contact_ticks", 0).forGetter(SymbiosisData::contactTicks),
            Codec.unboundedMap(DnaBranch.CODEC, Codec.INT).optionalFieldOf("dna", Map.of()).forGetter(SymbiosisData::dna),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("mutations", Map.of()).forGetter(SymbiosisData::mutations)
    ).apply(instance, SymbiosisData::new));

    public SymbiosisData withSymbiote(boolean value) {
        return new SymbiosisData(value, value ? overload : 0, 0, dna, mutations);
    }

    public SymbiosisData withOverload(float value) {
        return new SymbiosisData(symbiote, Mth.clamp(value, 0, MAX_OVERLOAD), contactTicks, dna, mutations);
    }

    public SymbiosisData withContactTicks(int value) {
        return new SymbiosisData(symbiote, overload, Math.max(0, value), dna, mutations);
    }

    public int dna(DnaBranch branch) {
        return dna.getOrDefault(branch, 0);
    }

    /** Level of a mutation, 0 while it is locked. */
    public int mutationLevel(String id) {
        return mutations.getOrDefault(id, 0);
    }

    public SymbiosisData withDna(DnaBranch branch, int amount) {
        return new SymbiosisData(symbiote, overload, contactTicks, with(dna, branch, amount), mutations);
    }

    public SymbiosisData withMutation(String id, int level) {
        return new SymbiosisData(symbiote, overload, contactTicks, dna, with(mutations, id, level));
    }

    private static <K> Map<K, Integer> with(Map<K, Integer> map, K key, int value) {
        Map<K, Integer> copy = new HashMap<>(map);
        if (value > 0) copy.put(key, value);
        else copy.remove(key);
        return Map.copyOf(copy);
    }
}
