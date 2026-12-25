package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sentities.BaseEntities.Calamity;
import com.Harbinger.Spore.Sentities.BaseEntities.Infected;
import com.Harbinger.Spore.core.Sentities;
import com.Harbinger.Spore.core.Sblocks;
import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.control.AlphaDoppelganger;
import com.Harbinger.sporeaddon.control.ControlData;
import com.Harbinger.sporeaddon.control.ControlEvents;
import com.Harbinger.sporeaddon.control.GlobalEvolution;
import com.Harbinger.sporeaddon.control.LossOfControl;
import com.Harbinger.sporeaddon.control.NestBuilder;
import com.Harbinger.sporeaddon.control.PursuitGoal;
import com.Harbinger.sporeaddon.control.SuperNestHeart;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Milestone 4. Tests that change the config or a wide area have a batch of their own. */
@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class ControlGameTests {
    private static final String EMPTY = "gametest_empty";
    private static final Map<ModConfigSpec.ConfigValue<?>, Object> CHANGED = new LinkedHashMap<>();

    private static <T> void config(ModConfigSpec.ConfigValue<T> option, T value) {
        CHANGED.putIfAbsent(option, option.get());
        option.set(value);
    }

    @SuppressWarnings("unchecked")
    private static void restoreConfig() {
        CHANGED.forEach((option, value) -> ((ModConfigSpec.ConfigValue<Object>) option).set(value));
        CHANGED.clear();
    }

    @AfterBatch(batch = "control_dig")
    public static void afterDig(ServerLevel level) { restoreConfig(); }

    @AfterBatch(batch = "control_nest")
    public static void afterNest(ServerLevel level) { restoreConfig(); }

    @AfterBatch(batch = "control_death")
    public static void afterDeath(ServerLevel level) { restoreConfig(); }

    @AfterBatch(batch = "control_evolution")
    public static void afterEvolution(ServerLevel level) {
        restoreConfig();
        if (ControlData.get(level.getServer()).isEvolving()) GlobalEvolution.stop(level.getServer());
    }

    private static ServerPlayer symbiote(ServerLevel level, BlockPos pos, String name, int levels) {
        ServerPlayer player = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
        player.moveTo(pos.getBottomCenter());
        player.setHealth(player.getMaxHealth());
        Symbiosis.set(player, new SymbiosisData(true, SymbiosisData.MAX_OVERLOAD, 0, Map.of(), Map.of("claws", levels)));
        return player;
    }

    private static void floor(GameTestHelper helper, Block block) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, block);
    }

    /** A loaded place far from the other tests, for things that change the terrain. New in every run: the test world is kept. */
    private static BlockPos farAway(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chunk = new ChunkPos(helper.absolutePos(BlockPos.ZERO).offset(2000, 0, 0));
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            level.setChunkForced(chunk.x + dx, chunk.z + dz, true);
            level.getChunk(chunk.x + dx, chunk.z + dz);
        }
        // The test world is only four blocks deep, the nest needs one more above the bedrock
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, chunk.getMiddleBlockPosition(0));
        for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-24, 0, -24), ground.offset(24, 1, 24))) {
            level.setBlock(pos, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        return ground.above(2);
    }

    private static void leave(ServerLevel level, BlockPos place) {
        ChunkPos chunk = new ChunkPos(place);
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) level.setChunkForced(chunk.x + dx, chunk.z + dz, false);
    }

    @GameTest(template = EMPTY, batch = "control_birth")
    public static void fullOverloadGivesBirth(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = symbiote(level, helper.absolutePos(new BlockPos(4, 2, 4)), "birth", 50);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        LossOfControl.check(player);

        AlphaDoppelganger doppelganger = LossOfControl.findDoppelganger(level.getServer(), player.getUUID());
        helper.assertTrue(doppelganger != null, "nobody was born");
        helper.assertTrue(Symbiosis.get(player).overload() == 0, "overload was not reset");
        helper.assertTrue(Math.abs(player.getHealth() - 12) < 0.01, "expected 12 health, got " + player.getHealth());
        helper.assertTrue(Math.abs(doppelganger.getMaxHealth() - 325) < 0.01, "expected 325 HP, got " + doppelganger.getMaxHealth());
        helper.assertTrue(doppelganger.mutations().equals(Map.of("claws", 50)), "mutations were not copied");
        helper.assertTrue(player.getUUID().equals(doppelganger.ownerId()), "wrong owner");
        helper.assertTrue(doppelganger.getMainHandItem().is(Items.IRON_SWORD), "sword was not copied");

        Symbiosis.set(player, Symbiosis.get(player).withOverload(100));
        LossOfControl.check(player);
        helper.assertTrue(LossOfControl.findDoppelganger(level.getServer(), player.getUUID()) == doppelganger, "a second one was born");

        // A weak player survives the birth
        doppelganger.discard();
        helper.assertTrue(ControlData.get(level.getServer()).hunterOf(player.getUUID()) == null, "the hunt is still on record");
        player.setHealth(3);
        LossOfControl.check(player);
        helper.assertTrue(player.getHealth() == 1, "birth has to leave 1 HP, got " + player.getHealth());
        LossOfControl.findDoppelganger(level.getServer(), player.getUUID()).discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "control_birth", timeoutTicks = 60)
    public static void doppelgangerSurvivesSaving(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = symbiote(level, helper.absolutePos(new BlockPos(4, 2, 4)), "saving", 100);
        AlphaDoppelganger original = LossOfControl.giveBirth(player);
        helper.runAfterDelay(10, () -> {
            CompoundTag tag = original.saveWithoutId(new CompoundTag());
            AlphaDoppelganger copy = AddonEntities.ALPHA_DOPPELGANGER.get().create(level);
            copy.load(tag);
            helper.assertTrue(original.huntTicks() > 0 && copy.huntTicks() == original.huntTicks(), "timer was lost");
            helper.assertTrue(copy.getMaxHealth() == 400 && copy.power() == 1, "health was lost");
            helper.assertTrue(copy.mutations().equals(original.mutations()) && player.getUUID().equals(copy.ownerId()), "copy was lost");

            ControlData data = ControlData.get(level.getServer());
            ControlData loaded = ControlData.load(data.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            helper.assertTrue(original.getUUID().equals(loaded.hunterOf(player.getUUID())), "world data was lost");
            original.discard();
            helper.succeed();
        });
    }

    /** A bedrock corridor with a dirt plug: the only way to the player is through the dirt. */
    @GameTest(template = EMPTY, batch = "control_dig", timeoutTicks = 600)
    public static void digsToThePlayerButSparesProtectedBlocks(GameTestHelper helper) {
        config(AddonConfig.STUCK_SECONDS, 600);
        for (int x = 2; x <= 6; x++) for (int y = 1; y <= 5; y++) for (int z = 0; z <= 8; z++) {
            boolean wall = x == 2 || x == 6 || y == 1 || y == 5 || z == 0 || z == 8;
            helper.setBlock(x, y, z, wall ? Blocks.BEDROCK : z == 4 ? Blocks.DIRT : Blocks.AIR);
        }
        ServerLevel level = helper.getLevel();
        ServerPlayer player = symbiote(level, helper.absolutePos(new BlockPos(4, 2, 7)), "digging", 1);
        AlphaDoppelganger doppelganger = LossOfControl.giveBirth(player);
        BlockPos start = helper.absolutePos(new BlockPos(4, 2, 1));
        doppelganger.moveTo(start.getBottomCenter());

        PursuitGoal goal = new PursuitGoal(doppelganger);
        BlockPos probe = helper.absolutePos(new BlockPos(4, 3, 4));
        helper.assertTrue(goal.canBreak(probe), "dirt has to be breakable");
        for (Block block : List.of(Blocks.BEDROCK, Blocks.OBSIDIAN, Blocks.CHEST, Blocks.BARRIER)) {
            level.setBlockAndUpdate(probe, block.defaultBlockState());
            helper.assertTrue(!goal.canBreak(probe), block + " must not be broken");
        }
        level.setBlockAndUpdate(probe, Blocks.DIRT.defaultBlockState());
        var griefing = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        griefing.set(false, level.getServer());
        boolean digs = goal.canBreak(probe);
        griefing.set(true, level.getServer());
        helper.assertTrue(!digs, "mobGriefing is ignored");

        helper.succeedWhen(() -> {
            helper.assertTrue(doppelganger.distanceTo(player) < 2, "still " + doppelganger.distanceTo(player) + " blocks away");
            for (int z = 0; z <= 8; z++) helper.assertBlockPresent(Blocks.BEDROCK, 4, 1, z);
            doppelganger.discard();
        });
    }

    /** The whole way: time runs out, it takes root, the nest grows around protected blocks, heals and is destroyed. */
    @GameTest(template = EMPTY, batch = "control_nest", timeoutTicks = 1200)
    public static void timerEndsInANest(GameTestHelper helper) {
        config(AddonConfig.HUNT_SECONDS, 1);
        config(AddonConfig.ROOT_SECONDS, 1);
        config(AddonConfig.NEST_BLOCKS_PER_TICK, 500);
        config(AddonConfig.NEST_ELITE_LIMIT, 3);
        config(AddonConfig.NEST_LIMIT, 100);
        ServerLevel level = helper.getLevel();
        ControlData data = ControlData.get(level.getServer());
        int nestsBefore = data.nestCount();
        BlockPos place = farAway(helper);
        ServerPlayer player = symbiote(level, place, "nest", 0);
        AlphaDoppelganger doppelganger = LossOfControl.giveBirth(player);

        Map<BlockPos, Block> kept = Map.of(place.offset(5, 0, 2), Blocks.CHEST, place.offset(-5, 1, 2), Blocks.FURNACE,
                place.offset(13, 2, 5), Blocks.OBSIDIAN, place.offset(-3, -2, -3), Blocks.BEDROCK);
        kept.forEach((pos, block) -> level.setBlockAndUpdate(pos, block.defaultBlockState()));
        ((ChestBlockEntity) level.getBlockEntity(place.offset(5, 0, 2))).setItem(0, new ItemStack(Items.DIAMOND, 5));

        SuperNestHeart[] heart = new SuperNestHeart[1];
        float[] health = new float[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(doppelganger.isRooted(), "did not take root"))
                .thenWaitUntil(() -> {
                    List<SuperNestHeart> found = level.getEntitiesOfClass(SuperNestHeart.class, new AABB(place).inflate(20));
                    helper.assertTrue(!found.isEmpty(), "no heart");
                    heart[0] = found.getFirst();
                })
                .thenExecute(() -> {
                    helper.assertTrue(doppelganger.isRemoved(), "the doppelganger is still there");
                    helper.assertTrue(!heart[0].isGrown(), "the nest was built in one tick");
                    helper.assertTrue(data.nestCount() == nestsBefore + 1, "nest is not on record");
                    helper.assertTrue(Math.abs(heart[0].nestMaxHealth() - 1500) < 1, "expected 1500 HP, got " + heart[0].nestMaxHealth());
                })
                .thenWaitUntil(() -> helper.assertTrue(heart[0].isGrown(), "not grown"))
                .thenExecute(() -> {
                    kept.forEach((pos, block) -> helper.assertTrue(level.getBlockState(pos).is(block), block + " was overwritten"));
                    helper.assertTrue(((ChestBlockEntity) level.getBlockEntity(place.offset(5, 0, 2))).getItem(0).getCount() == 5, "chest was emptied");
                    checkSize(helper, level, heart[0].center());
                    int guards = heart[0].guardCount();
                    helper.assertTrue(guards >= 4 && guards <= 6, guards + " ordinary nests");
                    checkSpawns(helper, level, heart[0]);
                    heart[0].hurt(level.damageSources().generic(), 300);
                    health[0] = heart[0].nestHealth();
                    helper.assertTrue(Math.abs(health[0] - 1200) < 1, "300 damage left " + health[0]);
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(heart[0].nestHealth() >= health[0] + 8, "does not heal: " + heart[0].nestHealth());
                    CompoundTag tag = heart[0].saveWithoutId(new CompoundTag());
                    SuperNestHeart copy = AddonEntities.SUPER_NEST_HEART.get().create(level);
                    copy.load(tag);
                    helper.assertTrue(copy.isGrown() && copy.guardCount() == heart[0].guardCount()
                            && copy.center().equals(heart[0].center()) && Math.abs(copy.nestHealth() - heart[0].nestHealth()) < 1, "heart was not saved");
                    for (Entity guard : level.getEntities(heart[0], new AABB(place).inflate(30), e -> e.getType() == Sentities.MOUND.get())) guard.kill();
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(heart[0].guardCount() == 0, "dead nests still count");
                    health[0] = heart[0].nestHealth();
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    helper.assertTrue(heart[0].nestHealth() == health[0], "heals without nests");
                    SuperNestHeart.rewardDna(player, 7);
                    helper.assertTrue(Symbiosis.get(player).dna(DnaBranch.MOBILITY) == 7, "no DNA");
                    heart[0].hurt(level.damageSources().generic(), 100000);
                    helper.assertTrue(heart[0].isDeadOrDying(), "heart survived");
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(!level.getEntitiesOfClass(ItemEntity.class, new AABB(place).inflate(10),
                            item -> item.getItem().is(AddonItems.MUTAGEN_CATALYST.get())).isEmpty(), "no trophy");
                    helper.assertTrue(data.nestCount() == nestsBefore, "nest is still on record");
                })
                .thenExecute(() -> leave(level, place))
                .thenSucceed();
    }

    private static void checkSpawns(GameTestHelper helper, ServerLevel level, SuperNestHeart heart) {
        List<Entity> spawned = new ArrayList<>();
        for (int i = 0; i < 3; i++) spawned.add(heart.spawnElite(level));
        spawned.add(heart.spawnCalamity(level));
        helper.assertTrue(!spawned.contains(null), "somebody did not spawn: " + spawned);
        helper.assertTrue(spawned.getLast() instanceof Calamity, "not a Calamity: " + spawned.getLast());
        helper.assertTrue(heart.spawnElite(level) == null && heart.spawnCalamity(level) == null, "the limit does not work");
        spawned.forEach(Entity::discard);
    }

    private static void checkSize(GameTestHelper helper, ServerLevel level, BlockPos center) {
        // Without rooted biomass: the ordinary nests around stand on it
        Set<Block> flesh = Set.of(Sblocks.BIOMASS_BLOCK.get(), Sblocks.SICKEN_BIOMASS_BLOCK.get(),
                Sblocks.MYCELIUM_BLOCK.get(), Sblocks.MEMBRANE_BLOCK.get());
        AABB box = null;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-16, -5, -16), center.offset(15, 22, 15))) {
            if (!flesh.contains(level.getBlockState(pos).getBlock())) continue;
            box = box == null ? new AABB(pos) : box.minmax(new AABB(pos));
        }
        helper.assertTrue(box != null && box.getXsize() == NestBuilder.WIDTH && box.getZsize() == NestBuilder.WIDTH
                && box.getYsize() == NestBuilder.HEIGHT, "nest is " + box);
    }

    @GameTest(template = EMPTY, batch = "control_death")
    public static void playerDeathRootsOrWithersTheDoppelganger(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        config(AddonConfig.NEST_LIMIT, 100);
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        AlphaDoppelganger first = LossOfControl.giveBirth(symbiote(level, pos, "death", 0));
        die(first.owner(), first);
        helper.assertTrue(first.isRooted() && !first.isRemoved(), "did not take root after the player died");
        first.discard();

        config(AddonConfig.NEST_ENABLED, false);
        AlphaDoppelganger second = LossOfControl.giveBirth(symbiote(level, pos, "death", 0));
        die(second.owner(), null);
        helper.assertTrue(second.isRemoved(), "nests are off, it has to disappear");
        helper.succeed();
    }

    private static void die(Player player, LivingEntity killer) {
        var sources = player.damageSources();
        ControlEvents.onDeath(new LivingDeathEvent(player, killer == null ? sources.fall() : sources.mobAttack(killer)));
    }

    @GameTest(template = EMPTY, batch = "control_evolution", timeoutTicks = 200)
    public static void fullyEvolvedDeathStartsGlobalEvolution(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        ControlData data = ControlData.get(level.getServer());
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 4));
        Infected mob = (Infected) helper.spawnWithNoFreeWill(Sentities.INF_HUMAN.get(), new BlockPos(6, 2, 4));

        SymbiosisData full = new SymbiosisData(true, 0, 0, Map.of(), Map.of("claws", 50, "cleaver", 50));
        helper.assertTrue(LossOfControl.isFullyEvolved(full), "100 levels are the maximum");
        helper.assertTrue(!LossOfControl.isFullyEvolved(full.withMutation("claws", 49)), "99 levels are not");
        helper.assertTrue(LossOfControl.leadsToGlobalEvolution(full, mob, true), "hardcore death by a mutant");
        helper.assertTrue(!LossOfControl.leadsToGlobalEvolution(full, mob, false), "not in an ordinary world");
        helper.assertTrue(!LossOfControl.leadsToGlobalEvolution(full, null, true), "not by accident");

        config(AddonConfig.GLOBAL_EVOLUTION_HARDCORE_ONLY, false);
        config(AddonConfig.NEST_LIMIT, 100);
        ServerPlayer player = symbiote(level, pos, "evolution", 99);
        AlphaDoppelganger weak = LossOfControl.giveBirth(player);
        die(player, mob);
        helper.assertTrue(!data.isEvolving() && weak.isRooted(), "99 levels have to lead to a nest");
        weak.discard();

        player = symbiote(level, pos, "evolution", 100);
        AlphaDoppelganger strong = LossOfControl.giveBirth(player);
        die(player, mob);
        helper.assertTrue(data.isEvolving(), "evolution did not start");
        helper.assertTrue(strong.isRemoved(), "the doppelganger must not become a nest");
        helper.assertTrue(ControlData.load(data.save(new CompoundTag(), level.registryAccess()), level.registryAccess()).isEvolving(), "evolution was not saved");
        helper.succeedWhen(() -> helper.assertTrue(mob.isRemoved(), "the infected human did not evolve"));
    }
}
