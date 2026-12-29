package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.IMENetworkInventory;
import appeng.api.storage.data.IItemList;
import appeng.util.item.NetworkItemList;
import io.github.crazynutlz.aenut.FlatNetwork;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@Mixin(targets = "appeng.util.item.NetworkItemList", remap = false)
public abstract class NetworkSnapshotMixin {
    @Shadow @Final private IMENetworkInventory<?> network;
    @Shadow @Final private Map<?, IItemList<?>> networkItemLists;
    @Shadow @Final private List<?> predicates;

    @Redirect(method = "buildFinalItemList(Lappeng/api/storage/data/IItemList;)Lappeng/api/storage/data/IItemList;",
            at = @At(value = "INVOKE", target = "Lappeng/util/item/NetworkItemList;getItems()Ljava/util/stream/Stream;"),
            require = 1, allow = 1, remap = false)
    private Stream<?> aenut$items(NetworkItemList<?> view) {
        return FlatNetwork.items(view, network, networkItemLists, predicates);
    }
}
