package org.texboobcat.tessellate.neoforge.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.texboobcat.tessellate.region.RegionWorkers;
import org.texboobcat.tessellate.region.SepalsItemCandidates;

import java.util.Collection;
import java.util.List;

// TS-SEPALS-02 | Sepals 1.0.15 calls these default methods on the level. Keep its
// predicate and merge loop, but never access the level-wide map from workers.
@Pseudo
@Mixin(targets = "com.github.cao.awa.sepals.item.BoxedItemEntities", remap = false)
interface SepalsItemMergeMixin {
    @Inject(method = "setEntities(Ljava/util/List;)V", at = @At("HEAD"), cancellable = true)
    private void tessellate$offerItems(List<ItemEntity> nearby, CallbackInfo ci) {
        if (RegionWorkers.isWorkerThread()) {
            SepalsItemCandidates.offer(nearby);
            ci.cancel();
        }
    }

    @Inject(method = "entities()Ljava/util/Collection;", at = @At("HEAD"), cancellable = true)
    private void tessellate$takeItems(CallbackInfoReturnable<Collection<ItemEntity>> cir) {
        if (RegionWorkers.isWorkerThread()) {
            cir.setReturnValue(SepalsItemCandidates.take());
        }
    }

    @Inject(method = "invalidate(Lnet/minecraft/world/entity/item/ItemEntity;)V", at = @At("HEAD"), cancellable = true)
    private void tessellate$skipSharedRemoval(ItemEntity item, CallbackInfo ci) {
        // The list is already detached. The next merge queries the world again.
        if (RegionWorkers.isWorkerThread()) {
            ci.cancel();
        }
    }
}
