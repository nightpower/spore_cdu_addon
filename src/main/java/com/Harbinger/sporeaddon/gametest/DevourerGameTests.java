package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.Spore.Sitems.BaseWeapons.SporeArmorData;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.devourer.HungerBurst;
import com.Harbinger.sporeaddon.devourer.DevouredHost;
import com.Harbinger.sporeaddon.devourer.Devourer;
import com.Harbinger.sporeaddon.devourer.DevourerConfig;
import com.Harbinger.sporeaddon.devourer.DevourerState;
import com.Harbinger.sporeaddon.devourer.Infection;
import com.Harbinger.sporeaddon.devourer.Starvation;
import com.Harbinger.sporeaddon.mutation.Mutation;
import com.Harbinger.sporeaddon.mutation.MutationEvents;
import com.Harbinger.sporeaddon.mutation.Mutations;
import com.Harbinger.sporeaddon.mutation.Tentacle;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;
import java.util.UUID;

@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class DevourerGameTests {
    private static final String EMPTY = "gametest_empty";
    private static final int MINUTE = 60;

    private static FakePlayer devourer(GameTestHelper helper, Map<Mutation, Integer> levels) {
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "devourer"));
        player.moveTo(helper.absolutePos(new BlockPos(4, 2, 1)).getBottomCenter());
        prepare(player, levels);
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        return player;
    }

    private static void prepare(ServerPlayer player, Map<Mutation, Integer> levels) {
        Symbiosis.set(player, new SymbiosisData(true, 0, 0, Map.of(DnaBranch.ABSORPTION, 1000), Map.of()).withMutation(Mutation.DEVOURER.id, 1));
        levels.forEach((mutation, level) -> Symbiosis.set(player, Symbiosis.get(player).withMutation(mutation.id, level)));
    }

    private static Map<Mutation, Integer> all() {
        Map<Mutation, Integer> map = new java.util.HashMap<>();
        for (Mutation mutation : Mutation.values()) if (mutation.isDevourer()) map.put(mutation, mutation.maxLevel);
        return map;
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.002, what + ": expected " + expected + ", got " + actual);
    }

    private static void starve(ServerPlayer player, int seconds) { for (int i = 0; i < seconds; i++) Devourer.everySecond(player); }

    private static void eat(FakePlayer player, GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob mob = helper.spawnWithNoFreeWill(type, new BlockPos(4, 2, 4));
        Tentacle.swallow(player, mob, player.getRandom());
        helper.assertTrue(mob.isRemoved(), "the mob is still there");
    }

    private static Item spore(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("spore", id)); }

    @GameTest(template = EMPTY)
    public static void hungerFallsAndMealsFill(GameTestHelper helper) {
        FakePlayer player = devourer(helper, Map.of());
        starve(player, 10 * MINUTE);
        near(helper, Devourer.get(player).hunger(), 0.5, "half of the time");
        eat(player, helper, EntityType.CHICKEN);
        near(helper, Devourer.get(player).hunger(), 0.55, "chicken");
        eat(player, helper, EntityType.VILLAGER);
        near(helper, Devourer.get(player).hunger(), 0.8, "villager");
        Devourer.set(player, DevourerState.NONE.withHunger(0.1));
        eat(player, helper, EntityType.ZOMBIE);
        near(helper, Devourer.get(player).hunger(), 0.45, "zombie");
        // Cured: no hunger, and a new start later
        Symbiosis.set(player, Symbiosis.get(player).withSymbiote(false));
        starve(player, 5);
        near(helper, Devourer.get(player).hunger(), 1, "after the cure");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void powerMakesHungry(GameTestHelper helper) {
        FakePlayer player = devourer(helper, Map.of());
        near(helper, Devourer.hungerSpeed(Symbiosis.get(player)), 1, "one level");
        prepare(player, Map.of(Mutation.GRIP, 3));
        near(helper, Devourer.hungerSpeed(Symbiosis.get(player)), 1.3, "four levels");
        prepare(player, Map.of(Mutation.GRIP, 3, Mutation.FURY, 3, Mutation.ARMOR_REPAIR, 1));
        near(helper, Devourer.hungerSpeed(Symbiosis.get(player)), 1.7, "eight levels");
        prepare(player, all());
        near(helper, Devourer.hungerSpeed(Symbiosis.get(player)), 1, "everything, digestion included");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void treeNeedsAllTracks(GameTestHelper helper) {
        FakePlayer player = devourer(helper, Map.of(Mutation.ARMOR_REPAIR, 3));
        helper.assertTrue(Mutations.unlock(player, Mutation.FULL_RESTORATION) == Mutations.Result.PARENT_LOCKED, "restoration without grip");
        prepare(player, Map.of(Mutation.ARMOR_REPAIR, 3, Mutation.GRIP, 3));
        helper.assertTrue(Mutations.unlock(player, Mutation.FULL_RESTORATION) == Mutations.Result.OK, "restoration refused");
        helper.assertTrue(Mutations.unlock(player, Mutation.DIVINE_HUNGER) == Mutations.Result.PARENT_LOCKED, "divine without the tracks");
        Map<Mutation, Integer> levels = all();
        levels.remove(Mutation.DIVINE_HUNGER);
        prepare(player, levels);
        helper.assertTrue(Mutations.unlock(player, Mutation.DIVINE_HUNGER) == Mutations.Result.OK, "divine refused");
        helper.assertTrue(Symbiosis.get(player).dna(DnaBranch.ABSORPTION) == 1000 - Mutation.DIVINE_HUNGER.cost(1), "wrong price");
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 60)
    public static void gripTakesWeakenedMobs(GameTestHelper helper) {
        FakePlayer player = devourer(helper, Map.of(Mutation.GRIP, 2));
        player.setYRot(0);
        player.setXRot(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 5));
        helper.assertTrue(Devourer.inReach(player).contains(husk), "the husk is out of reach");
        husk.setHealth(husk.getMaxHealth() * 0.45F);
        helper.assertTrue(!Tentacle.devour(player), "grabbed a mob that is too healthy");
        husk.setHealth(husk.getMaxHealth() * 0.35F);
        helper.assertTrue(Tentacle.devour(player), "no grab");
        helper.assertTrue(!Tentacle.devour(player), "two grabs at once");
        Tentacle.letGo(player);
        helper.assertTrue(husk.isAlive() && Tentacle.devour(player), "cannot grab again after letting go");
        for (int i = 0; i < DevourerConfig.PULL.get(); i++) tick(player);
        helper.assertTrue(husk.isRemoved(), "the husk was not eaten");
        helper.assertTrue(!Tentacle.devour(player), "no pause after a meal");
        helper.succeed();
    }

    private static void tick(FakePlayer player) {
        MutationEvents.onPlayerTick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
    }

    @GameTest(template = EMPTY)
    public static void fullGripTakesTwo(GameTestHelper helper) {
        FakePlayer player = devourer(helper, Map.of(Mutation.GRIP, 3));
        player.setYRot(0);
        player.setXRot(0);
        Mob one = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 2, 5)), two = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 2, 5));
        helper.assertTrue(Tentacle.devour(player), "no grab");
        for (int i = 0; i < DevourerConfig.PULL.get(); i++) tick(player);
        helper.assertTrue(one.isRemoved() && two.isRemoved(), "not both were eaten");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void bossesAndPetsAreNoFood(GameTestHelper helper) {
        devourer(helper, Map.of());
        for (String id : new String[]{"sieger", "howitzer", "proto"}) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", id));
            helper.assertTrue(type.is(Devourer.SEED_BOSSES), id + " is not in the tag");
            helper.assertTrue(!Devourer.isEdible((Mob) type.create(helper.getLevel())), id + " is edible");
        }
        var wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new BlockPos(4, 2, 4));
        helper.assertTrue(Devourer.isEdible(wolf), "a wild wolf is food");
        wolf.setOwnerUUID(UUID.randomUUID());
        helper.assertTrue(!Devourer.isEdible(wolf), "a pet is not");
        helper.assertTrue(!Devourer.isEdible(EntityType.WITHER.create(helper.getLevel())), "the wither is not");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void mealsRepairSporeGear(GameTestHelper helper) {
        FakePlayer player = devourer(helper, Map.of(Mutation.WEAPON_REPAIR, 2, Mutation.ARMOR_REPAIR, 3));
        ItemStack scythe = worn(player, EquipmentSlot.MAINHAND, spore("scythe"));
        ItemStack chest = worn(player, EquipmentSlot.CHEST, spore("inf_chest"));
        ItemStack iron = worn(player, EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
        int max = chest.getMaxDamage(), ironDamage = iron.getDamageValue(), before = scythe.getDamageValue();
        SporeArmorData data = (SporeArmorData) chest.getItem();
        data.setMaxAdditionalDurability(50, chest);

        eat(player, helper, EntityType.ZOMBIE);
        helper.assertTrue(before - scythe.getDamageValue() == Math.ceil(scythe.getMaxDamage() * 0.2), "weapon repaired by " + (before - scythe.getDamageValue()));
        helper.assertTrue(max - 1 - chest.getDamageValue() == Math.ceil(max * 0.2), "armor repaired by " + (max - 1 - chest.getDamageValue()));
        helper.assertTrue(iron.getDamageValue() == ironDamage, "iron was repaired");

        Symbiosis.set(player, Symbiosis.get(player).withMutation(Mutation.FULL_RESTORATION.id, 1));
        eat(player, helper, EntityType.CHICKEN);
        helper.assertTrue(chest.getDamageValue() > 0, "a chicken restored the armor");
        eat(player, helper, EntityType.VILLAGER);
        helper.assertTrue(chest.getDamageValue() == 0, "armor is not restored");
        helper.assertTrue(data.getMaxTrueAdditionalDurability(chest) > 0
                && data.getAdditionalDurability(chest) == data.getMaxTrueAdditionalDurability(chest), "additional durability is not restored");
        helper.succeed();
    }

    /** One point away from breaking. */
    private static ItemStack worn(FakePlayer player, EquipmentSlot slot, Item item) {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(stack.getMaxDamage() - 1);
        player.setItemSlot(slot, stack);
        return player.getItemBySlot(slot);
    }

    @GameTest(template = EMPTY)
    public static void furyIsCappedAndFades(GameTestHelper helper) {
        FakePlayer player = devourer(helper, Map.of(Mutation.FURY, 1, Mutation.CLAWS, 1));
        MutationEvents.refreshAttributes(player);
        double bare = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (int i = 0; i < 4; i++) eat(player, helper, EntityType.ZOMBIE);
        near(helper, Devourer.activeBonus(player), 0.16, "four zombies");
        MutationEvents.refreshAttributes(player);
        near(helper, player.getAttributeValue(Attributes.ATTACK_DAMAGE), bare * 1.16, "claws");
        for (int i = 0; i < 4; i++) eat(player, helper, EntityType.ZOMBIE);
        near(helper, Devourer.activeBonus(player), 0.2, "cap");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        near(helper, Devourer.weaponBonus(player), 0, "ordinary sword");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(spore("scythe")));
        near(helper, Devourer.weaponBonus(player), 0.2, "Spore weapon");
        starve(player, MINUTE);
        near(helper, Devourer.activeBonus(player), 0.15, "after a minute");
        Devourer.set(player, Devourer.get(player).withHunger(0.2));
        near(helper, Devourer.activeBonus(player), 0, "starving");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void divineStacksHaveTheirOwnTimers(GameTestHelper helper) {
        FakePlayer player = devourer(helper, all());
        for (int i = 0; i < 25; i++) eat(player, helper, EntityType.ZOMBIE);
        near(helper, Devourer.activeBonus(player), 1, "25 zombies double the damage");
        helper.assertTrue(Devourer.get(player).stacks().size() == 1, "one moment, one entry");
        starve(player, 10 * MINUTE);
        for (int i = 0; i < 25; i++) eat(player, helper, EntityType.ZOMBIE);
        near(helper, Devourer.activeBonus(player), 2, "50 zombies triple it");

        DevourerState saved = DevourerState.CODEC.encodeStart(NbtOps.INSTANCE, Devourer.get(player))
                .flatMap(tag -> DevourerState.CODEC.parse(NbtOps.INSTANCE, tag)).getOrThrow();
        helper.assertTrue(saved.equals(Devourer.get(player)), "changed by saving");
        // The first half runs out, not before its time and at most one bucket late
        starve(player, 10 * MINUTE - 1);
        near(helper, Devourer.storedBonus(player), 2, "just before 20 minutes");
        starve(player, 12);
        near(helper, Devourer.storedBonus(player), 1, "after 20 minutes");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void strainInfectsWeapons(GameTestHelper helper) {
        FakePlayer player = devourer(helper, all());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AddonItems.HUNGER_SEED.get()));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        ItemStack strain = AddonItems.HUNGER_SEED.get().getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, strain);
        strain = strain.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getObject();
        helper.assertTrue(strain.is(AddonItems.DEVOURER_STRAIN.get()), "the seed became " + strain);
        helper.assertTrue(Symbiosis.get(player).dna(DnaBranch.ABSORPTION) == 1000 - 2 * DevourerConfig.STRAIN_COST.get(), "wrong price");

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(100);
        sword.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS), 5);
        SmithingRecipeInput input = new SmithingRecipeInput(ItemStack.EMPTY, sword, strain);
        var recipe = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.SMITHING, input, helper.getLevel());
        helper.assertTrue(recipe.isPresent(), "no recipe");
        ItemStack infected = recipe.get().value().assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(Infection.isInfected(infected) && infected.getDamageValue() == 100
                && infected.getEnchantments().equals(sword.getEnchantments()), "enchantments or durability are lost");
        helper.assertTrue(!Infection.canInfect(infected) && !Infection.canInfect(new ItemStack(Items.BOW))
                && !Infection.canInfect(new ItemStack(Items.CROSSBOW)) && !Infection.canInfect(new ItemStack(spore("scythe"))), "wrong weapons");

        player.setItemInHand(InteractionHand.MAIN_HAND, infected);
        eat(player, helper, EntityType.ZOMBIE);
        near(helper, Devourer.weaponBonus(player), 0.04, "infected sword");
        helper.assertTrue(infected.getDamageValue() == 0, "not repaired: " + infected.getDamageValue());
        Symbiosis.set(player, Symbiosis.get(player).withMutation(Mutation.DEVOURER.id, 0));
        near(helper, Devourer.weaponBonus(player), 0, "without the mutation");
        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void bossesDropTheSeed(GameTestHelper helper) {
        devourer(helper, Map.of());
        for (String id : new String[]{"howitzer", "proto"}) {
            Mob boss = (Mob) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("spore", id)).create(helper.getLevel());
            boss.moveTo(helper.absolutePos(new BlockPos(4, 2, 4)).getBottomCenter());
            helper.getLevel().addFreshEntity(boss);
            boss.setHealth(0);
            boss.die(helper.getLevel().damageSources().genericKill());
            int seeds = seeds(helper);
            boss.discard();
            helper.assertTrue(seeds == 1, id + " dropped " + seeds + " seeds");
            helper.killAllEntitiesOfClass(ItemEntity.class);
        }
        helper.succeed();
    }

    private static int seeds(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around(helper), item -> item.getItem().is(AddonItems.HUNGER_SEED.get())).size();
    }

    private static AABB around(GameTestHelper helper) { return new AABB(helper.absolutePos(new BlockPos(4, 2, 4))).inflate(6); }

    @GameTest(template = EMPTY, batch = "devourer_starvation")
    public static void starvationTakesThePlayer(GameTestHelper helper) {
        FakePlayer helperPlayer = devourer(helper, Map.of());
        // A fake player cannot die, so this one is real except for its connection
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "starved"), ClientInformation.createDefault());
        player.connection = helperPlayer.connection;
        player.moveTo(helper.absolutePos(new BlockPos(4, 2, 4)).getBottomCenter());
        Map<Mutation, Integer> levels = all();
        levels.put(Mutation.SPINES, 1);
        prepare(player, levels);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(spore("inf_chest")));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 7));
        Devourer.set(player, DevourerState.NONE.withHunger(0));

        DevouredHost host = Starvation.transform(player);
        helper.assertTrue(host != null && player.isDeadOrDying(), "the player is still alive");
        helper.assertTrue(player.getInventory().isEmpty(), "the player kept something");
        helper.assertTrue(items(helper) == 0, "items on the ground");
        helper.assertTrue(host.belongings().size() == 4, "the host has " + host.belongings());
        helper.assertTrue(host.getMainHandItem().is(Items.DIAMOND_SWORD) && host.mutations().containsKey("spines"), "not a copy");
        near(helper, host.getMaxHealth(), 80, "health");

        CompoundTag tag = new CompoundTag();
        host.saveWithoutId(tag);
        host.discard();
        DevouredHost loaded = (DevouredHost) host.getType().create(helper.getLevel());
        loaded.load(tag);
        loaded.setUUID(UUID.randomUUID());
        helper.getLevel().addFreshEntity(loaded);
        helper.assertTrue(loaded.belongings().size() == 4, "items lost by saving");
        loaded.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(items(helper) == 4, "dropped stacks: " + items(helper));
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    private static int items(GameTestHelper helper) { return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around(helper)).size(); }

    /** With a full charge at this level of the burst. */
    private static FakePlayer burster(GameTestHelper helper, int level) {
        Map<Mutation, Integer> levels = all();
        levels.put(Mutation.HUNGER_BURST, level);
        FakePlayer player = devourer(helper, levels);
        Devourer.set(player, Devourer.get(player).withCharge(1));
        return player;
    }

    @GameTest(template = EMPTY)
    public static void burstNeedsTheWholeBranch(GameTestHelper helper) {
        Map<Mutation, Integer> levels = all();
        levels.remove(Mutation.HUNGER_BURST);
        levels.remove(Mutation.DIVINE_HUNGER);
        FakePlayer player = devourer(helper, levels);
        helper.assertTrue(Mutations.unlock(player, Mutation.HUNGER_BURST) == Mutations.Result.PARENT_LOCKED, "burst before the last stage");
        helper.assertTrue(Mutations.unlock(player, Mutation.DIVINE_HUNGER) == Mutations.Result.OK, "no divine stage");
        double speed = Devourer.hungerSpeed(Symbiosis.get(player));
        for (int level = 1; level <= 5; level++) {
            helper.assertTrue(Mutations.unlock(player, Mutation.HUNGER_BURST) == Mutations.Result.OK, "no level " + level);
        }
        near(helper, Devourer.hungerSpeed(Symbiosis.get(player)), speed, "the burst makes hungrier");
        helper.assertTrue(HungerBurst.radius(5) > HungerBurst.radius(1), "the radius does not grow");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void onlyInfectedChargeTheBurst(GameTestHelper helper) {
        FakePlayer player = burster(helper, 1);
        Devourer.set(player, Devourer.get(player).withCharge(0));
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 4));
        HungerBurst.charge(player, zombie);
        near(helper, Devourer.get(player).charge(), 0, "zombie");
        helper.assertTrue(!HungerBurst.start(player), "a burst without charge");
        Mob infected = helper.spawnWithNoFreeWill(com.Harbinger.Spore.core.Sentities.INF_HUMAN.get(), new BlockPos(6, 2, 4));
        HungerBurst.charge(player, infected);
        near(helper, Devourer.get(player).charge(), DevourerConfig.BURST_CHARGE.get(), "infected");
        for (int i = 0; i < 20; i++) HungerBurst.charge(player, infected);
        near(helper, Devourer.get(player).charge(), 1, "full");
        DevourerState saved = DevourerState.CODEC.encodeStart(NbtOps.INSTANCE, Devourer.get(player)).flatMap(tag -> DevourerState.CODEC.parse(NbtOps.INSTANCE, tag)).getOrThrow();
        near(helper, saved.charge(), 1, "saved");

        // Without the mutation nothing is collected
        FakePlayer other = devourer(helper, Map.of());
        HungerBurst.charge(other, infected);
        near(helper, Devourer.get(other).charge(), 0, "without the burst");
        helper.killAllEntities();
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "hunger_burst")
    public static void releasedKeyKeepsTheCharge(GameTestHelper helper) {
        FakePlayer player = burster(helper, 1);
        helper.assertTrue(HungerBurst.start(player) && HungerBurst.isShaking(player), "does not start");
        for (int i = 0; i < 10; i++) HungerBurst.tick(player);
        HungerBurst.stop(player);
        helper.assertTrue(!HungerBurst.isShaking(player), "still shaking");
        near(helper, Devourer.get(player).charge(), 1, "charge after an early release");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "hunger_burst_blast", timeoutTicks = 100)
    public static void burstDragsInAndEats(GameTestHelper helper) {
        FakePlayer player = burster(helper, 3);
        player.moveTo(helper.absolutePos(new BlockPos(4, 2, 4)).getBottomCenter());
        // Nobody of the tests nearby gets eaten
        double radius = DevourerConfig.BURST_RADIUS.get(), step = DevourerConfig.BURST_RADIUS_PER_LEVEL.get();
        DevourerConfig.BURST_RADIUS.set(5.0);
        DevourerConfig.BURST_RADIUS_PER_LEVEL.set(0.0);
        // In front, behind and beside
        java.util.List<Mob> prey = java.util.List.of(helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 7)),
                helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 1)),
                helper.spawnWithNoFreeWill(com.Harbinger.Spore.core.Sentities.INF_HUMAN.get(), new BlockPos(7, 2, 4)));
        int hold = DevourerConfig.BURST_HOLD.get();
        try {
            helper.assertTrue(HungerBurst.start(player), "does not start");
            for (int i = 0; i < hold - 1; i++) HungerBurst.tick(player);
            helper.assertTrue(HungerBurst.isShaking(player), "too early");
            HungerBurst.tick(player);
        } finally {
            DevourerConfig.BURST_RADIUS.set(radius);
            DevourerConfig.BURST_RADIUS_PER_LEVEL.set(step);
        }
        helper.assertTrue(prey.stream().allMatch(Mob::isAlive), "the blast killed what was to be eaten");
        helper.assertTrue(HungerBurst.buffs(player) == 3 && player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST)
                && player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE)
                && !player.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "wrong effects for level 3");
        for (Mob mob : prey) mob.hurt(helper.getLevel().damageSources().generic(), 1000);
        helper.assertTrue(prey.stream().allMatch(Mob::isAlive), "someone else killed the prey on the way");
        // Letting go of the devour key must not end it
        Tentacle.letGo(player);
        for (int i = 0; i < 60; i++) Tentacle.tick(player);
        helper.assertTrue(prey.stream().allMatch(Mob::isRemoved), "not everything was eaten");
        near(helper, Devourer.get(player).charge(), 0, "a burst that pays for the next one");
        helper.assertTrue(Devourer.storedBonus(player) > 0, "the meals gave no bonus");
        helper.succeed();
    }

    @GameTest(template = EMPTY, batch = "hunger_burst_shed")
    public static void burstBlowsTheChitinOff(GameTestHelper helper) {
        FakePlayer player = burster(helper, 1);
        Symbiosis.set(player, Symbiosis.get(player).withMutation(Mutation.CHITIN.id, 3).withMutation(Mutation.SPINES.id, 1));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        com.Harbinger.sporeaddon.mutation.MutationEvents.refreshAttributes(player);
        double before = player.getAttributeValue(Attributes.ARMOR);
        double radius = DevourerConfig.BURST_RADIUS.get();
        DevourerConfig.BURST_RADIUS.set(1.0);
        try {
            HungerBurst.explode(player);
        } finally {
            DevourerConfig.BURST_RADIUS.set(radius);
        }
        near(helper, before - player.getAttributeValue(Attributes.ARMOR), 12, "armor lost");
        helper.assertTrue(!Mutations.has(player, Mutation.CHITIN) && Mutations.has(player, Mutation.SPINES), "wrong part is gone");
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "worn armor is gone");
        helper.assertTrue(Mutations.shedFor(player) == 2400, "gone for " + Mutations.shedFor(player) + " ticks");
        // Two minutes later
        Mutations.setState(player, Mutations.state(player).withReadyAt(com.Harbinger.sporeaddon.mutation.MutationAbilities.CHITIN_SHED, helper.getLevel().getGameTime()));
        com.Harbinger.sporeaddon.mutation.MutationEvents.refreshAttributes(player);
        near(helper, player.getAttributeValue(Attributes.ARMOR), before, "armor grown back");
        helper.succeed();
    }
}
