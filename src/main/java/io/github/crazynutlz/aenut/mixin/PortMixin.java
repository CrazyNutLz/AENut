package io.github.crazynutlz.aenut.mixin;

import appeng.me.storage.NetworkInventoryHandler;
import appeng.util.item.PrioritizedNetworkItemList;
import io.github.crazynutlz.aenut.FlatPort;
import io.github.crazynutlz.aenut.PriorityGraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.stream.Stream;

@Mixin(targets = "appeng.tile.storage.TileIOPort", remap = false)
public abstract class PortMixin {
    @Redirect(method = "transferContents(Lappeng/api/networking/energy/IEnergySource;Lappeng/api/storage/IMEInventory;Lappeng/api/storage/IMEInventory;J)Lappeng/tile/storage/TileIOPort$TransferResult;",
            at = @At(value = "INVOKE", target = "Lappeng/util/item/PrioritizedNetworkItemList;getItems(Z)Ljava/util/stream/Stream;"),
            require = 1, allow = 1, remap = false)
    private Stream<?> aenut$ordered(PrioritizedNetworkItemList<?> view, boolean ascending) {
        if (ascending && view instanceof FlatPort.View && view.getClass() == PrioritizedNetworkItemList.class) {
            Object network = view.getNetwork();
            if (network != null && network.getClass() == NetworkInventoryHandler.class) {
                Stream<?> result = ((FlatPort.View) view).aenut$ascending(network);
                if (result != null) return result;
                if (view instanceof PriorityGraph.Filter && view instanceof PriorityGraph.Branch
                        && ((PriorityGraph.Branch) view).aenut$hasPeers(network))
                    return PriorityGraph.ascending((PriorityGraph.Branch) view, network);
            }
        }
        return view.getItems(ascending);
    }
}
