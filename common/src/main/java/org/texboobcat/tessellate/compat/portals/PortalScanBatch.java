package org.texboobcat.tessellate.compat.portals;

import java.util.LinkedHashMap;
import java.util.Map;

// TS-PORTAL-05 | One native scan per affected level, after all deferred portals have ticked.
// Only the server thread owns a batch. Never carry a level or a crossing into another drain.
public final class PortalScanBatch {
    private final Map<Object, Runnable> levels = new LinkedHashMap<>();
    private boolean scanning;

    public void request(Object level, Runnable scan) {
        if (!scanning) {
            levels.putIfAbsent(level, scan);
        }
    }

    public void finish(boolean idle) {
        if (levels.isEmpty() || scanning) {
            return;
        }
        scanning = true;
        try {
            if (idle) {
                for (Runnable scan : levels.values()) {
                    scan.run();
                }
            }
        } finally {
            levels.clear();
            scanning = false;
        }
    }
}
