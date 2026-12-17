package com.fr3ts0n.ecu.gui.androbd;

/** Bounded retry interval to avoid hammering an adapter during ignition-off. */
final class LotoTReconnectPolicy {
    private LotoTReconnectPolicy() {}
    static long delayMs(int attempt) {
        return Math.min(30_000L, 2_000L << Math.min(4, Math.max(0, attempt)));
    }
}
