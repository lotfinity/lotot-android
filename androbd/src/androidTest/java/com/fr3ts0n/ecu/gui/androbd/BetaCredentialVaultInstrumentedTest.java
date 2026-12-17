package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.security.KeyStore;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import android.security.keystore.KeyInfo;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class BetaCredentialVaultInstrumentedTest {
    @Test public void encryptedRoundTripTamperAndMissingKey()throws Exception {
        Context c=ApplicationProvider.getApplicationContext();
        String purpose="beta-ai-fixture-"+java.util.UUID.randomUUID().toString();
        BetaCredentialVault v=new BetaCredentialVault(c,purpose);
        File f=new File(c.getNoBackupFilesDir(),purpose+".enc");
        byte[] marker="SYNTHETIC-VAULT-TEST-NOT-A-CREDENTIAL".getBytes(StandardCharsets.UTF_8);
        try{
            v.write(marker);
            assertArrayEquals(marker,v.read());
            byte[] first=java.nio.file.Files.readAllBytes(f.toPath());
            assertFalse(new String(first,StandardCharsets.ISO_8859_1).contains(new String(marker,StandardCharsets.UTF_8)));
            v.write(marker);
            byte[] second=java.nio.file.Files.readAllBytes(f.toPath());
            assertFalse(Arrays.equals(first,second));
            String alias=c.getPackageName()+"."+purpose+".aes.v1";
            KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
            SecretKey key=(SecretKey)ks.getKey(alias,null);
            assertNotNull(key);assertNull(key.getEncoded());
            KeyInfo info=(KeyInfo)SecretKeyFactory.getInstance(key.getAlgorithm(),"AndroidKeyStore").getKeySpec(key,KeyInfo.class);
            android.util.Log.i("LoToTiVaultTest","hardware-backed="+info.isInsideSecureHardware());
            try(RandomAccessFile r=new RandomAccessFile(f,"rw")){
                r.seek(r.length()-1);int b=r.read();r.seek(r.length()-1);r.write(b^1);
            }
            try{v.read();fail("Tampered data accepted");}catch(Exception expected){}
            v.write(marker);ks.deleteEntry(alias);
            try{v.read();fail("Missing key accepted");}catch(Exception expected){}
            assertFalse(ks.containsAlias(alias));
        }finally{v.clear();}
        assertFalse(f.exists());
    }
}
