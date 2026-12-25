package com.Harbinger.sporeaddon.symbiosis;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** The five branches of the mutation tree, each paid for with its own DNA. */
public enum DnaBranch implements StringRepresentable {
    PREDATOR("predator"),
    CARAPACE("carapace"),
    MOBILITY("mobility"),
    PERCEPTION("perception"),
    ABSORPTION("absorption");

    public static final Codec<DnaBranch> CODEC = StringRepresentable.fromEnum(DnaBranch::values);

    private final String name;

    DnaBranch(String name) { this.name = name; }

    @Override
    public String getSerializedName() { return name; }
}
