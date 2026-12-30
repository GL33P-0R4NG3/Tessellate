package org.texboobcat.tessellate.neoforge.mixin;

// TS-PORTAL-03 | See PATCHES.md for scope, tests and retirement criteria.

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.texboobcat.tessellate.compat.portals.PortalCleanup;
import org.texboobcat.tessellate.region.RegionWorkers;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

@Pseudo
@Mixin(targets = "qouteall.imm_ptl.core.compat.IPLonePortalBlocks", remap = false)
abstract class PortalCleanupMixin {
    @Shadow @Final private static Map<?, ?> PENDING;
    @Unique private static final PortalCleanup tessellate$cleanup = new PortalCleanup();
    @Unique private static final Map<ServerLevel, List<Entity>> tessellate$holders = new IdentityHashMap<>();

    @WrapMethod(method = "request")
    private static void tessellate$request(ServerLevel level, BlockPos pos, @Coerce Object why,
                                           String removed, Operation<Void> original) {
        MinecraftServer server = level.getServer();
        BlockPos immutable = pos.immutable();
        tessellate$cleanup.request(server.isSameThread(), server::execute, () -> {
            if (server.getLevel(level.dimension()) == level) {
                original.call(level, immutable, why, removed);
            }
        });
    }

    @WrapMethod(method = "process")
    private static void tessellate$process(MinecraftServer server, Operation<Void> original) {
        if (PENDING.isEmpty()) {
            return;
        }
        // Never traverse the entity index while a region is changing it.
        if (RegionWorkers.anyTaskInFlight()) {
            RegionWorkers.awaitIdle();
            if (RegionWorkers.anyTaskInFlight()) {
                return;
            }
        }
        try {
            tessellate$cleanup.process(() -> original.call(server));
        } finally {
            tessellate$holders.clear();
        }
    }

    // Only the second lookup, just before destructive cleanup. A section query can miss
    // a portal spanning sections. Let IPR's own held() test the exact shape of each
    // block against the level's live portals too. Scan at most once per level per pass.
    @WrapOperation(method = "check", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lqouteall/imm_ptl/core/compat/IPLonePortalBlocks;holders(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private static List<Entity> tessellate$verifyHolders(ServerLevel level, AABB bounds,
                                                         Operation<List<Entity>> original) {
        List<Entity> result = new ArrayList<>(original.call(level, bounds));
        List<Entity> portals = tessellate$holders.computeIfAbsent(level, world -> {
            List<Entity> live = new ArrayList<>();
            for (Entity entity : world.getAllEntities()) {
                if (entity instanceof PortalCleanup.LocalPortal portal && portal.tessellate$isLocalPortal()) {
                    live.add(entity);
                }
            }
            return live;
        });
        for (Entity portal : portals) {
            if (!portal.isRemoved() && portal.level() == level && !result.contains(portal)) {
                result.add(portal);
            }
        }
        return result;
    }
}
