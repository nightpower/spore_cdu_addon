package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.unknown.NetherBlight;
import com.Harbinger.sporeaddon.unknown.FleshChunk;
import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.Harbinger.sporeaddon.unknown.UnknownConfig;
import com.Harbinger.sporeaddon.unknown.UnknownCreature;
import com.Harbinger.sporeaddon.unknown.UnknownVictims;
import com.Harbinger.sporeaddon.unknown.WormBoss;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class UnknownCreatureGameTests {
    private static final String EMPTY = "gametest_empty";
    private static final BlockPos CENTER = new BlockPos(4, 2, 4);

    /** No mod in the test environment has mobs of its own, so there is one that stands for them. Never registered in a real game. */
    @EventBusSubscriber(modid = SporeAddon.MODID)
    public static final class ForeignMob {
        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("anothermod", "beast");
        private static EntityType<Zombie> type;

        @SubscribeEvent
        public static void register(RegisterEvent event) {
            if (FMLEnvironment.production) return;
            event.register(Registries.ENTITY_TYPE, ID, () -> type = EntityType.Builder.<Zombie>of(Zombie::new, MobCategory.MONSTER).sized(1.4F, 2.7F).build("beast"));
        }

        @SubscribeEvent
        public static void attributes(EntityAttributeCreationEvent event) {
            if (type != null) event.put(type, Zombie.createAttributes().add(Attributes.MAX_HEALTH, 60).build());
        }
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.DIRT);
    }

    private static Mob spore(GameTestHelper helper, BlockPos pos) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", "inf_human"));
        Mob mob = (Mob) type.spawn(helper.getLevel(), helper.absolutePos(pos), MobSpawnType.SPAWN_EGG);
        mob.setNoAi(true);
        return mob;
    }

    private static Mob victim(GameTestHelper helper) { return helper.spawnWithNoFreeWill(ForeignMob.type, CENTER); }

    private static <T extends Mob> List<T> around(GameTestHelper helper, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, helper.getBounds().inflate(1), Mob::isAlive);
    }

    private static int risen(GameTestHelper helper) {
        return around(helper, UnknownCreature.class).size() + around(helper, FleshChunk.class).size() + around(helper, FleshWorm.class).size();
    }

    private static FleshWorm worm(GameTestHelper helper, BlockPos pos) {
        return AddonEntities.FLESH_WORM.get().spawn(helper.getLevel(), helper.absolutePos(pos), MobSpawnType.SPAWN_EGG);
    }

    private static void kill(Mob victim, Mob killer) { victim.hurt(victim.damageSources().mobAttack(killer), 1000); }

    @GameTest(template = EMPTY)
    public static void foreignVictimRisesAsUnknownCreature(GameTestHelper helper) {
        floor(helper);
        Mob victim = victim(helper), killer = spore(helper, new BlockPos(2, 2, 2));
        double chance = UnknownVictims.chunkChance(helper.getLevel(), victim);
        helper.assertTrue(chance <= 0.01, "the chance of a chunk for a lone victim is " + chance);
        // Without luck involved: the event would give a chunk once in a hundred runs
        helper.assertTrue(UnknownVictims.canRise(victim), "a mob of another mod does not rise");
        kill(victim, killer);
        helper.assertTrue(victim.isRemoved(), "the body is still there");
        helper.assertTrue(risen(helper) == 1, "nothing rose");
        for (UnknownCreature creature : around(helper, UnknownCreature.class)) {
            helper.assertTrue(creature.getScale() > 1.2F, "a big victim left a small creature " + creature.getScale());
            helper.assertTrue(creature.getMaxHealth() == 58, "health is " + creature.getMaxHealth());
            helper.assertTrue(creature.getOrigin().equals("anothermod:beast"), "origin is " + creature.getOrigin());
        }
        helper.killAllEntities();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void othersStayDead(GameTestHelper helper) {
        floor(helper);
        Mob killer = spore(helper, new BlockPos(2, 2, 2));
        // Nothing to infect in it
        kill(helper.spawnWithNoFreeWill(EntityType.SKELETON, CENTER), killer);
        // Killed by somebody else, even with the infection in its blood
        Mob victim = victim(helper);
        victim.addEffect(new MobEffectInstance(Seffects.MYCELIUM, 600));
        victim.hurt(victim.damageSources().playerAttack(helper.makeMockPlayer(GameType.SURVIVAL)), 1000);
        // Protected by a sterile block
        helper.setBlock(CENTER.below(), AddonBlocks.STERILE_BLOCK.get());
        Mob safe = victim(helper);
        kill(safe, killer);
        helper.assertTrue(!safe.isAlive(), "the victim survived");
        helper.assertTrue(risen(helper) == 0, "something rose");
        helper.killAllEntities();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void infectionInTheBloodIsEnough(GameTestHelper helper) {
        floor(helper);
        Mob victim = victim(helper);
        victim.addEffect(new MobEffectInstance(Seffects.MYCELIUM, 600));
        victim.hurt(victim.damageSources().magic(), 1000);
        helper.assertTrue(risen(helper) == 1, "nothing rose");
        helper.killAllEntities();
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void crowdRaisesTheChance(GameTestHelper helper) {
        floor(helper);
        helper.assertTrue(UnknownVictims.chunkChance(5) == UnknownConfig.CHUNK_CHANCE.get(), "five are a crowd already");
        helper.assertTrue(UnknownVictims.chunkChance(6) > UnknownVictims.chunkChance(5), "six are not a crowd");
        helper.assertTrue(UnknownVictims.chunkChance(7) > UnknownVictims.chunkChance(6), "seven are not worse than six");
        helper.assertTrue(UnknownVictims.chunkChance(1000) == UnknownConfig.CROWD_MAX_CHANCE.get(), "there is no limit");
        Mob victim = victim(helper);
        double alone = UnknownVictims.chunkChance(helper.getLevel(), victim);
        for (int i = 0; i < 7; i++) spore(helper, new BlockPos(1 + i, 2, 1));
        helper.assertTrue(UnknownVictims.chunkChance(helper.getLevel(), victim) > alone, "a real crowd is not counted");
        helper.killAllEntities();
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "nether_blight")
    public static void blightInfectsNetherGround(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
            helper.setBlock(x, 1, z, x < 3 ? Blocks.NETHERRACK : x < 6 ? Blocks.BLACKSTONE : Blocks.CRIMSON_NYLIUM);
        }
        helper.setBlock(4, 1, 5, Blocks.ANCIENT_DEBRIS);
        FleshWorm worm = helper.spawnWithNoFreeWill(AddonEntities.FLESH_WORM.get(), CENTER);
        int radius = UnknownConfig.NETHER_BLIGHT_RADIUS.get();
        // The neighbouring tests stay clean
        UnknownConfig.NETHER_BLIGHT_RADIUS.set(4);
        try {
            NetherBlight blight = new NetherBlight(worm);
            for (int i = 0; i < 20; i++) {
                // Each call is a tick with a limit of its own
                NetherBlight.resetLimit(helper.getLevel());
                blight.spread(helper.getLevel());
            }
        } finally {
            UnknownConfig.NETHER_BLIGHT_RADIUS.set(radius);
        }
        for (int x = 2; x < 7; x++) for (int z = 2; z < 7; z++) {
            if (x == 4 && z == 5) continue;
            helper.assertBlockPresent(com.Harbinger.Spore.core.Sblocks.INFESTED_NETHERRACK.get(), new BlockPos(x, 1, z));
        }
        helper.assertBlockPresent(Blocks.ANCIENT_DEBRIS, new BlockPos(4, 1, 5));
        worm.discard();
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void chunkGrowsIntoANest(GameTestHelper helper) {
        floor(helper);
        FleshChunk chunk = (FleshChunk) UnknownVictims.rise(helper.getLevel(), victim(helper), UnknownVictims.Form.CHUNK);
        helper.assertTrue(chunk != null, "no chunk of flesh");
        helper.assertTrue(UnknownVictims.rise(helper.getLevel(), victim(helper), UnknownVictims.Form.CHUNK) instanceof UnknownCreature, "two chunks next to each other");
        around(helper, UnknownCreature.class).forEach(Mob::discard);
        chunk.setGrowth(0.99F);
        helper.succeedWhen(() -> {
            helper.assertTrue(chunk.isRemoved(), "still growing " + chunk.growth());
            var nests = around(helper, Mound.class);
            helper.assertTrue(nests.size() == 1, nests.size() + " nests");
            nests.forEach(Mob::discard);
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void creatureAttacksPlayersAndNotSpore(GameTestHelper helper) {
        floor(helper);
        Mob friend = spore(helper, new BlockPos(6, 2, 6));
        UnknownCreature creature = AddonEntities.UNKNOWN_CREATURE.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 2)), MobSpawnType.SPAWN_EGG);
        helper.assertTrue(SporeMobs.isSpore(creature), "the addon does not treat it like Spore");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(creature.canAttack(player), "cannot attack players");
        helper.assertTrue(!creature.TARGET_SELECTOR.test(friend), "hunts other infected");
        float health = player.getHealth();
        creature.doHurtTarget(player);
        helper.assertTrue(player.getHealth() < health || player.hurtTime > 0 || player.hasEffect(Seffects.MYCELIUM), "its hits do nothing");
        // An animal shows the whole way: finding, walking and hitting
        var pig = helper.spawn(EntityType.PIG, new BlockPos(7, 2, 2));
        creature.setTarget(pig);
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "did not reach its target");
            helper.killAllEntities();
        });
    }

    /** Cows have no infected form in Spore. Every third or so leaves a worm, the rest stay dead. */
    @GameTest(template = EMPTY)
    public static void vanillaVictimMayLeaveAWorm(GameTestHelper helper) {
        floor(helper);
        Mob killer = spore(helper, new BlockPos(1, 2, 1));
        int worms = 0;
        for (int i = 0; i < 60; i++) {
            Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, CENTER);
            helper.assertTrue(UnknownVictims.canRise(cow), "Spore converts cows itself");
            kill(cow, killer);
            helper.assertTrue(around(helper, UnknownCreature.class).isEmpty() && around(helper, FleshChunk.class).isEmpty(), "a cow became something else than a worm");
            worms += around(helper, FleshWorm.class).size();
            around(helper, FleshWorm.class).forEach(Mob::discard);
        }
        helper.assertTrue(worms > 5 && worms < 45, worms + " worms from 60 cows");
        helper.killAllEntities();
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void wormHuntsWithItsTentacle(GameTestHelper helper) {
        floor(helper);
        FleshWorm worm = worm(helper, new BlockPos(1, 2, 4));
        Mob friend = spore(helper, new BlockPos(3, 2, 4));
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 4));
        helper.assertTrue(!FleshWorm.isPrey(friend) && FleshWorm.isPrey(cow), "hunts the wrong mobs");
        float friendHealth = friend.getHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "the cow is not hurt");
            helper.assertTrue(cow.hasEffect(Seffects.MYCELIUM), "the cow is not infected");
            helper.assertTrue(worm.distanceTo(cow) > 2, "it had to come close, " + worm.distanceTo(cow));
            helper.assertTrue(friend.getHealth() == friendHealth, "an infected in the way was hurt");
            helper.killAllEntities();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void wallAndSidestepSaveFromTheTentacle(GameTestHelper helper) {
        floor(helper);
        FleshWorm worm = worm(helper, new BlockPos(1, 2, 2)), other = worm(helper, new BlockPos(1, 2, 7));
        worm.setNoAi(true);
        other.setNoAi(true);
        Mob hidden = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(5, 2, 2)), quick = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(5, 2, 7));
        for (int y = 2; y < 5; y++) for (int z = 1; z < 4; z++) helper.setBlock(3, y, z, Blocks.STONE);
        worm.strike(hidden);
        other.strike(quick);
        helper.runAfterDelay(5, () -> quick.setPos(quick.position().add(0, 0, -2)));
        helper.runAfterDelay(FleshWorm.END + 2, () -> {
            helper.assertTrue(hidden.getHealth() == hidden.getMaxHealth(), "the tentacle went through a wall");
            helper.assertTrue(quick.getHealth() == quick.getMaxHealth(), "stepping aside does not help");
            helper.assertTrue(!worm.isStriking(), "the strike never ends");
            helper.killAllEntities();
            helper.succeed();
        });
    }

    /** Five meals for a stage, four stages, then the boss. One boss is enough for the area. */
    @GameTest(template = EMPTY, batch = "worm_evolution", timeoutTicks = 100)
    public static void wormGrowsIntoTheBoss(GameTestHelper helper) {
        floor(helper);
        FleshWorm worm = worm(helper, CENTER);
        worm.setNoAi(true);
        int kills = UnknownConfig.WORM_KILLS.get();
        for (int stage = 1; stage < FleshWorm.STAGES - 1; stage++) {
            float width = worm.getBbWidth(), health = worm.getMaxHealth();
            for (int i = 0; i < kills; i++) {
                helper.assertTrue(worm.stage() == stage, "stage " + worm.stage() + " after " + i + " kills, expected " + stage);
                kill(helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(1, 2, 1)), worm);
            }
            helper.assertTrue(worm.stage() == stage + 1, "did not grow after " + kills + " kills");
            helper.assertTrue(worm.getMaxHealth() > health && worm.getBbWidth() > width, "not bigger at stage " + worm.stage());
        }
        // Its stage survives saving
        FleshWorm copy = AddonEntities.FLESH_WORM.get().create(helper.getLevel());
        copy.load(worm.saveWithoutId(new CompoundTag()));
        helper.assertTrue(copy.stage() == worm.stage() && copy.getMaxHealth() == worm.getMaxHealth(), "a loaded worm is of stage " + copy.stage());

        for (int i = 0; i < kills; i++) worm.feed();
        helper.assertTrue(worm.isRemoved() && around(helper, WormBoss.class).size() == 1, "no boss");
        WormBoss boss = around(helper, WormBoss.class).get(0);
        helper.assertTrue(SporeMobs.isSpore(boss) && SporeMobs.isBoss(boss) && boss.getMaxHealth() >= 500, "the boss is not a boss");
        float health = boss.getHealth();
        boss.getParts()[2].hurt(helper.getLevel().damageSources().magic(), 10);
        helper.assertTrue(boss.getHealth() < health, "its body cannot be hit");

        FleshWorm second = worm(helper, CENTER);
        for (int i = 0; i < kills * 6; i++) second.feed();
        helper.assertTrue(!second.isRemoved() && second.stage() == FleshWorm.STAGES - 1 && around(helper, WormBoss.class).size() == 1, "a second boss");
        helper.killAllEntities();
        helper.succeed();
    }

    /** Alone in its batch, because the worm would feel the mobs of other tests. Between the worm and its prey is a bedrock wall up to the ceiling. The only way is below. */
    @GameTest(template = EMPTY, batch = "worm_wall", timeoutTicks = 500)
    public static void wormDigsUnderAWall(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int y = 1; y < 7; y++) for (int z = 0; z < 9; z++) {
            boolean wall = x == 0 || x == 8 || z == 0 || z == 8 || y == 6 || x == 4 && y > 1;
            helper.setBlock(x, y, z, wall ? Blocks.BEDROCK : y == 1 ? Blocks.DIRT : Blocks.AIR);
        }
        FleshWorm worm = worm(helper, new BlockPos(2, 2, 4));
        Mob pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 2, 4));
        boolean[] seen = new boolean[1];
        helper.onEachTick(() -> {
            if (!worm.isHidden() || seen[0]) return;
            seen[0] = true;
            float health = worm.getHealth();
            worm.hurt(helper.getLevel().damageSources().magic(), 5);
            helper.assertTrue(worm.getHealth() == health, "can be hit under the ground");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0], "never went under the ground");
            helper.assertTrue(!worm.isBurrowing(), "still under the ground");
            helper.assertTrue(worm.getX() > helper.absolutePos(new BlockPos(4, 2, 4)).getX() + 1, "came out on the wrong side");
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "the pig is not hurt");
            helper.assertBlockPresent(Blocks.BEDROCK, 4, 2, 4);
            helper.killAllEntities();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void wormEatsHarderBlocksWithEveryStage(GameTestHelper helper) {
        floor(helper);
        FleshWorm worm = worm(helper, new BlockPos(1, 2, 1));
        worm.setNoAi(true);
        BlockPos probe = new BlockPos(6, 2, 6);
        Block[] food = {Blocks.DIRT, Blocks.STONE, Blocks.DEEPSLATE, Blocks.IRON_BLOCK};
        for (int stage = 1; stage <= food.length; stage++) {
            for (int i = 0; i < food.length; i++) {
                helper.setBlock(probe, food[i]);
                helper.assertTrue(worm.canEat(helper.getLevel(), helper.absolutePos(probe)) == i < stage, food[i] + " at stage " + stage);
            }
            for (Block block : List.of(Blocks.BEDROCK, Blocks.OBSIDIAN, Blocks.CHEST)) {
                helper.setBlock(probe, block);
                helper.assertTrue(!worm.canEat(helper.getLevel(), helper.absolutePos(probe)), "eats " + block);
            }
            if (stage < food.length) for (int i = 0; i < UnknownConfig.WORM_KILLS.get(); i++) worm.feed();
        }
        helper.setBlock(probe, Blocks.DIRT);
        helper.setBlock(probe.east(), AddonBlocks.STERILE_BLOCK.get());
        helper.assertTrue(!worm.canEat(helper.getLevel(), helper.absolutePos(probe)), "eats next to a protective block");
        helper.setBlock(probe.east(), Blocks.AIR);
        helper.killAllEntities();
        helper.succeed();
    }

    /** A plank box around the prey, no digging in from the bedrock floor. */
    @GameTest(template = EMPTY, batch = "worm_house", timeoutTicks = 300)
    public static void wormBreaksIntoAHouse(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.BEDROCK);
        for (int x = 5; x < 9; x++) for (int y = 2; y < 6; y++) for (int z = 2; z < 7; z++) {
            boolean inside = x > 5 && x < 8 && y < 5 && z > 2 && z < 6;
            if (!inside) helper.setBlock(x, y, z, Blocks.OAK_PLANKS);
        }
        FleshWorm worm = worm(helper, new BlockPos(2, 2, 4));
        for (int i = 0; i < UnknownConfig.WORM_KILLS.get(); i++) worm.feed();
        Mob pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 2, 4));
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "the pig is safe behind planks");
            helper.killAllEntities();
        });
    }

    /** A portal at one end of a bedrock floor and a worm at the other, with a plank wall between them. */
    private static FleshWorm wormAndPortal(GameTestHelper helper, int stage) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.BEDROCK);
        for (int z = 0; z < 9; z++) for (int y = 2; y < 6; y++) helper.setBlock(5, y, z, Blocks.OAK_PLANKS);
        for (int z = 2; z < 6; z++) for (int y = 2; y < 7; y++) {
            boolean frame = z == 2 || z == 5 || y == 2 || y == 6;
            if (frame) helper.setBlock(7, y, z, Blocks.OBSIDIAN);
        }
        for (int z = 3; z < 5; z++) for (int y = 3; y < 6; y++) {
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(7, y, z)), Blocks.NETHER_PORTAL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.NetherPortalBlock.AXIS, helper.getTestRotation() == net.minecraft.world.level.block.Rotation.NONE
                            ? net.minecraft.core.Direction.Axis.Z : net.minecraft.core.Direction.Axis.X), 18);
        }
        FleshWorm worm = worm(helper, new BlockPos(2, 2, 4));
        for (int i = 1; i < stage; i++) for (int k = 0; k < UnknownConfig.WORM_KILLS.get(); k++) worm.feed();
        return worm;
    }

    @GameTest(template = EMPTY, batch = "worm_portal", timeoutTicks = 500)
    public static void grownWormBreaksThroughToThePortal(GameTestHelper helper) {
        FleshWorm worm = wormAndPortal(helper, 3);
        helper.succeedWhen(() -> {
            helper.assertTrue(worm.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.CHANGED_DIMENSION, "still here, at " + helper.relativePos(worm.blockPosition()));
            for (net.minecraft.world.entity.Entity entity : helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER).getAllEntities()) {
                if (entity instanceof FleshWorm there) {
                    helper.assertTrue(there.stage() == 3, "lost its stage on the way");
                    there.discard();
                }
            }
            clearPortal(helper);
        });
    }

    @GameTest(template = EMPTY, batch = "worm_portal_prey", timeoutTicks = 200)
    public static void preyLuresAndProtectionComeBeforeThePortal(GameTestHelper helper) {
        FleshWorm worm = wormAndPortal(helper, 3);
        worm.setNoAi(true);
        helper.assertTrue(worm.wantsPortal(), "no wish for the portal");
        worm.lure();
        helper.assertTrue(!worm.wantsPortal(), "a lure does not help");
        worm.discard();

        FleshWorm hungry = worm(helper, new BlockPos(2, 2, 4));
        for (int k = 0; k < 2 * UnknownConfig.WORM_KILLS.get(); k++) hungry.feed();
        hungry.setNoAi(true);
        hungry.setTarget(helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 7)));
        helper.assertTrue(!hungry.wantsPortal(), "leaves its prey for the portal");
        hungry.setTarget(null);
        helper.setBlock(8, 3, 3, AddonBlocks.STERILE_BLOCK.get());
        helper.assertTrue(!hungry.wantsPortal(), "goes for a protected portal");
        helper.setBlock(8, 3, 3, Blocks.AIR);
        helper.assertTrue(hungry.wantsPortal(), "no wish for the free portal");
        helper.killAllEntities();

        FleshWorm young = worm(helper, new BlockPos(2, 2, 4));
        for (int k = 0; k < UnknownConfig.WORM_KILLS.get(); k++) young.feed();
        helper.assertTrue(!young.wantsPortal(), "too young");
        helper.killAllEntities();
        clearPortal(helper);
        helper.succeed();
    }

    private static void clearPortal(GameTestHelper helper) {
        for (int z = 2; z < 6; z++) for (int y = 2; y < 7; y++) helper.setBlock(7, y, z, Blocks.AIR);
    }
}
