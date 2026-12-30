package org.texboobcat.tessellate.neoforge.mixin;

// TS-PORTAL-02 | See PATCHES.md for scope, tests and retirement criteria.

import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.texboobcat.tessellate.compat.portals.PortalPackets;

@Mixin(ServerChunkCache.class)
abstract class PortalBroadcastMixin {
    // Defer before looking up the tracker. Let vanilla and the portal mod choose recipients
    // and the dimension together when the main thread sends the packet.
    @Inject(method = "broadcast", at = @At("HEAD"), cancellable = true)
    private void tessellate$portalBroadcast(Entity entity, Packet<?> packet, CallbackInfo ci) {
        if (PortalPackets.shouldDefer()) {
            ServerChunkCache cache = (ServerChunkCache) (Object) this;
            PortalPackets.defer(() -> {
                if (!entity.isRemoved() && entity.level().getChunkSource() == cache) {
                    cache.broadcast(entity, packet);
                }
            });
            ci.cancel();
        }
    }

    @Inject(method = "broadcastAndSend", at = @At("HEAD"), cancellable = true)
    private void tessellate$portalBroadcastAndSend(Entity entity, Packet<?> packet, CallbackInfo ci) {
        if (PortalPackets.shouldDefer()) {
            ServerChunkCache cache = (ServerChunkCache) (Object) this;
            PortalPackets.defer(() -> {
                if (!entity.isRemoved() && entity.level().getChunkSource() == cache) {
                    cache.broadcastAndSend(entity, packet);
                }
            });
            ci.cancel();
        }
    }
}
