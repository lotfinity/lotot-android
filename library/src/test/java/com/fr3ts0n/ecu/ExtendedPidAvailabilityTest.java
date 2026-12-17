package com.fr3ts0n.ecu;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ExtendedPidAvailabilityTest {
    @Test void recordedUnavailableAndRecovery() {
        EcuDataItems items = com.fr3ts0n.ecu.prot.obd.ObdProt.dataItems;
        for (int pid : new int[]{0x65,0x66,0x67,0x68,0x69,0x6A,0x6B,0x6C,0x6E,0x6F,0x70,0x71,0x72,0x73,0x74,0x75,0x76,0x77,0x78,0x79,0x7A,0x7B,0x7C,0x83}) {
            assertTrue(items.updateDataItems(1,pid,new char[]{0}) >= 60000);
            for (EcuDataItem item : items.getPidDataItems(1,pid))
                if (EcuDataItems.supportBit(item)>=0) {
                    assertEquals("not_supported",item.availability);
                    assertEquals(0,item.updatedAt);
                }
        }
        assertTrue(items.updateDataItems(1,0x6D,new char[]{0x0E,0x38,0x0E,0x10}) >= 15000);
        for (EcuDataItem item : items.getPidDataItems(1,0x6D)) {
            assertEquals("short_payload",item.availability); assertEquals(0,item.updatedAt);
        }
        items.updateDataItems(1,0x66,new char[]{1,1,0,0,0});
        assertEquals("measured",items.getPidDataItems(1,0x66).get(0).availability);
        assertEquals("not_supported",items.getPidDataItems(1,0x66).get(1).availability);
        items.updateDataItems(1,0x66,new char[]{3,1,0,2,0});
        assertEquals("measured",items.getPidDataItems(1,0x66).get(1).availability);
        items.updateDataItems(1,0x70,new char[]{4,0,0,0,0,0,0,0,0,2});
        assertEquals("measured",items.getPidDataItems(1,0x70).get(4).availability);
    }
}
