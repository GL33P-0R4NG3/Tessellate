package org.texboobcat.tessellate.region;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SepalsRandomTest {
    // TS-SEPALS-01 | All workers share one wrapper, as in WeightedList.Entry.random.
    // Seed before the rendezvous so a single shared generator fails deterministically.
    @Test
    @Timeout(20)
    void concurrentVillagerWeightsUseIndependentStreams() throws Exception {
        RandomSource shared = new ThreadLocalRandomSource();
        shared.setSeed(100);
        int workers = 6;
        var ready = new CyclicBarrier(workers);
        var results = new ArrayList<Future<?>>();
        try (var pool = Executors.newFixedThreadPool(workers)) {
            for (int i = 0; i < workers; i++) {
                int seed = i + 1;
                results.add(pool.submit(() -> {
                    RandomSource reference = RandomSource.createNewThreadLocalInstance();
                    reference.setSeed(seed);
                    shared.setSeed(seed);
                    ready.await(5, TimeUnit.SECONDS);
                    for (int draw = 0; draw < 10000; draw++) {
                        assertEquals(reference.nextFloat(), shared.nextFloat());
                    }
                    return null;
                }));
            }
            for (var result : results) result.get();
        }
        RandomSource owner = RandomSource.createNewThreadLocalInstance();
        owner.setSeed(100);
        assertEquals(owner.nextFloat(), shared.nextFloat());
    }
}
