package com.Harbinger.sporeaddon.mutation;

import com.Harbinger.sporeaddon.AddonAttachments;
import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.HashMap;
import java.util.Map;

public final class MutationNetwork {
    private static final int MAX_LEVELS_AT_ONCE = 10;

    private MutationNetwork() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(SporeAddon.MODID, name));
    }

    /** Server to the player it is about. */
    public record StateSync(MutationState state) implements CustomPacketPayload {
        public static final Type<StateSync> TYPE = MutationNetwork.type("mutation_state");
        public static final StreamCodec<ByteBuf, StateSync> STREAM_CODEC =
                ByteBufCodecs.fromCodec(MutationState.CODEC).map(StateSync::new, StateSync::state);

        @Override
        public Type<StateSync> type() { return TYPE; }
    }

    /** Server to everyone who sees the player: only what can be seen, no DNA and no cooldowns. */
    public record Appearance(int player, boolean cleaver, int overload, int fury, Map<String, Integer> mutations) implements CustomPacketPayload {
        public static final Type<Appearance> TYPE = MutationNetwork.type("mutation_appearance");
        public static final StreamCodec<ByteBuf, Appearance> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Appearance::player,
                ByteBufCodecs.BOOL, Appearance::cleaver,
                ByteBufCodecs.VAR_INT, Appearance::overload,
                ByteBufCodecs.VAR_INT, Appearance::fury,
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.VAR_INT), Appearance::mutations,
                Appearance::new);

        static Appearance of(Player player) {
            Map<String, Integer> visible = new HashMap<>();
            for (Mutation mutation : Mutation.values()) {
                int level = Mutations.level(player, mutation);
                if (level > 0) visible.put(mutation.id, level);
            }
            // In steps of ten, others do not need a packet for every percent
            int overload = Symbiosis.isSymbiote(player) ? Mth.floor(Symbiosis.get(player).overload() / 10) * 10 : -1;
            int fury = Mth.floor(Math.min(1, com.Harbinger.sporeaddon.devourer.Devourer.activeBonus(player)) * 10) * 10;
            return new Appearance(player.getId(), Mutations.state(player).cleaver(), overload, fury, visible);
        }

        @Override
        public Type<Appearance> type() { return TYPE; }
    }

    /** Server to everyone near: the player shakes for that long before the burst, stops it, or has just blown up. */
    public record Burst(int player, int ticks) implements CustomPacketPayload {
        public static final int STOPPED = 0, EXPLODED = -1;
        public static final Type<Burst> TYPE = MutationNetwork.type("hunger_burst");
        public static final StreamCodec<ByteBuf, Burst> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Burst::player, ByteBufCodecs.VAR_INT, Burst::ticks, Burst::new);

        @Override
        public Type<Burst> type() { return TYPE; }
    }

    /** Server to everyone near: draw the tentacles between the two for that long. 0 ticks: they let go before the end. Those of a burst come out towards the mob. */
    public record TentacleShot(int player, int target, int ticks, int tentacles, boolean burst) implements CustomPacketPayload {
        public static final Type<TentacleShot> TYPE = MutationNetwork.type("tentacle");
        public static final StreamCodec<ByteBuf, TentacleShot> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TentacleShot::player, ByteBufCodecs.VAR_INT, TentacleShot::target,
                ByteBufCodecs.VAR_INT, TentacleShot::ticks, ByteBufCodecs.VAR_INT, TentacleShot::tentacles,
                ByteBufCodecs.BOOL, TentacleShot::burst, TentacleShot::new);

        @Override
        public Type<TentacleShot> type() { return TYPE; }
    }

    public enum Tree { UNLOCK, TOGGLE, CHOOSE, FEED_CLEAVER }

    /** A click in the tree. {@code id} is a mutation, or a branch for {@link Tree#CHOOSE}. */
    public record TreeRequest(Tree action, String id, int times) implements CustomPacketPayload {
        public static final Type<TreeRequest> TYPE = MutationNetwork.type("mutation_tree");
        public static final StreamCodec<ByteBuf, TreeRequest> STREAM_CODEC = StreamCodec.composite(
                enumCodec(Tree.values()), TreeRequest::action, ByteBufCodecs.stringUtf8(64), TreeRequest::id,
                ByteBufCodecs.VAR_INT, TreeRequest::times, TreeRequest::new);

        @Override
        public Type<TreeRequest> type() { return TYPE; }
    }

    public enum Ability { CLEAVER, NIGHT_VISION, DASH, WING_BURST, PHEROMONES, TENTACLE, DEVOUR, DEVOUR_STOP, BURST, BURST_STOP,
        HARPOON, HARPOON_STOP, COCOON, COCOON_STOP, HEARTBEAT, SLAM, MEMORY, OFFSPRING, MANDARA, MANDARA_STOP, ORE_HAND, ORE_TOUCH }

    /** A key press. {@code forward} and {@code left} are the held movement keys and only matter for the dash. */
    public record AbilityRequest(Ability ability, byte forward, byte left) implements CustomPacketPayload {
        public static final Type<AbilityRequest> TYPE = MutationNetwork.type("mutation_ability");
        public static final StreamCodec<ByteBuf, AbilityRequest> STREAM_CODEC = StreamCodec.composite(
                enumCodec(Ability.values()), AbilityRequest::ability, ByteBufCodecs.BYTE, AbilityRequest::forward,
                ByteBufCodecs.BYTE, AbilityRequest::left, AbilityRequest::new);

        @Override
        public Type<AbilityRequest> type() { return TYPE; }
    }

    private static <E extends Enum<E>> StreamCodec<ByteBuf, E> enumCodec(E[] values) {
        return ByteBufCodecs.idMapper(index -> values[Mth.clamp(index, 0, values.length - 1)], Enum::ordinal);
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(StateSync.TYPE, StateSync.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> context.player().setData(AddonAttachments.MUTATIONS.get(), payload.state())));
        registrar.playToClient(Appearance.TYPE, Appearance.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> showAppearance(context.player(), payload)));
        registrar.playToClient(TentacleShot.TYPE, TentacleShot.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> com.Harbinger.sporeaddon.client.mutation.TentacleRenderer.start(payload)));
        registrar.playToClient(Burst.TYPE, Burst.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> com.Harbinger.sporeaddon.client.mutation.BurstClient.show(payload)));
        registrar.playToClient(com.Harbinger.sporeaddon.mutation.skill.SkillEffect.TYPE,
                com.Harbinger.sporeaddon.mutation.skill.SkillEffect.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> com.Harbinger.sporeaddon.client.mutation.SkillEffects.show(payload)));
        registrar.playToClient(com.Harbinger.sporeaddon.devourer.DevourerNetwork.Sync.TYPE,
                com.Harbinger.sporeaddon.devourer.DevourerNetwork.Sync.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> com.Harbinger.sporeaddon.client.mutation.DevourerClient.sync(context.player(), payload)));
        registrar.playToServer(TreeRequest.TYPE, TreeRequest.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) handle(player, payload);
        }));
        registrar.playToServer(AbilityRequest.TYPE, AbilityRequest.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) MutationAbilities.use(player, payload);
        }));
    }

    private static void showAppearance(Player self, Appearance look) {
        if (look.player() == self.getId() || !(self.level().getEntity(look.player()) instanceof Player other)) return;
        other.setData(AddonAttachments.SYMBIOSIS.get(),
                new SymbiosisData(look.overload() >= 0, Math.max(0, look.overload()), 0, Map.of(), Map.copyOf(look.mutations())));
        other.setData(AddonAttachments.MUTATIONS.get(), MutationState.NONE.withCleaver(look.cleaver()));
        com.Harbinger.sporeaddon.client.mutation.DevourerClient.show(other, look.fury() / 100F);
    }

    public static void handle(ServerPlayer player, TreeRequest request) {
        if (!player.isAlive() || player.isSpectator()) return;
        if (request.action() == Tree.FEED_CLEAVER) {
            Cleaver.absorb(player);
            return;
        }
        if (request.action() == Tree.CHOOSE) {
            for (DnaBranch branch : DnaBranch.values()) {
                if (branch.getSerializedName().equals(request.id())) Mutations.choose(player, branch);
            }
            return;
        }
        Mutation mutation = Mutation.byId(request.id());
        if (mutation == null) return;
        if (request.action() == Tree.TOGGLE) {
            Mutations.toggle(player, mutation);
            return;
        }
        for (int i = Mth.clamp(request.times(), 1, MAX_LEVELS_AT_ONCE); i > 0; i--) {
            if (Mutations.unlock(player, mutation) != Mutations.Result.OK) return;
        }
    }
}
