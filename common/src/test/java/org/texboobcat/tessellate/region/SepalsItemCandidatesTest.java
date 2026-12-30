package org.texboobcat.tessellate.region;

import net.minecraft.world.entity.item.ItemEntity;
import org.junit.jupiter.api.Test;
import org.texboobcat.tessellate.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SepalsItemCandidatesTest {
    @Test
    void workersConsumeOnlyTheirOwnQueryOnce() {
        Config.reset();
        Config.workerThreads = 4;
        RegionWorkers.start();
        try {
            CyclicBarrier barrier = new CyclicBarrier(4);
            Runnable task = () -> {
                assertTrue(RegionWorkers.isWorkerThread());
                List<ItemEntity> local = new ArrayList<>();
                SepalsItemCandidates.offer(local);
                try {
                    barrier.await(10, TimeUnit.SECONDS);
                } catch (Exception ex) {
                    throw new AssertionError(ex);
                }
                assertSame(local, SepalsItemCandidates.take());
                assertNotSame(local, SepalsItemCandidates.take());
                assertTrue(SepalsItemCandidates.take().isEmpty());
            };
            RegionWorkers.runAllAndWait(List.of(task, task, task, task));
        } finally {
            RegionWorkers.stop();
            Config.reset();
        }
    }
}
