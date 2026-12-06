package com.fr3ts0n.ecu.prot.obd;

import com.fr3ts0n.ecu.ObdPid;

import org.junit.jupiter.api.Test;

import java.util.Vector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ObdProtPriorityTest
{
    @Test
    void realtimeBreaksTiesWithoutStarvingOlderNormalPid()
    {
        long now = 10_000L;
        ObdPid normal = new ObdPid(0x05);
        ObdPid rpm = new ObdPid(ObdProt.PID_ENGINE_RPM);
        ObdPid speed = new ObdPid(ObdProt.PID_VEHICLE_SPEED);
        Vector<ObdPid> pids = new Vector<>();
        pids.add(normal);
        pids.add(rpm);
        pids.add(speed);

        ObdPid first = ObdProt.selectNextPid(pids, now, true);
        assertSame(speed, first);
        assertEquals(now + ObdProt.SPEED_POLL_INTERVAL_MS, speed.getNextRequest());

        ObdPid second = ObdProt.selectNextPid(pids, now + 1L, true);
        assertSame(rpm, second);
        assertEquals(now + 1L + ObdProt.RPM_POLL_INTERVAL_MS, rpm.getNextRequest());

        ObdPid third = ObdProt.selectNextPid(pids, now + 2L, true);
        assertSame(normal, third);

        // Older normal deadline wins even when speed is due.
        ObdPid fourth = ObdProt.selectNextPid(pids,
                now + ObdProt.SPEED_POLL_INTERVAL_MS, true);
        assertSame(normal, fourth);
    }

    @Test
    void slowAdapterDoesNotStarveAnyPid()
    {
        Vector<ObdPid> pids = new Vector<>();
        pids.add(new ObdPid(ObdProt.PID_VEHICLE_SPEED));
        pids.add(new ObdPid(ObdProt.PID_ENGINE_RPM));
        pids.add(new ObdPid(0x05));
        pids.add(new ObdPid(0x04));
        pids.add(new ObdPid(0x42));
        java.util.Map<Integer, Integer> counts = new java.util.HashMap<>();
        long now = 10000;
        for (int i = 0; i < 100; i++)
        {
            ObdPid selected = ObdProt.selectNextPid(pids, now, true);
            counts.merge(selected.intValue(), 1, Integer::sum);
            ObdProt.updatePidDeadlineAfterResponse(selected, now + 250, 0, true);
            now += 250;
        }
        for (ObdPid pid : pids)
            org.junit.jupiter.api.Assertions.assertTrue(counts.getOrDefault(pid.intValue(), 0) >= 10,
                    "Starved PID " + pid);
    }

    @Test
    void responseDoesNotEraseRealtimeDeadline()
    {
        long requestedAt = 20_000L;
        ObdPid speed = new ObdPid(ObdProt.PID_VEHICLE_SPEED);
        speed.setNextRequest(requestedAt + ObdProt.SPEED_POLL_INTERVAL_MS);

        ObdProt.updatePidDeadlineAfterResponse(speed, requestedAt + 10L, 0L, true);

        assertEquals(requestedAt + ObdProt.SPEED_POLL_INTERVAL_MS,
                speed.getNextRequest());
    }
}
