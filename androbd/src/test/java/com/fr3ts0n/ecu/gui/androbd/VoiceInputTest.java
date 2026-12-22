package com.fr3ts0n.ecu.gui.androbd;
import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
public class VoiceInputTest {
 @Test public void languagesAndIds(){assertEquals("fr-FR",VoiceInput.language("fr"));assertEquals("ar-DZ",VoiceInput.language("ar-DZ"));assertEquals("en-US",VoiceInput.language("en"));assertFalse(VoiceInput.validId("../x"));assertTrue(VoiceInput.validId("v123_abc"));}
 @Test public void boundedWav(){byte[] a=ServerVoiceInput.wav(new byte[]{1,2,3,4},4);assertEquals(48,a.length);ByteBuffer b=ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);assertEquals("RIFF",new String(a,0,4,StandardCharsets.US_ASCII));assertEquals(40,b.getInt(4));assertEquals(16000,b.getInt(24));assertEquals(4,b.getInt(40));assertEquals(1,a[44]);}
}
