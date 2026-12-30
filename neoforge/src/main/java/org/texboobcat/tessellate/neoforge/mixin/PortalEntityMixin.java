package org.texboobcat.tessellate.neoforge.mixin;

// TS-PORTAL-03 | See PATCHES.md for scope, tests and retirement criteria.

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.texboobcat.tessellate.api.TessellateApi;
import org.texboobcat.tessellate.compat.portals.PortalCleanup;
import org.texboobcat.tessellate.compat.portals.PortalPackets;
import org.texboobcat.tessellate.region.DeferredMainThreadWork;
import qouteall.imm_ptl.core.teleportation.ServerTeleportationManager;

@Pseudo
@Mixin(targets = "qouteall.imm_ptl.core.portal.Portal", remap = false)
abstract class PortalEntityMixin implements PortalCleanup.LocalPortal {
    @Shadow public abstract boolean getIsGlobal();

    @Override
    @Unique
    public boolean tessellate$isLocalPortal() {
        return !getIsGlobal();
    }

    // TS-PORTAL-05 | A deferred tick can post ServerPortalTickEvent after LevelTickEvent.Post.
    // IPR clears unconsumed portals at server tick end. Let its own scan consume the list
    // before the next region pass overwrites the movement segment, including for loose items.
    @Inject(method = "tick", at = @At("RETURN"))
    private void tessellate$scanDeferredPortal(CallbackInfo ci) {
        Entity portal = (Entity) (Object) this;
        if (portal.level() instanceof ServerLevel level && level.getServer().isSameThread()
            && PortalPackets.installed() && TessellateApi.isParallelTickingActive()) {
            DeferredMainThreadWork.afterPortalTick(level, () -> {
                var manager = ServerTeleportationManager.of(level.getServer());
                ((PortalCrossingsAccessor) (Object) manager).tessellate$scanCrossings(level);
            });
        }
    }

    // Portal entities can touch both endpoints. Use Tessellate's existing main-thread
    // entity path without serializing every other entity in either dimension.
    @Inject(method = "<init>", at = @At("RETURN"))
    private void tessellate$portalType(EntityType<?> type, Level level, CallbackInfo ci) {
        if (!level.isClientSide() && PortalPackets.installed()) {
            TessellateApi.registerMainThreadEntity(type);
        }
    }
}
