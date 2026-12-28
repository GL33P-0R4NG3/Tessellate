package org.texboobcat.tessellate.neoforge.mixin;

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

@Pseudo
@Mixin(targets = "qouteall.imm_ptl.core.portal.Portal", remap = false)
abstract class PortalEntityMixin implements PortalCleanup.LocalPortal {
    @Shadow public abstract boolean getIsGlobal();

    @Override
    @Unique
    public boolean tessellate$isLocalPortal() {
        return !getIsGlobal();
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
