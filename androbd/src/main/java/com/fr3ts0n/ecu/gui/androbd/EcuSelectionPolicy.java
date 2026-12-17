package com.fr3ts0n.ecu.gui.androbd;
import java.util.Set;
/** Select only a discovered engine ECU; unknown multi-module topologies retain broadcast discovery. */
final class EcuSelectionPolicy {
    private EcuSelectionPolicy() {}
    static int automatic(Set<Integer> addresses) {
        if (addresses == null || addresses.size() < 2) return 0;
        for (int engine : new int[]{0x7E8, 0x18DAF110, 0x10}) {
            if (addresses.contains(engine)) return engine;
        }
        return 0;
    }
}
