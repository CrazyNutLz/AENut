package io.github.crazynutlz.aenut.mixin;

import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import io.github.crazynutlz.aenut.FlatPort;
import io.github.crazynutlz.aenut.MergeRecords;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;

/** In the reviewed class every insertion outside MergeRecords goes through
 * putItemRecord. Revoke the proof before any such operation, even if it
 * subsequently throws, re-enters or fails to add an element. */
@Mixin(targets = "appeng.util.item.HashBasedItemList", remap = false)
public abstract class OwnedRecordMixin implements FlatPort.Owned {
    @Shadow @Final private ObjectOpenHashSet<IAEItemStack> records;
    @Unique private volatile boolean aenut$untrusted;

    @Inject(method = "putItemRecord(Lappeng/api/storage/data/IAEItemStack;)V",
            at = @At("HEAD"), require = 1, allow = 1, remap = false)
    private void aenut$otherInsert(IAEItemStack stack, CallbackInfo ci) {
        aenut$untrusted = true;
    }

    @Override public boolean aenut$copyNative(ArrayList<IAEStack> target, int length) {
        return !aenut$untrusted && records instanceof MergeRecords
                && ((MergeRecords) records).copyNative(target, length);
    }

    @Override public int aenut$source() {
        // A zero value or identity-hash collision only causes a fallback.
        return !aenut$untrusted && records instanceof MergeRecords ? System.identityHashCode(records) : 0;
    }
}
