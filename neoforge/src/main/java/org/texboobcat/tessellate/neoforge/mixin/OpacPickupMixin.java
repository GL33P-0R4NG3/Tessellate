package org.texboobcat.tessellate.neoforge.mixin;

import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.texboobcat.tessellate.region.RegionWorkers;

// TS-OPAC-02 | ServerCore only records pickup context on the server thread.
// Keep worker pickup checks out of the block permission queue and off the shared flag.
@Pseudo
@Mixin(targets = "xaero.pac.common.server.core.ServerCore", remap = false)
abstract class OpacPickupMixin {
    @Unique private static final ThreadLocal<Integer> tessellate$pickupTick = new ThreadLocal<>();

    @Inject(method = "forgePreItemMobGriefingCheck", at = @At("HEAD"), cancellable = true)
    private static void tessellate$begin(Mob mob, CallbackInfo ci) {
        if (!RegionWorkers.isWorkerThread()) return;
        if (mob.getServer() != null) tessellate$pickupTick.set(mob.getServer().getTickCount());
        ci.cancel();
    }

    @Inject(method = "isMobGriefingForItems", at = @At("HEAD"), cancellable = true)
    private static void tessellate$consume(int tick, CallbackInfoReturnable<Boolean> ci) {
        if (!RegionWorkers.isWorkerThread()) return;
        Integer start = tessellate$pickupTick.get();
        tessellate$pickupTick.remove();
        ci.setReturnValue(start != null && start == tick);
    }

    @Inject(method = "forgePostItemMobGriefingCheck", at = @At("HEAD"), cancellable = true)
    private static void tessellate$end(Mob mob, CallbackInfo ci) {
        if (!RegionWorkers.isWorkerThread()) return;
        tessellate$pickupTick.remove();
        ci.cancel();
    }
}
