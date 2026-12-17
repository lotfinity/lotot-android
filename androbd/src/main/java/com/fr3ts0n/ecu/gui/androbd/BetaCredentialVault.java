package com.fr3ts0n.ecu.gui.androbd;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** App-private Android Keystore AES-GCM envelope. Never export the key or persist plaintext. */
final class BetaCredentialVault {
    private static final byte[] MAGIC = {0x4c,0x54,0x41,0x49,0x01};
    private static final int IV_SIZE=12, TAG_BITS=128, MAX_PLAIN=4096;
    private static final String PROVIDER="AndroidKeyStore";
    private final AtomicFile file;
    private final String alias;
    private final byte[] aad;
    BetaCredentialVault(Context context,String purpose) {
        if(!purpose.matches("[a-z0-9-]{1,64}"))throw new IllegalArgumentException("purpose");
        Context c=context.getApplicationContext();
        alias=c.getPackageName()+"."+purpose+".aes.v1";
        file=new AtomicFile(new File(c.getNoBackupFilesDir(),purpose+".enc"));
        aad=("lototi-vault:v1:"+alias).getBytes(StandardCharsets.UTF_8);
    }
    private KeyStore store()throws Exception {
        KeyStore s=KeyStore.getInstance(PROVIDER);s.load(null);return s;
    }
    private SecretKey key(boolean create)throws Exception {
        KeyStore s=store();
        java.security.Key k=s.getKey(alias,null);
        if(k instanceof SecretKey)return (SecretKey)k;
        if(k!=null||!create)throw new IOException("Credential key unavailable");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,PROVIDER);
        g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).setRandomizedEncryptionRequired(true).setUserAuthenticationRequired(false).build());
        return g.generateKey();
    }
    synchronized void write(byte[] plaintext)throws Exception {
        if(plaintext==null||plaintext.length==0||plaintext.length>MAX_PLAIN)throw new IOException("Credential size");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key(true));c.updateAAD(aad);
        byte[] iv=c.getIV();if(iv.length!=IV_SIZE)throw new IOException("Credential IV");
        byte[] encrypted=c.doFinal(plaintext);
        FileOutputStream out=file.startWrite();
        try{out.write(MAGIC);out.write(iv);out.write(encrypted);file.finishWrite(out);}
        catch(Exception e){file.failWrite(out);throw e;}
    }
    synchronized byte[] read()throws Exception {
        byte[] data=file.readFully();
        int header=MAGIC.length+IV_SIZE;
        if(data.length<=header+TAG_BITS/8||data.length>header+TAG_BITS/8+MAX_PLAIN||
            !Arrays.equals(MAGIC,Arrays.copyOfRange(data,0,MAGIC.length)))throw new IOException("Credential envelope");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(TAG_BITS,data,MAGIC.length,IV_SIZE));
        c.updateAAD(aad);
        return c.doFinal(data,header,data.length-header);
    }
    synchronized void clear()throws Exception {
        file.delete();store().deleteEntry(alias);
    }
}
