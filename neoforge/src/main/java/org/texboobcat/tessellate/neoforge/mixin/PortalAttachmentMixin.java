package org.texboobcat.tessellate.neoforge.mixin;

// TS-PORTAL-02 | See PATCHES.md for scope, tests and retirement criteria.

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentSync;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.texboobcat.tessellate.compat.portals.PortalPackets;

@Mixin(value = AttachmentSync.class, remap = false)
abstract class PortalAttachmentMixin {
    // After NeoForge filters out unsynced types and client levels, before it collects viewers.
    @Inject(method = "syncEntityUpdate", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;getChunkSource()Lnet/minecraft/server/level/ServerChunkCache;"),
        cancellable = true)
    private static void tessellate$portalAttachment(Entity entity, AttachmentType<?> type, CallbackInfo ci) {
        if (PortalPackets.shouldDefer()) {
            Level level = entity.level();
            PortalPackets.defer(() -> {
                if (!entity.isRemoved() && entity.level() == level) {
                    AttachmentSync.syncEntityUpdate(entity, type);
                }
            });
            ci.cancel();
        }
    }
}
