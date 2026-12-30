package org.texboobcat.tessellate.compat.portals;

// TS-PORTAL-03 | See PATCHES.md for scope, tests and retirement criteria.

import java.util.ArrayDeque;
import java.util.function.Consumer;

/**
 * Portal cleanup can queue more work through synchronous neighbour callbacks.
 * Only touch the mod's pending maps on the server thread, outside their iteration.
 */
public final class PortalCleanup {
    private final ArrayDeque<Runnable> later = new ArrayDeque<>();
    private boolean iterating;

    public void request(boolean onServer, Consumer<Runnable> schedule, Runnable add) {
        if (!onServer) {
            // Server tasks can also be pumped from inside a chunk load during cleanup.
            schedule.accept(() -> onServer(add));
        } else {
            onServer(add);
        }
    }

    private void onServer(Runnable add) {
        if (iterating) {
            later.addLast(add);
        } else {
            add.run();
        }
    }

    public void process(Runnable checks) {
        if (iterating) {
            return;
        }
        iterating = true;
        try {
            checks.run();
        } finally {
            iterating = false;
            while (!later.isEmpty()) {
                later.removeFirst().run();
            }
        }
    }

    /** Implemented by portal entities, including custom Nether and Aether subclasses. */
    public interface LocalPortal {
        boolean tessellate$isLocalPortal();
    }
}
