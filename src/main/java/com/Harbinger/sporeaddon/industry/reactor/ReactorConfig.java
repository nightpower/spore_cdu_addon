package com.Harbinger.sporeaddon.industry.reactor;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Numbers of the bioreactor and the flesh engine, part of the server config. */
public final class ReactorConfig {
    public static IntValue REACTOR_SPEED, REACTOR_STRESS_PER_TANK, REACTOR_MAX_TANKS, REACTOR_MASS_PER_TANK, REACTOR_DIGESTION, REACTOR_FUEL_MASS,
            REACTOR_WARNING, ENGINE_SPEED, ENGINE_STRESS, ENGINE_STOMACH, ENGINE_SECONDS_PER_MEAL, ENGINE_CALL_RADIUS, ENGINE_STARVE_SECONDS;
    public static BooleanValue REACTOR_NEST, ENGINE_WORM;

    private ReactorConfig() {}

    static void define(ModConfigSpec.Builder builder) {
        builder.push("create_reactor");
        REACTOR_SPEED = builder.comment("Speed of a working bioreactor in RPM").defineInRange("bioreactorSpeed", 32, 1, 256);
        REACTOR_STRESS_PER_TANK = builder.comment("Stress units it gives for every block of the fluid tank on it. A water wheel gives 256, a full steam engine 16384")
                .defineInRange("bioreactorStressPerTankBlock", 512, 1, 100000);
        REACTOR_MAX_TANKS = builder.comment("Tank blocks beyond this give no more stress").defineInRange("bioreactorMaxTankBlocks", 64, 1, 1000);
        REACTOR_MASS_PER_TANK = builder.comment("Mass that every tank block can hold before the reactor bursts. One biomass is 100")
                .defineInRange("bioreactorMassPerTankBlock", 800, 100, 100000);
        REACTOR_DIGESTION = builder.comment("Mass and millibuckets of bile digested per second with one tank block. Grows with the square root of the tank's size")
                .defineInRange("bioreactorDigestion", 4, 1, 1000);
        REACTOR_FUEL_MASS = builder.comment("Mass for one piece of bio fuel").defineInRange("bioFuelMass", 400, 1, 100000);
        REACTOR_WARNING = builder.comment("Seconds between the first warning and the burst of an overfed bioreactor").defineInRange("bioreactorWarningSeconds", 8, 1, 600);
        REACTOR_NEST = builder.comment("Whether a nest grows beside a bioreactor that burst").define("bioreactorNest", true);

        ENGINE_SPEED = builder.comment("Speed of a fed flesh engine in RPM. A hungry one is half as fast").defineInRange("fleshEngineSpeed", 16, 2, 256);
        ENGINE_STRESS = builder.comment("Stress units of a fed flesh engine").defineInRange("fleshEngineStress", 512, 1, 100000);
        ENGINE_STOMACH = builder.comment("For how many seconds a full flesh engine is fed").defineInRange("fleshEngineStomachSeconds", 1800, 60, 100000);
        ENGINE_SECONDS_PER_MEAL = builder.comment("How long one piece of meat or biomass lasts").defineInRange("fleshEngineSecondsPerMeal", 90, 1, 100000);
        ENGINE_CALL_RADIUS = builder.comment("How far a hungry flesh engine calls infected").defineInRange("fleshEngineCallRadius", 48, 0, 128);
        ENGINE_STARVE_SECONDS = builder.comment("How long it stays hungry before it falls asleep").defineInRange("fleshEngineStarveSeconds", 600, 1, 100000);
        ENGINE_WORM = builder.comment("Whether a worm crawls out of a flesh engine that starved").define("fleshEngineWorm", true);
        builder.pop();
    }
}
