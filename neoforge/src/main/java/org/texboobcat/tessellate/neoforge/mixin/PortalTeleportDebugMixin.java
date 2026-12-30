
package org.texboobcat.tessellate.neoforge.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import org.texboobcat.tessellate.api.TessellateApi;

import qouteall.imm_ptl.core.portal.Portal;
import org.spongepowered.asm.mixin.Pseudo;
import qouteall.imm_ptl.core.teleportation.TeleportationUtil;

// TS-PORTAL-05 | Keep the five transfer stages available to DEBUG loggers.
@Pseudo
@Mixin(targets = "qouteall.imm_ptl.core.teleportation.ServerTeleportationManager", remap = false)
public abstract class PortalTeleportDebugMixin {

    @Unique
    private static final Logger tessellate$LOGGER =
            LoggerFactory.getLogger("Tessellate/PortalDebug");

    @Unique
    private static String tessellate$dimension(Entity entity) {
        return entity.level().dimension().location().toString();
    }

    @Unique
    private static String tessellate$threadInfo(Entity entity) {
        return "thread=" + Thread.currentThread().getName()
                + " parallel=" + TessellateApi.isParallelTickingActive()
                + " worker=" + TessellateApi.isWorkerThread()
                + " region=" + TessellateApi.isRegionThread()
                + " ownsRegion=" + TessellateApi.ownsCurrentRegion(entity);
    }

    @Unique
    private static String tessellate$entityInfo(Entity entity) {
        return "type=" + entity.getType()
                + " uuid=" + entity.getUUID()
                + " objectId=" + System.identityHashCode(entity)
                + " entityId=" + entity.getId()
                + " dimension=" + tessellate$dimension(entity)
                + " pos=" + entity.position()
                + " oldPos=(" + entity.xOld + ", "
                + entity.yOld + ", " + entity.zOld + ")"
                + " velocity=" + entity.getDeltaMovement()
                + " removed=" + entity.isRemoved()
                + " removalReason=" + entity.getRemovalReason();
    }

    /*
     * Stage 1: A crossing candidate has passed
     * shouldEntityTeleport(), but may still be rejected.
     */
    @Inject(
            method = "startTeleportingRegularEntity",
            at = @At("HEAD"),
            require = 1
    )
    private void tessellate$onCandidate(
            Portal portal,
            Entity entity,
            CallbackInfo ci
    ) {
        if (!tessellate$LOGGER.isDebugEnabled()) {
            return;
        }
        tessellate$LOGGER.debug(
                "[CANDIDATE] {} portal={} destination={} {}",
                tessellate$entityInfo(entity),
                portal.getUUID(),
                portal.getDestDim().location(),
                tessellate$threadInfo(entity)
        );
    }

    /*
     * Stage 2: The deferred task is executing.
     *
     * Reaching this method means the entity passed
     * startTeleportingRegularEntity's queueing checks.
     */
    @Inject(
            method = "teleportRegularEntity",
            at = @At("HEAD"),
            require = 1
    )
    private void tessellate$onExecutionStart(
            Entity entity,
            Portal portal,
            TeleportationUtil.PortalPointVelocity portalVelocity,
            CallbackInfo ci
    ) {
        if (!tessellate$LOGGER.isDebugEnabled()) {
            return;
        }
        tessellate$LOGGER.debug(
                "[EXECUTE START] {} portal={} destination={} {}",
                tessellate$entityInfo(entity),
                portal.getUUID(),
                portal.getDestDim().location(),
                tessellate$threadInfo(entity)
        );
    }

    /*
     * Stage 3: Cross-dimensional recreation begins.
     *
     * This method can also be called by other teleport
     * mechanisms, so it is not exclusively portal-related.
     */
    @Inject(
            method = "changeEntityDimension",
            at = @At("HEAD"),
            require = 1
    )
    private void tessellate$onDimensionChangeStart(
            Entity entity,
            ResourceKey<Level> toDimension,
            Vec3 newEyePos,
            boolean recreateEntity,
            CallbackInfoReturnable<Entity> cir
    ) {
        if (!tessellate$LOGGER.isDebugEnabled()) {
            return;
        }
        tessellate$LOGGER.debug(
                "[DIM CHANGE START] {} destination={} newEyePos={} " +
                        "recreate={} {}",
                tessellate$entityInfo(entity),
                toDimension.location(),
                newEyePos,
                recreateEntity,
                tessellate$threadInfo(entity)
        );
    }

    /*
     * Stage 4: Dimension-change method has returned.
     *
     * Compare the input and returned objects to detect
     * entity recreation and whether the destination
     * dimension was reached.
     */
    @Inject(
            method = "changeEntityDimension",
            at = @At("RETURN"),
            require = 1
    )
    private void tessellate$onDimensionChangeReturn(
            Entity entity,
            ResourceKey<Level> toDimension,
            Vec3 newEyePos,
            boolean recreateEntity,
            CallbackInfoReturnable<Entity> cir
    ) {
        Entity result = cir.getReturnValue();

        if (result == null) {
            tessellate$LOGGER.error(
                    "[DIM CHANGE RETURN] NULL RESULT originalUuid={} destination={}",
                    entity.getUUID(),
                    toDimension.location()
            );
            return;
        }

        boolean reachedDestination =
                result.level().dimension() == toDimension;

        if (!tessellate$LOGGER.isDebugEnabled()) {
            return;
        }
        tessellate$LOGGER.debug(
                "[DIM CHANGE RETURN] originalUuid={} resultUuid={} " +
                        "sameObject={} reachedDestination={} " +
                        "originalRemoved={} result={} {}",
                entity.getUUID(),
                result.getUUID(),
                entity == result,
                reachedDestination,
                entity.isRemoved(),
                tessellate$entityInfo(result),
                tessellate$threadInfo(result)
        );
    }

    /*
     * Stage 5: The queued teleport method has returned.
     *
     * Important: RETURN alone does not guarantee success.
     * The method contains early-return conditions.
     */
    @Inject(
            method = "teleportRegularEntity",
            at = @At("RETURN"),
            require = 1
    )
    private void tessellate$onExecutionReturn(
            Entity entity,
            Portal portal,
            TeleportationUtil.PortalPointVelocity portalVelocity,
            CallbackInfo ci
    ) {
        if (!tessellate$LOGGER.isDebugEnabled()) {
            return;
        }
        tessellate$LOGGER.debug(
                "[EXECUTE RETURN] {} portal={} destination={} {}",
                tessellate$entityInfo(entity),
                portal.getUUID(),
                portal.getDestDim().location(),
                tessellate$threadInfo(entity)
        );
    }
}
