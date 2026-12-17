package com.fr3ts0n.ecu.gui.androbd;
import org.junit.Test;
import java.util.Set;
import static org.junit.Assert.assertEquals;
public class EcuSelectionPolicyTest {
 @Test public void audiEngineWins(){assertEquals(0x7E8,EcuSelectionPolicy.automatic(Set.of(0x7E9,0x7E8)));}
 @Test public void extendedEngineWins(){assertEquals(0x18DAF110,EcuSelectionPolicy.automatic(Set.of(0x18DAF121,0x18DAF110)));}
 @Test public void legacyEngineWins(){assertEquals(0x10,EcuSelectionPolicy.automatic(Set.of(0x12,0x10)));}
 @Test public void unknownNeverGuesses(){assertEquals(0,EcuSelectionPolicy.automatic(Set.of(0x7E9,0x7EA)));}
 @Test public void singleRemainsUnfiltered(){assertEquals(0,EcuSelectionPolicy.automatic(Set.of(0x7E8)));}
 @Test public void emptyRemainsUnfiltered(){assertEquals(0,EcuSelectionPolicy.automatic(Set.of()));}
}
