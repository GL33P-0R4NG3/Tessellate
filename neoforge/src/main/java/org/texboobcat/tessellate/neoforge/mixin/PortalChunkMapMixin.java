package org.texboobcat.tessellate.neoforge.mixin;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.texboobcat.tessellate.compat.portals.PortalPackets;

// TS-PORTAL-01 | Immersive Portals 2.10.8 direct sends. See PATCHES.md.
@Mixin(ChunkMap.class)
abstract class PortalChunkMapMixin {
    @Shadow @Final private ServerLevel level;
    @Shadow public abstract void broadcast(Entity entity, Packet<?> packet);
    @Shadow protected abstract void broadcastAndSend(Entity entity, Packet<?> packet);

    // Falling blocks can bypass ServerChunkCache. Queue before reading the tracker
    // and let Immersive Portals select the dimension on the level thread.
    @Inject(method = "broadcast", at = @At("HEAD"), cancellable = true)
    private void tessellate$directBroadcast(Entity entity, Packet<?> packet, CallbackInfo ci) {
        if (!PortalPackets.shouldDefer()) return;
        // FallingBlockEntity discards itself immediately after its landing packet.
        // Requeue the position for the normal chunk watcher flush. This uses the
        // latest state and doesn't rely on a tracker that may already be gone.
        if (entity instanceof FallingBlockEntity && packet instanceof ClientboundBlockUpdatePacket update) {
            var pos = update.getPos().immutable();
            PortalPackets.defer(() -> level.getChunkSource().blockChanged(pos));
        } else {
            PortalPackets.defer(() -> {
                if (!entity.isRemoved() && entity.level() == level) broadcast(entity, packet);
            });
        }
        ci.cancel();
    }

    @Inject(method = "broadcastAndSend", at = @At("HEAD"), cancellable = true)
    private void tessellate$directBroadcastAndSend(Entity entity, Packet<?> packet, CallbackInfo ci) {
        if (!PortalPackets.shouldDefer()) return;
        PortalPackets.defer(() -> {
            if (!entity.isRemoved() && entity.level() == level) broadcastAndSend(entity, packet);
        });
        ci.cancel();
    }
}
