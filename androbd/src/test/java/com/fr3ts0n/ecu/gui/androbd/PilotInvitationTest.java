package com.fr3ts0n.ecu.gui.androbd;
import org.junit.Test;
import static org.junit.Assert.*;
public class PilotInvitationTest {
    private final String code="A".repeat(43);
    private final String origin="https://lototi.lotfinity.tech/beta/activate";
    @Test public void exactHttpsFragmentOnly(){
        assertEquals(code,PilotInvitation.parse(origin+"#"+code));
        for(String bad:new String[]{null,origin,origin+"#short",origin+"?code="+code,origin+"?x=1#"+code,
            "http://lototi.lotfinity.tech/beta/activate#"+code,"https://lototi.lotfinity.tech.evil.test/beta/activate#"+code,
            "https://evil@lototi.lotfinity.tech/beta/activate#"+code,"https://lototi.lotfinity.tech:443/beta/activate#"+code,
            "https://lototi.lotfinity.tech/beta/welcome#"+code,origin+"#"+code+"%20"})assertNull(bad,PilotInvitation.parse(bad));
    }
}
