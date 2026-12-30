package org.texboobcat.tessellate.neoforge.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.texboobcat.tessellate.region.ClaimChecks;
import org.texboobcat.tessellate.region.RegionWorkers;

// TS-OPAC-02 | OPAC 0.34.1. Enter before ServerData.from/ServerLevelHelper reject workers.
// Run the original filter once, without re-posting NeoForge events to unrelated mods.
@Pseudo
@Mixin(targets = "xaero.pac.common.event.CommonEvents", remap = false)
abstract class OpacProtectionMixin {
    @WrapMethod(method = "onExplosionDetonate")
    private void tessellate$detonate(Level level, Explosion explosion, List<Entity> entities,
                                     List<BlockPos> blocks, Operation<Void> original) {
        ClaimChecks.filter(entities, blocks, (targets, positions) ->
            original.call(level, explosion, targets, positions));
    }

    @WrapMethod(method = "onMobGrief")
    private boolean tessellate$grief(Entity entity, boolean items, Operation<Boolean> original) {
        if (!RegionWorkers.isWorkerThread()) return original.call(entity, items);
        return ClaimChecks.veto(() -> original.call(entity, items));
    }

    @WrapMethod(method = "onEntityDestroyBlock")
    private boolean tessellate$destroy(Level level, BlockPos pos, Entity entity, Operation<Boolean> original) {
        if (!RegionWorkers.isWorkerThread()) return original.call(level, pos, entity);
        BlockPos fixed = pos.immutable();
        return ClaimChecks.veto(() -> original.call(level, fixed, entity));
    }
}
