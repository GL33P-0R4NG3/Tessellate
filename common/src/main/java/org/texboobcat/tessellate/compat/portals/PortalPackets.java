package org.texboobcat.tessellate.compat.portals;

// TS-PORTAL-02 | See PATCHES.md for scope, tests and retirement criteria.

import org.texboobcat.tessellate.compat.patch.ModEnvironment;
import org.texboobcat.tessellate.region.DeferredMainThreadWork;
import org.texboobcat.tessellate.region.MainThreadBoundaries;
import org.texboobcat.tessellate.region.RegionWorkers;

/** Immersive Portals Revamped sets its dimension redirect on the level thread. */
public final class PortalPackets {
    private static final class Installed {
        static final boolean REVAMPED = ModEnvironment.modVersion("ip_aeronautics").isPresent();
    }

    private PortalPackets() {
    }

    public static boolean installed() {
        return Installed.REVAMPED;
    }

    public static boolean shouldDefer() {
        return shouldDefer(installed());
    }

    static boolean shouldDefer(boolean installed) {
        return installed && RegionWorkers.isWorkerThread();
    }

    // Only the sending region needs to finish. A global drain would stall unrelated regions
    // every time an entity swings or changes equipment.
    public static void defer(Runnable send) {
        DeferredMainThreadWork.defer(MainThreadBoundaries.Boundary.CHUNK_PLAYER_BROADCASTS, send);
    }
}
