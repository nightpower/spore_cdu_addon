package com.Harbinger.sporeaddon.dna;

import com.Harbinger.sporeaddon.AddonConfig;
import com.Harbinger.sporeaddon.AddonItems;
import com.Harbinger.sporeaddon.symbiosis.DnaBranch;
import com.Harbinger.sporeaddon.symbiosis.InjectorItem;
import com.Harbinger.sporeaddon.symbiosis.Symbiosis;
import com.Harbinger.sporeaddon.symbiosis.SymbiosisData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/** DNA of one branch. Injecting it adds to the DNA stored on the player. */
public class DnaItem extends InjectorItem {
    private final DnaBranch branch;

    public DnaItem(Properties properties, DnaBranch branch) {
        super(properties);
        this.branch = branch;
    }

    public static Item of(DnaBranch branch) {
        return switch (branch) {
            case PREDATOR -> AddonItems.PREDATOR_DNA.get();
            case CARAPACE -> AddonItems.CARAPACE_DNA.get();
            case MOBILITY -> AddonItems.MOBILITY_DNA.get();
            case PERCEPTION -> AddonItems.PERCEPTION_DNA.get();
            case ABSORPTION -> throw new IllegalArgumentException("Absorption DNA is not extracted");
        };
    }

    @Nullable
    @Override
    protected Component refusal(Player player) {
        return null;
    }

    @Override
    protected void inject(ServerPlayer player) {
        SymbiosisData data = Symbiosis.get(player);
        int total = data.dna(branch) + AddonConfig.DNA_PER_ITEM.get();
        Symbiosis.set(player, data.withDna(branch, total));
        player.displayClientMessage(Component.translatable("message.sporeaddon.dna.added", getDescription(), total), true);
    }
}
