package com.fr3ts0n.ecu.prot.obd;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;
class GuidedCaptureTest {
 @TempDir Path dir;
 @Test void writesSessionAndOperatorMarkers() throws Exception {
  assertTrue(GuidedCapture.start(dir.toFile()));
  assertFalse(GuidedCapture.start(dir.toFile()));
  GuidedCapture.event("TX","0902");GuidedCapture.event("RX","7E8\r>");
  GuidedCapture.event("OPERATOR","engine_started");GuidedCapture.stop("stopped");
  String log=Files.readString(dir.resolve(GuidedCapture.file()));
  assertTrue(log.contains("PHASE\tignition_on_engine_off"));assertTrue(log.contains("TX\t0902"));
  assertTrue(log.contains("RX\t7E8\\r>"));assertTrue(log.contains("OPERATOR\tengine_started"));
  assertTrue(log.contains("END\tstopped"));
 }
}
