package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sentities.Organoids.Mound;
import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.AddonBlocks;
import com.Harbinger.sporeaddon.AddonEntities;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.unknown.FleshChunk;
import com.Harbinger.sporeaddon.unknown.FleshWorm;
import com.Harbinger.sporeaddon.unknown.UnknownConfig;
import com.Harbinger.sporeaddon.unknown.UnknownCreature;
import com.Harbinger.sporeaddon.unknown.UnknownVictims;
import com.Harbinger.sporeaddon.util.SporeMobs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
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
}
