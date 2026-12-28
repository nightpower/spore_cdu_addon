package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sentities.BaseEntities.UtilityEntity;
import com.Harbinger.Spore.core.Seffects;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.mutation.Cleaver;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationAbilities;
import com.Harbinger.sporeaddon.mutation.MutationConfig;
import com.Harbinger.sporeaddon.mutation.MutationEvents;
import com.Harbinger.sporeaddon.mutation.MutationMovement;
import com.Harbinger.sporeaddon.mutation.MutationNetwork;
import com.Harbinger.sporeaddon.mutation.MutationState;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.Tentacle;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisEvents;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class MutationGameTests {
    private static final String EMPTY = "gametest_empty";

    /** A fresh symbiote with 1000 DNA of every branch, standing at the given spot. */
    private static FakePlayer symbiote(GameTestHelper helper, BlockPos pos) {
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "mutant"));
        player.moveTo(helper.absolutePos(pos).getBottomCenter());
        Map<DnaBranch, Integer> dna = new HashMap<>();
        for (DnaBranch branch : DnaBranch.values()) dna.put(branch, 1000);
        Symbiosis.set(player, new SymbiosisData(true, 0, 0, Map.copyOf(dna), Map.of()));
        return player;
    }

    private static void grow(FakePlayer player, Mutation mutation, int level) {
        Symbiosis.set(player, Symbiosis.get(player).withMutation(mutation.id, level));
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.STONE);
    }

    private static void lookAt(FakePlayer player, LivingEntity target) {
        player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01, what + ": expected " + expected + ", got " + actual);
    }

    /** What a hit with a fully charged arm does to a cow with a lot of health. */
    private static float hit(GameTestHelper helper, FakePlayer player, LivingEntity target) {
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        target.setHealth(1000);
        target.invulnerableTime = 0;
        MutationEvents.refreshAttributes(player);
        return hitFor(player, target);
    }

    private static float hitFor(FakePlayer player, LivingEntity target) {
        DamageSource source = player.damageSources().playerAttack(player);
        float before = target.getHealth();
        float base = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        target.hurt(source, EnchantmentHelper.modifyDamage(player.serverLevel(), player.getWeaponItem(), target, source, base));
        return before - target.getHealth();
    }

    @GameTest(template = EMPTY)
    public static void unlockTakesDna(GameTestHelper helper) {
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        helper.assertTrue(Mutations.unlock(player, Mutation.CLAWS) == Mutations.Result.OK, "claws did not unlock");
        SymbiosisData data = Symbiosis.get(player);
        helper.assertTrue(data.mutationLevel("claws") == 1, "level is " + data.mutationLevel("claws"));
        helper.assertTrue(data.dna(DnaBranch.PREDATOR) == 1000 - Mutation.CLAWS.cost(1), "wrong price");
        helper.assertTrue(data.dna(DnaBranch.CARAPACE) == 1000, "another branch paid");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void unlockIsRefused(GameTestHelper helper) {
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        helper.assertTrue(Mutations.unlock(player, Mutation.CLEAVER_ARM) == Mutations.Result.PARENT_LOCKED, "cleaver without claws");
        grow(player, Mutation.CLAWS, Mutation.CLEAVER_ARM.parentLevel() - 1);
        helper.assertTrue(Mutations.unlock(player, Mutation.CLEAVER_ARM) == Mutations.Result.PARENT_LOCKED, "cleaver with weak claws");
        grow(player, Mutation.CLAWS, Mutation.CLEAVER_ARM.parentLevel());

        Symbiosis.set(player, Symbiosis.get(player).withDna(DnaBranch.PREDATOR, Mutation.CLEAVER_ARM.cost(1) - 1));
        SymbiosisData before = Symbiosis.get(player);
        helper.assertTrue(Mutations.unlock(player, Mutation.CLEAVER_ARM) == Mutations.Result.NOT_ENOUGH_DNA, "cleaver on credit");
        helper.assertTrue(Symbiosis.get(player).equals(before), "a refusal changed the data");

        Symbiosis.set(player, before.withDna(DnaBranch.PREDATOR, 1000).withSymbiote(false));
        helper.assertTrue(Mutations.unlock(player, Mutation.CLEAVER_ARM) == Mutations.Result.NOT_SYMBIOTE, "ordinary player mutated");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void levelsAreCapped(GameTestHelper helper) {
        for (Mutation mutation : new Mutation[]{Mutation.CLAWS, Mutation.CHITIN, Mutation.TENTACLE, Mutation.CLIMBING}) {
            FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
            // Through the packet handler, with a number no honest client sends
            for (int i = 0; i < 10; i++) {
                MutationNetwork.handle(player, new MutationNetwork.TreeRequest(MutationNetwork.Tree.UNLOCK, mutation.id, Integer.MAX_VALUE));
            }
            helper.assertTrue(Symbiosis.get(player).mutationLevel(mutation.id) == mutation.maxLevel,
                    mutation.id + " is at " + Symbiosis.get(player).mutationLevel(mutation.id));
            helper.assertTrue(Mutations.unlock(player, mutation) == Mutations.Result.MAX_LEVEL, mutation.id + " goes on");
        }
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        MutationNetwork.handle(player, new MutationNetwork.TreeRequest(MutationNetwork.Tree.UNLOCK, "no_such_thing", 1));
        helper.assertTrue(Symbiosis.get(player).mutations().isEmpty(), "unknown id unlocked something");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void clawsAndCleaverReachFifty(GameTestHelper helper) {
        floor(helper);
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 4));
        near(helper, hit(helper, player, cow), 1, "bare hand");
        grow(player, Mutation.CLAWS, 1);
        near(helper, hit(helper, player, cow), 1 + MutationConfig.CLAWS_BONUS.get(), "claws 1");
        grow(player, Mutation.CLAWS, 50);
        near(helper, hit(helper, player, cow), 50, "claws 50");

        grow(player, Mutation.CLEAVER_ARM, 50);
        near(helper, hit(helper, player, cow), 50, "claws while the cleaver is hidden");
        grow(player, Mutation.CLEAVER_ARM, 1);
        Mutations.toggleCleaver(player);
        near(helper, hit(helper, player, cow), MutationConfig.CLEAVER_DAMAGE.get(), "cleaver 1");
        grow(player, Mutation.CLEAVER_ARM, 50);
        near(helper, hit(helper, player, cow), 50, "cleaver 50");
        player.setHealth(player.getMaxHealth() / 2);
        near(helper, hit(helper, player, cow), 50 * (0.4 + 0.6 * 0.5), "cleaver 50 at half health");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        near(helper, hit(helper, player, cow), 1, "stick");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void cleaverAbsorbsEnchantments(GameTestHelper helper) {
        floor(helper);
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var sharpness = registry.getHolderOrThrow(Enchantments.SHARPNESS);
        var looting = registry.getHolderOrThrow(Enchantments.LOOTING);
        var smite = registry.getHolderOrThrow(Enchantments.SMITE);
        var protection = registry.getHolderOrThrow(Enchantments.PROTECTION);

        ItemStack book = EnchantedBookItem.createForEnchantment(new EnchantmentInstance(sharpness, 5));
        player.setItemInHand(InteractionHand.OFF_HAND, book);
        helper.assertTrue(!Cleaver.absorb(player) && !player.getOffhandItem().isEmpty(), "absorbed without a cleaver");

        grow(player, Mutation.CLEAVER_ARM, 50);
        Mutations.toggleCleaver(player);
        helper.assertTrue(Cleaver.absorb(player) && player.getOffhandItem().isEmpty(), "book was not eaten");
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 4));
        near(helper, hit(helper, player, cow), 53, "cleaver with Sharpness V");

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(looting, 3);
        player.setItemInHand(InteractionHand.OFF_HAND, sword);
        helper.assertTrue(Cleaver.absorb(player), "sword was not eaten");
        helper.assertTrue(EnchantmentHelper.getEnchantmentLevel(looting, player) == 3, "looting is not seen by loot tables");

        for (var useless : java.util.List.of(new EnchantmentInstance(sharpness, 4), new EnchantmentInstance(smite, 5), new EnchantmentInstance(protection, 4))) {
            player.setItemInHand(InteractionHand.OFF_HAND, EnchantedBookItem.createForEnchantment(useless));
            helper.assertTrue(!Cleaver.absorb(player) && !player.getOffhandItem().isEmpty(), "ate a useless book: " + useless.enchantment.getRegisteredName());
        }
        ResourceKey<Enchantment> key = Enchantments.SHARPNESS;
        helper.assertTrue(Mutations.state(player).enchantments().equals(Map.of(key.location().toString(), 5, "minecraft:looting", 3)), "wrong set");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void acidAndVampirism(GameTestHelper helper) {
        floor(helper);
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        grow(player, Mutation.CLAWS, 50);
        grow(player, Mutation.ACID_GLANDS, 1);
        grow(player, Mutation.VAMPIRIC_TENDRILS, 1);
        player.setHealth(5);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 4));
        hit(helper, player, cow);
        helper.assertTrue(cow.hasEffect(Seffects.CORROSION), "no corrosion");
        near(helper, player.getHealth(), 5 + MutationConfig.VAMPIRIC_CAP.get(), "health after a big hit");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void carapaceProtects(GameTestHelper helper) {
        floor(helper);
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        for (int level = 1; level <= 3; level++) {
            grow(player, Mutation.CHITIN, level);
            MutationEvents.refreshAttributes(player);
            near(helper, player.getAttributeValue(Attributes.ARMOR), level * 4, "armor");
        }
        Mutations.toggle(player, Mutation.CHITIN);
        MutationEvents.refreshAttributes(player);
        near(helper, player.getAttributeValue(Attributes.ARMOR), 0, "armor when switched off");

        grow(player, Mutation.SPINES, 1);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 4));
        LivingEntity zombie = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 2, 4));
        for (LivingEntity attacker : new LivingEntity[]{cow, zombie}) {
            DamageContainer blow = new DamageContainer(helper.getLevel().damageSources().mobAttack(attacker), 2);
            blow.setNewDamage(2);
            MutationEvents.onDamaged(new net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post(player, blow));
            helper.assertTrue(attacker.getHealth() < attacker.getMaxHealth(), "the attacker was not hurt");
        }
        helper.assertTrue(cow.hasEffect(MobEffects.POISON), "no poison");
        helper.assertTrue(zombie.hasEffect(MobEffects.WITHER), "no decay for the undead");

        grow(player, Mutation.REGENERATION, 1);
        player.setHealth(10);
        MutationEvents.regenerate(player);
        near(helper, player.getHealth(), 10.5, "health after a second");
        player.getFoodData().setFoodLevel(MutationConfig.REGENERATION_MIN_FOOD.get());
        MutationEvents.regenerate(player);
        near(helper, player.getHealth(), 10.5, "health when hungry");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void sporeShieldSavesOnce(GameTestHelper helper) {
        floor(helper);
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 4));
        grow(player, Mutation.SPORE_SHIELD, 1);

        LivingDeathEvent kill = new LivingDeathEvent(player, player.damageSources().genericKill());
        MutationEvents.onDeath(kill);
        helper.assertTrue(!kill.isCanceled(), "/kill was blocked");

        LivingDeathEvent first = new LivingDeathEvent(player, player.damageSources().mobAttack(cow));
        MutationEvents.onDeath(first);
        helper.assertTrue(first.isCanceled() && player.getHealth() == 1, "did not save");
        helper.assertTrue(cow.hasEffect(MobEffects.POISON), "no spores");
        LivingDeathEvent second = new LivingDeathEvent(player, player.damageSources().mobAttack(cow));
        MutationEvents.onDeath(second);
        helper.assertTrue(!second.isCanceled(), "no cooldown");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void mobilityWorks(GameTestHelper helper) {
        floor(helper);
        for (int y = 2; y < 6; y++) helper.setBlock(4, y, 6, Blocks.GLASS);
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 5));
        player.setPos(player.position().add(0, 0, 0.19));

        player.horizontalCollision = true;
        helper.assertTrue(!player.onClimbable(), "climbs without the mutation");
        grow(player, Mutation.CLIMBING, 1);
        helper.assertTrue(player.onClimbable(), "does not climb");
        player.horizontalCollision = false;
        helper.assertTrue(!player.onClimbable(), "climbs without pushing");
        player.setOnGround(false);
        player.setShiftKeyDown(true);
        helper.assertTrue(player.onClimbable(), "does not hold on to the wall");
        player.setPos(player.position().add(0, 0, -1));
        helper.assertTrue(!player.onClimbable(), "holds on to the air");
        player.setShiftKeyDown(false);

        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        grow(player, Mutation.SINEWS, 1);
        MutationEvents.refreshAttributes(player);
        near(helper, player.getAttributeValue(Attributes.MOVEMENT_SPEED) / speed, 1.3, "speed");
        near(helper, jump(player.getAttributeValue(Attributes.JUMP_STRENGTH)) - jump(0.42), 1.5, "extra jump height");

        grow(player, Mutation.SPORE_DASH, 1);
        player.setYRot(0);
        helper.assertTrue(!MutationAbilities.dash(player, 1, 0), "dashed in the air");
        player.setOnGround(true);
        player.setDeltaMovement(Vec3.ZERO);
        // A client that asks for a hundredfold dash gets an ordinary one
        helper.assertTrue(MutationAbilities.dash(player, 100, 0), "no dash");
        near(helper, player.getDeltaMovement().z, MutationConfig.DASH_STRENGTH.get(), "dash speed");
        near(helper, Symbiosis.get(player).overload(), 2, "overload of an ability");
        helper.assertTrue(!MutationAbilities.dash(player, 1, 0), "dash without cooldown");
        helper.succeed();
    }

    private static double jump(double speed) {
        double height = 0;
        for (; speed > 0; speed = (speed - 0.08) * 0.98) height += speed;
        return height;
    }

    @GameTest(template = EMPTY)
    public static void wingsGlideAndBurst(GameTestHelper helper) {
        FakePlayer player = symbiote(helper, new BlockPos(4, 5, 4));
        player.setOnGround(false);
        helper.assertTrue(!player.tryToStartFallFlying(), "glides without wings");
        grow(player, Mutation.WINGS, 1);
        helper.assertTrue(MutationMovement.hasWings(player), "no wings");

        player.getFoodData().setFoodLevel(1);
        helper.assertTrue(!MutationAbilities.wingBurst(player), "burst when hungry");
        player.getFoodData().setFoodLevel(20);
        helper.assertTrue(MutationAbilities.wingBurst(player), "no burst");
        helper.assertTrue(player.isFallFlying(), "does not glide");
        helper.assertTrue(player.getFoodData().getFoodLevel() == 18, "food is " + player.getFoodData().getFoodLevel());
        helper.assertTrue(player.getDeltaMovement().y > 0.5, "no lift");
        helper.assertTrue(!MutationAbilities.wingBurst(player), "burst without cooldown");
        // Vanilla ends a glide without an elytra on the next tick, the wings have to keep it going
        player.aiStep();
        helper.assertTrue(player.isFallFlying(), "the glide ended by itself");
        Mutations.toggle(player, Mutation.WINGS);
        player.setOnGround(false);
        player.aiStep();
        helper.assertTrue(!player.isFallFlying(), "glides with the wings switched off");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void pheromonesHideFromAfar(GameTestHelper helper) {
        floor(helper);
        FakePlayer player = symbiote(helper, new BlockPos(1, 2, 4));
        UtilityEntity mob = spore(helper, "inf_human", new BlockPos(7, 2, 4));
        mob.setNoAi(false);
        mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(4);
        SymbiosisEvents.attractSporeMobs(player);
        helper.assertTrue(mob.getTarget() == player, "the doubled range does not work");

        grow(player, Mutation.PHEROMONES, 1);
        helper.assertTrue(MutationAbilities.pheromones(player) && Mutations.isMasked(player), "no mask");
        helper.assertTrue(mob.getTarget() == null, "the mob still hunts");
        SymbiosisEvents.attractSporeMobs(player);
        helper.assertTrue(mob.getTarget() == null, "the mask does not hide");
        helper.assertTrue(!MutationAbilities.pheromones(player), "mask without cooldown");
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static UtilityEntity spore(GameTestHelper helper, String name, BlockPos pos) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", name));
        return (UtilityEntity) helper.spawnWithNoFreeWill((EntityType<? extends Mob>) type, pos);
    }

    @GameTest(template = EMPTY)
    public static void tentaclePicksItsPrey(GameTestHelper helper) {
        floor(helper);
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 1));
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 4));
        lookAt(player, husk);
        helper.assertTrue(!Tentacle.grab(player), "grabbed without the mutation");
        grow(player, Mutation.TENTACLE, 1);
        helper.assertTrue(Tentacle.findTarget(player) == husk, "the husk is not a target");

        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        helper.assertTrue(Tentacle.findTarget(player) == null, "works with a full hand");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);

        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60);
        husk.setHealth(31);
        helper.assertTrue(Tentacle.findTarget(player) == null, "too much health");
        husk.setHealth(30);
        helper.setBlock(4, 2, 2, Blocks.STONE);
        helper.setBlock(4, 3, 2, Blocks.STONE);
        helper.assertTrue(Tentacle.findTarget(player) == null, "reaches through a wall");
        helper.setBlock(4, 2, 2, Blocks.AIR);
        helper.setBlock(4, 3, 2, Blocks.AIR);

        helper.assertTrue(Tentacle.grab(player), "no grab");
        near(helper, Symbiosis.get(player).overload(), 2, "overload of an ability");
        helper.assertTrue(!Tentacle.grab(player), "grab without cooldown");
        husk.discard();

        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 4));
        helper.assertTrue(!Tentacle.canAbsorb(player, cow), "a peaceful mob without sneaking");
        player.setShiftKeyDown(true);
        helper.assertTrue(Tentacle.canAbsorb(player, cow), "a peaceful mob while sneaking");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "absorption")
    public static void absorbingGivesLootAndExperience(GameTestHelper helper) {
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 1));
        player.getInventory().clearContent();
        grow(player, Mutation.TENTACLE, 2);
        Mob early = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 4));
        early.tickCount = 100;
        Tentacle.absorb(player, early, player.getRandom());
        helper.assertTrue(early.isRemoved() && player.getInventory().isEmpty(), "loot before the third level");
        helper.assertEntityNotPresent(EntityType.EXPERIENCE_ORB);

        grow(player, Mutation.TENTACLE, 3);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 4));
        // The game takes the age of a mob for the time of the last blow
        cow.tickCount = 100;
        Tentacle.absorb(player, cow, player.getRandom());
        helper.assertTrue(cow.isRemoved(), "the cow is still there");
        helper.assertTrue(player.getInventory().countItem(net.minecraft.world.item.Items.BEEF) > 0, "no beef in the inventory");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the loot blocks the hand");
        helper.assertItemEntityNotPresent(net.minecraft.world.item.Items.BEEF, new BlockPos(4, 2, 4), 4);
        helper.assertEntityPresent(EntityType.EXPERIENCE_ORB);

        // A full inventory loses nothing
        for (int slot = 0; slot < 36; slot++) player.getInventory().setItem(slot, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIRT, 64));
        Tentacle.absorb(player, helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 4)), player.getRandom());
        helper.assertItemEntityPresent(net.minecraft.world.item.Items.BEEF, new BlockPos(4, 2, 4), 4);
        player.getInventory().clearContent();
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "absorption")
    public static void absorbingGivesDna(GameTestHelper helper) {
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 1));
        grow(player, Mutation.TENTACLE, 10);
        double branch = MutationConfig.TENTACLE_BRANCH_CHANCE.get();
        double other = MutationConfig.TENTACLE_DNA_CHANCE.get();
        try {
            MutationConfig.TENTACLE_BRANCH_CHANCE.set(1.0);
            Mob first = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 4));
            Tentacle.absorb(player, first, player.getRandom());
            helper.assertTrue(first.isRemoved(), "the mob is still there");
            helper.assertTrue(Symbiosis.get(player).dna(DnaBranch.ABSORPTION) == 1001, "no absorption DNA");

            MutationConfig.TENTACLE_BRANCH_CHANCE.set(0.0);
            MutationConfig.TENTACLE_DNA_CHANCE.set(1.0);
            Tentacle.absorb(player, helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 4)), player.getRandom());
            helper.assertTrue(Symbiosis.get(player).dna().values().stream().mapToInt(Integer::intValue).sum() == 5002, "no random DNA");

            helper.assertTrue(!Mutations.choose(player, DnaBranch.MOBILITY), "a choice out of nothing");
            helper.assertTrue(Mutations.unlock(player, Mutation.ABSORPTION_CONTROL) == Mutations.Result.OK, "no control");
            int before = Symbiosis.get(player).dna(DnaBranch.MOBILITY);
            Tentacle.absorb(player, helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 4)), player.getRandom());
            helper.assertTrue(Mutations.state(player).choices() == 1, "no choice");
            helper.assertTrue(Mutations.choose(player, DnaBranch.MOBILITY) && !Mutations.choose(player, DnaBranch.MOBILITY), "one choice, one use");
            helper.assertTrue(Symbiosis.get(player).dna(DnaBranch.MOBILITY) == before + 1, "the choice gave nothing");
        } finally {
            MutationConfig.TENTACLE_BRANCH_CHANCE.set(branch);
            MutationConfig.TENTACLE_DNA_CHANCE.set(other);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void curedPlayerLosesEffects(GameTestHelper helper) {
        FakePlayer player = symbiote(helper, new BlockPos(4, 2, 4));
        grow(player, Mutation.CLAWS, 50);
        grow(player, Mutation.SINEWS, 1);
        MutationEvents.refreshAttributes(player);
        Symbiosis.set(player, Symbiosis.get(player).withSymbiote(false));
        MutationEvents.refreshAttributes(player);
        near(helper, player.getAttributeValue(Attributes.ATTACK_DAMAGE), 1, "damage");
        near(helper, player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.1, "speed");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void stateSurvivesSaving(GameTestHelper helper) {
        MutationState state = MutationState.NONE.withCleaver(true).withDisabled("wings", true)
                .withEnchantments(Map.of("minecraft:sharpness", 5)).withReadyAt("spore_shield", 123456789012L).withChoices(2);
        var tag = MutationState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        helper.assertTrue(MutationState.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().equals(state), "state changed");
        helper.assertTrue(state.withDisabled("wings", false).disabled().isEmpty(), "cannot be switched on again");
        helper.assertTrue(!new ItemStack(AddonItems.CLEAVER_ARM.get()).isEmpty(), "the arm item is missing");
        helper.succeed();
    }
}
