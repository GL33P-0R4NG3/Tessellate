package org.texboobcat.tessellate.compat.portals;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class PortalCleanupTest {
    private final PortalCleanup cleanup = new PortalCleanup();
    private final Queue<Runnable> server = new ConcurrentLinkedQueue<>();

    @Test
    void clearingOneFrameCanScheduleItsNeighboursAndAnotherDimension() {
        var pending = new LinkedHashMap<String, List<Integer>>();
        pending.put("overworld", List.of(1));
        pending.put("nether", List.of(2));
        var blocks = new LinkedHashMap<Integer, String>();
        blocks.put(1, "first");
        blocks.put(2, "second");
        var checked = new ArrayList<Integer>();
        cleanup.process(() -> {
            for (var entry : pending.entrySet()) {
                var it = blocks.entrySet().iterator();
                while (it.hasNext()) {
                    int block = it.next().getKey();
                    it.remove();
                    checked.add(block);
                    cleanup.request(true, server::add, () -> blocks.put(block + 2, "neighbour"));
                    cleanup.request(true, server::add, () -> pending.put("aether", List.of(3)));
                }
            }
        });
        assertEquals(List.of(1, 2), checked);
        assertEquals(List.of(3, 4), List.copyOf(blocks.keySet()));
        assertTrue(pending.containsKey("aether"));
    }

    @Test
    void workerRequestsPumpedDuringCleanupStillWaitForIterationToEnd() throws Exception {
        Thread owner = Thread.currentThread();
        var pending = new LinkedHashMap<Integer, Thread>();
        try (var workers = Executors.newFixedThreadPool(6)) {
            for (int i = 0; i < 128; i++) {
                int key = i;
                workers.execute(() -> cleanup.request(false, server::add,
                    () -> pending.put(key, Thread.currentThread())));
            }
        }
        assertEquals(128, server.size());
        cleanup.process(() -> {
            while (!server.isEmpty()) {
                server.remove().run();
            }
            assertTrue(pending.isEmpty());
        });
        assertEquals(128, pending.size());
        pending.values().forEach(thread -> assertSame(owner, thread));
    }

    @Test
    void exceptionsDoNotLeaveTheQueueLockedOrHideTheOriginalFailure() {
        var order = new ArrayList<Integer>();
        assertThrows(IllegalStateException.class, () -> cleanup.process(() -> {
            cleanup.request(true, server::add, () -> order.add(1));
            throw new IllegalStateException();
        }));
        cleanup.request(true, server::add, () -> order.add(2));
        assertEquals(List.of(1, 2), order);
    }
}
