package org.texboobcat.tessellate.compat.portals;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.texboobcat.tessellate.region.DeferredMainThreadWork;
import org.texboobcat.tessellate.region.RegionWorkers;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PortalPacketsTest {
    @AfterEach
    void stop() {
        RegionWorkers.stop();
        DeferredMainThreadWork.reset();
    }

    @Test
    void onlyPortalWorkerSendsAreReplayedOnceOnMainInOrder() {
        Thread main = Thread.currentThread();
        List<String> delivered = new ArrayList<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        assertFalse(PortalPackets.shouldDefer(true));
        RegionWorkers.start();
        RegionWorkers.submit(() -> {
            assertFalse(PortalPackets.shouldDefer(false));
            assertTrue(PortalPackets.shouldDefer(true));
            for (String kind : List.of("broadcast", "attachment", "broadcastAndSend")) {
                PortalPackets.defer(() -> {
                    assertSame(main, Thread.currentThread());
                    assertFalse(PortalPackets.shouldDefer(true));
                    delivered.add(kind);
                });
            }
        }, failure::set);
        RegionWorkers.awaitIdle();
        assertNull(failure.get());
        assertTrue(delivered.isEmpty());
        DeferredMainThreadWork.drain();
        DeferredMainThreadWork.drain();
        assertEquals(List.of("broadcast", "attachment", "broadcastAndSend"), delivered);
        assertEquals(0, DeferredMainThreadWork.pendingCount());
    }
}
