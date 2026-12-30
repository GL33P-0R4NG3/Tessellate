package org.texboobcat.tessellate.compat.portals;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PortalScanBatchTest {
    private final PortalScanBatch batch = new PortalScanBatch();
    private final List<String> events = new ArrayList<>();

    @Test
    void scansLatePortalsOncePerLevelBeforeMovementIsReplaced() {
        var pending = new ArrayList<String>();
        // Level post has already consumed the first portal. Two more tick during replay.
        events.add("normal");
        pending.add("cow");
        batch.request("nether", () -> {
            events.addAll(pending);
            pending.clear();
        });
        pending.add("item");
        batch.request("nether", () -> fail("duplicate scan"));
        batch.request("overworld", () -> events.add("skeleton"));
        assertEquals(List.of("normal"), events);
        batch.finish(true);
        batch.finish(true);
        assertEquals(List.of("normal", "cow", "item", "skeleton"), events);
        assertTrue(pending.isEmpty());
    }

    @Test
    void neverReplaysUnsafeOrAbortedWorkOnAnotherTick() {
        batch.request("overworld", () -> fail("unsafe scan"));
        batch.finish(false);
        batch.finish(true);
        batch.request("overworld", () -> { throw new IllegalStateException(); });
        assertThrows(IllegalStateException.class, () -> batch.finish(true));
        batch.request("overworld", () -> events.add("new tick"));
        batch.finish(true);
        assertEquals(List.of("new tick"), events);
    }

    @Test
    void nestedScanCannotRepeatTheSameLevel() {
        batch.request("nether", () -> {
            events.add("nether");
            batch.request("nether", () -> fail("nested request"));
            batch.finish(true);
        });
        batch.finish(true);
        assertEquals(List.of("nether"), events);
    }
}
