package org.texboobcat.tessellate.neoforge.mixin;

import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

// TS-PORTAL-05 | Keep native eligibility, ordering, cooldowns and duplicate suppression.
@Pseudo
@Mixin(targets = "qouteall.imm_ptl.core.teleportation.ServerTeleportationManager", remap = false)
public interface PortalCrossingsAccessor {
    @Invoker("startCrossingsOfTickedPortals")
    void tessellate$scanCrossings(ServerLevel level);
}
