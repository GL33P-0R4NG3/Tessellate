package org.texboobcat.tessellate.neoforge.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.texboobcat.tessellate.region.ThreadLocalRandomSource;

// TS-SEPALS-01 | Sepals 1.0.15 shares this generator even across unrelated villager brains.
// Replace only its unseeded initializer. Keep Sepals' weights, comparator and task order logic.
@Pseudo
@Mixin(targets = "com.github.cao.awa.sepals.weight.WeightedList$Entry", remap = false)
abstract class SepalsWeightedRandomMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/RandomSource;create()Lnet/minecraft/util/RandomSource;"),
        require = 0, allow = 1)
    private static RandomSource tessellate$perThreadRandom(RandomSource original) {
        return new ThreadLocalRandomSource();
    }
}
