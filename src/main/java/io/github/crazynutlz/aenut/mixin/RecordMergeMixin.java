package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IAEItemStack;
import io.github.crazynutlz.aenut.MergeRecords;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "appeng.util.item.HashBasedItemList", remap = false)
public abstract class RecordMergeMixin {
    @Shadow @Final private ObjectOpenHashSet<IAEItemStack> records;

    @Redirect(method = "<init>()V", at = @At(value = "NEW",
            target = "()Lit/unimi/dsi/fastutil/objects/ObjectOpenHashSet;"),
            require = 1, allow = 1, remap = false)
    private ObjectOpenHashSet<IAEItemStack> aenut$records() {
        return new MergeRecords();
    }

    @Inject(method = "add(Lappeng/api/storage/data/IAEItemStack;)V", at = @At("HEAD"),
            cancellable = true, require = 1, allow = 1, remap = false)
    private void aenut$merge(IAEItemStack input, CallbackInfo ci) {
        if (records instanceof MergeRecords && ((MergeRecords) records).merge(input, false)) ci.cancel();
    }

    @Inject(method = "addCrafting(Lappeng/api/storage/data/IAEItemStack;)V", at = @At("HEAD"),
            cancellable = true, require = 1, allow = 1, remap = false)
    private void aenut$crafting(IAEItemStack input, CallbackInfo ci) {
        if (records instanceof MergeRecords && ((MergeRecords) records).merge(input, true)) ci.cancel();
    }
}
