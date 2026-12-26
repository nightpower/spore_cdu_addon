package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.ModularCDUBlock;
import com.Harbinger.sporeaddon.ModularCDUBlockEntity;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.compat.CreateRadarCompat;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.Harbinger.sporeaddon.util.IntDataSlots;
import com.Harbinger.sporeaddon.util.SnowBurst;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class AddonGameTests {
    private static final String EMPTY = "gametest_empty";

    private static void floor(GameTestHelper helper, net.minecraft.world.level.block.Block block) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, block);
    }

    private static Infected infected(GameTestHelper helper, String name, String origin, BlockPos pos) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", name));
        Infected mob = (Infected) helper.spawnWithNoFreeWill((EntityType<? extends Mob>) type, pos);
        mob.setOrigin(origin);
        return mob;
    }

    /** Without its advancement a recipe never shows up in the recipe book. */
    @GameTest(template = EMPTY)
    public static void craftingRecipesUnlockInTheBook(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var unlocked = new java.util.HashSet<ResourceLocation>();
        server.getAdvancements().getAllAdvancements().forEach(advancement -> unlocked.addAll(advancement.value().rewards().recipes()));
        for (var recipe : server.getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            if (!recipe.id().getNamespace().equals("sporeaddon")) continue;
            helper.assertTrue(unlocked.contains(recipe.id()), recipe.id() + " is never unlocked");
        }
        helper.succeed();
    }

    /** A recipe that Create cannot read is dropped with nothing but a line in the log. */
    @GameTest(template = EMPTY)
    public static void createGrindsBioSlag(GameTestHelper helper) {
        for (String machine : new String[]{"milling", "crushing"}) {
            var recipe = helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("sporeaddon", machine + "/bio_slag"));
            helper.assertTrue(recipe.isPresent(), "no " + machine + " recipe for bio slag");
            helper.assertTrue(recipe.get().value().getResultItem(helper.getLevel().registryAccess()).is(net.minecraft.world.item.Items.BONE_MEAL),
                    machine + " of bio slag has to give bone meal");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void snowBurstCleansAndLaysSnow(GameTestHelper helper) {
        floor(helper, Sblocks.INFESTED_DIRT.get());
        helper.setBlock(4, 2, 6, Blocks.GLASS);
        helper.setBlock(5, 2, 4, com.Harbinger.sporeaddon.AddonBlocks.FUNGAL_SPROUT.get());
        SnowBurst.explode(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 4)).getCenter(), 4);
        helper.assertBlockNotPresent(Sblocks.INFESTED_DIRT.get(), 4, 1, 4);
        helper.assertBlockPresent(Blocks.SNOW, 4, 2, 4);
        helper.assertBlockNotPresent(com.Harbinger.sporeaddon.AddonBlocks.FUNGAL_SPROUT.get(), 5, 2, 4);
        helper.assertBlockPresent(Blocks.SNOW, 6, 2, 4);
        helper.assertBlockPresent(Blocks.GLASS, 4, 2, 6);
        helper.assertBlockPresent(Sblocks.INFESTED_DIRT.get(), 0, 1, 0);
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "cure")
    public static void snowBurstCuresByOrigin(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        double before = AddonConfig.CURE_CHANCE.get();
        AddonConfig.CURE_CHANCE.set(1.0);
        try {
            Infected known = infected(helper, "inf_villager", "minecraft:villager", new BlockPos(4, 2, 4));
            Infected unknown = infected(helper, "inf_human", "", new BlockPos(5, 2, 4));
            SnowBurst.explode(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 4)).getCenter(), 4);
            helper.assertTrue(known.isRemoved(), "infected villager is still there");
            helper.assertEntityPresent(EntityType.VILLAGER);
            helper.assertTrue(!unknown.isAlive(), "a mob without an origin has to die");
        } finally {
            AddonConfig.CURE_CHANCE.set(before);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "kill")
    public static void snowBurstKillsWithoutCureAndSparesOthers(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        double before = AddonConfig.CURE_CHANCE.get();
        AddonConfig.CURE_CHANCE.set(0.0);
        try {
            Infected mob = infected(helper, "inf_villager", "minecraft:villager", new BlockPos(4, 2, 4));
            LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(3, 2, 4));
            SnowBurst.explode(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 4)).getCenter(), 4);
            helper.assertTrue(!mob.isAlive(), "infected survived");
            helper.assertTrue(cow.isAlive() && cow.getHealth() == cow.getMaxHealth(), "cow was hurt");
        } finally {
            AddonConfig.CURE_CHANCE.set(before);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 700)
    public static void cduRunsAndCleans(GameTestHelper helper) {
        floor(helper, Sblocks.INFESTED_DIRT.get());
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, AddonBlocks.MODULAR_CDU.get());
        ModularCDUBlockEntity cdu = helper.getBlockEntity(pos);
        for (int slot = 0; slot < 4; slot++) {
            cdu.getItemHandler().insertItem(slot, new ItemStack(AddonItems.SPEED_MODIFIER.get()), false);
        }
        helper.onEachTick(() -> {
            cdu.getEnergyStorage().receiveEnergy(5000, false);
            cdu.getFluidHandler().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        });
        helper.succeedWhen(() -> {
            helper.assertBlockProperty(pos, ModularCDUBlock.LIT, true);
            helper.assertTrue(cdu.getEnergyStorage().getEnergyStored() > Short.MAX_VALUE, "needs more energy");
            helper.assertTrue(IntDataSlots.read(cdu.dataAccess, 0) == cdu.getEnergyStorage().getEnergyStored(), "energy is shown wrong");
            int left = 0;
            for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
                if (helper.getBlockState(new BlockPos(x, 1, z)).is(Sblocks.INFESTED_DIRT.get())) left++;
            }
            helper.assertTrue(left < 20, left + " infected blocks left");
        });
    }

    @GameTest(template = EMPTY)
    public static void symbiosisDataSurvivesSaving(GameTestHelper helper) {
        SymbiosisData data = new SymbiosisData(true, 42.5F, 0, Map.of(DnaBranch.PREDATOR, 7), Map.of("claws", 3));
        var tag = SymbiosisData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        helper.assertTrue(SymbiosisData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().equals(data), "data changed");
        helper.assertTrue(data.withDna(DnaBranch.CARAPACE, 3).dna(DnaBranch.CARAPACE) == 3, "DNA was not added");
        helper.assertTrue(data.withMutation("claws", 0).mutationLevel("claws") == 0, "mutation was not removed");
        helper.assertTrue(data.withOverload(500).overload() == 100, "overload is not capped");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void recipesLoad(GameTestHelper helper) {
        var ids = helper.getLevel().getRecipeManager().getRecipes().stream().map(RecipeHolder::id)
                .filter(id -> id.getNamespace().equals(SporeAddon.MODID)).map(ResourceLocation::getPath).toList();
        for (String name : new String[]{"spore_syringe", "disinfector", "immunity_modifier", "modular_cdu", "spore_radar", "freezing_machine_gun_round"}) {
            helper.assertTrue(ids.contains(name), "recipe " + name + " did not load");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void radarIntegrationResolves(GameTestHelper helper) {
        CreateRadarCompat.findRadar(helper.getLevel(), helper.absolutePos(new BlockPos(4, 2, 4)));
        helper.assertTrue(CreateRadarCompat.isAvailable(), "Create: Radars classes were not recognised");
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void firedRoundBurstsAndKeepsBlocks(GameTestHelper helper) {
        floor(helper, Blocks.DIRT);
        for (int x = 0; x < 9; x++) for (int y = 2; y < 6; y++) helper.setBlock(x, y, 7, Blocks.GLASS);
        ItemStack round = new ItemStack(AddonItems.FREEZING_MACHINE_GUN_ROUND.get());
        var projectile = ((com.Harbinger.sporeaddon.FreezingMachineGunRoundItem) round.getItem()).getAutocannonProjectile(round, helper.getLevel());
        projectile.setPos(helper.absolutePos(new BlockPos(4, 3, 1)).getCenter());
        var direction = helper.absolutePos(new BlockPos(4, 3, 8)).getCenter().subtract(helper.absolutePos(new BlockPos(4, 3, 1)).getCenter()).normalize();
        projectile.setLifetime(50);
        projectile.shoot(direction.x, direction.y, direction.z, 2, 0);
        helper.getLevel().addFreshEntity(projectile);
        helper.runAfterDelay(20, () -> {
            helper.assertBlockPresent(Blocks.GLASS, 4, 3, 7);
            helper.assertBlockPresent(Blocks.SNOW, 4, 2, 6);
            helper.assertTrue(projectile.isRemoved(), "round is still flying");
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "symbiosis")
    public static void symbioteIsNoticedAndHurtMore(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        net.minecraft.server.level.ServerPlayer player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(helper.getLevel());
        try {
            player.moveTo(helper.absolutePos(new BlockPos(2, 2, 4)).getBottomCenter());
            Infected mob = infected(helper, "inf_human", "", new BlockPos(6, 2, 4));
            mob.setNoAi(false);

            var plain = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(helper.getLevel().damageSources().mobAttack(mob), 10));
            com.Harbinger.sporeaddon.symbiosis.SymbiosisEvents.onIncomingDamage(plain);
            helper.assertTrue(plain.getAmount() == 10, "an ordinary player takes extra damage");

            com.Harbinger.sporeaddon.symbiosis.Symbiosis.infect(player);
            helper.assertTrue(com.Harbinger.sporeaddon.symbiosis.Symbiosis.isSymbiote(player), "not infected");
            var event = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                    new net.neoforged.neoforge.common.damagesource.DamageContainer(helper.getLevel().damageSources().mobAttack(mob), 10));
            com.Harbinger.sporeaddon.symbiosis.SymbiosisEvents.onIncomingDamage(event);
            helper.assertTrue(event.getAmount() == 15, "expected 15 damage, got " + event.getAmount());

            mob.setTarget(null);
            // A fresh follow range of 2 blocks: 4 blocks away is only reachable through the doubled radius
            mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE).setBaseValue(2.5);
            com.Harbinger.sporeaddon.symbiosis.SymbiosisEvents.attractSporeMobs(player);
            helper.assertTrue(mob.getTarget() == player, "mob did not notice the symbiote");
        } finally {
            com.Harbinger.sporeaddon.symbiosis.Symbiosis.set(player, SymbiosisData.NONE);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "delay")
    public static void noInfectionBeforeTheStartDay(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        var level = helper.getLevel();
        long time = level.getDayTime();
        int before = AddonConfig.INFECTION_START_DAY.get();
        var type = (EntityType<? extends Mob>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", "inf_human"));
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        AddonConfig.INFECTION_START_DAY.set(30);
        try {
            level.setDayTime(30 * 24000L - 1);
            helper.assertTrue(!joins(level, type, pos, net.minecraft.world.entity.MobSpawnType.NATURAL), "infected appeared on day 29");
            helper.assertTrue(!joins(level, type, pos, net.minecraft.world.entity.MobSpawnType.STRUCTURE), "infected appeared in a structure");
            helper.assertTrue(joins(level, type, pos, net.minecraft.world.entity.MobSpawnType.SPAWN_EGG), "spawn egg did not work");
            helper.assertTrue(joins(level, EntityType.COW, pos, net.minecraft.world.entity.MobSpawnType.NATURAL), "cow was blocked");
            level.setDayTime(30 * 24000L);
            helper.assertTrue(joins(level, type, pos, net.minecraft.world.entity.MobSpawnType.NATURAL), "infection did not start on day 30");
        } finally {
            AddonConfig.INFECTION_START_DAY.set(before);
            level.setDayTime(time);
        }
        helper.succeed();
    }

    private static boolean joins(net.minecraft.server.level.ServerLevel level, EntityType<? extends Mob> type, BlockPos pos, net.minecraft.world.entity.MobSpawnType reason) {
        Mob mob = type.create(level);
        mob.moveTo(pos.getBottomCenter());
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
        boolean joined = level.addFreshEntity(mob);
        mob.discard();
        return joined;
    }
}
