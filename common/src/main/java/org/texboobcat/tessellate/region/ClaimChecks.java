package org.texboobcat.tessellate.region;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;

// TS-OPAC-02 | Only OPAC reads its live permissions. Workers wait through Tessellate's
// existing gate/batch protocol. Never assume a refused request has stopped running.
public final class ClaimChecks {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final AtomicLong FAILURES = new AtomicLong();

    private ClaimChecks() {}

    // OPAC returns true to veto an action. No answer is never permission.
    public static boolean veto(BooleanSupplier check) {
        if (!RegionWorkers.isWorkerThread()) return check.getAsBoolean();
        try {
            Boolean result = MainThreadCalls.ask(check::getAsBoolean);
            if (result != null) return result;
            warn(null);
        } catch (RuntimeException failure) {
            warn(failure);
        }
        return true;
    }

    private static void warn(Throwable failure) {
        long n = FAILURES.incrementAndGet();
        if ((n & (n - 1)) == 0) {
            LOGGER.warn("TS-OPAC-02: denied protection request after refusal or failure (total {})", n, failure);
        }
    }

    public static <E, B> void filter(List<E> entities, List<B> blocks,
                                    BiConsumer<List<E>, List<B>> opac) {
        if (!RegionWorkers.isWorkerThread()) {
            opac.accept(entities, blocks);
            return;
        }
        // OPAC removes entries in place. A late reply must never modify the live event.
        List<E> checkedEntities = new ArrayList<>(entities);
        List<B> checkedBlocks = new ArrayList<>(blocks);
        boolean denied = veto(() -> {
            opac.accept(checkedEntities, checkedBlocks);
            return false;
        });
        entities.clear();
        blocks.clear();
        if (!denied) {
            entities.addAll(checkedEntities);
            blocks.addAll(checkedBlocks);
        }
    }
}
