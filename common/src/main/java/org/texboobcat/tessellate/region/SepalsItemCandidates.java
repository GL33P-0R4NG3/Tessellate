package org.texboobcat.tessellate.region;

import net.minecraft.world.entity.item.ItemEntity;

import java.util.List;

// TS-SEPALS-02 | In Sepals 1.0.15 setEntities and entities are adjacent calls.
// Detach before any merge callback so a nested query cannot alter an active iteration.
public final class SepalsItemCandidates {
    private static final ThreadLocal<List<ItemEntity>> NEXT = new ThreadLocal<>();

    private SepalsItemCandidates() {}

    public static void offer(List<ItemEntity> nearby) {
        NEXT.set(nearby);
    }

    public static List<ItemEntity> take() {
        List<ItemEntity> items = NEXT.get();
        NEXT.remove();
        return items == null ? List.of() : items;
    }
}
