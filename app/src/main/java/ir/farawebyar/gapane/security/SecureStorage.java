package ir.farawebyar.gapane.security;

import android.content.Context;
import android.util.Base64;
import org.json.JSONArray;
import java.nio.charset.StandardCharsets;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.security.KeyStore;

public class SecureStorage {
    private static final String ALIAS="gapane_sites_key", PREFS="gapane_secure_sites";
    private final Context context;
    public SecureStorage(Context context) { this.context=context.getApplicationContext(); }
    private SecretKey key() throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (!ks.containsAlias(ALIAS)) {
            KeyGenerator kg=KeyGenerator.getInstance("AES","AndroidKeyStore");
            android.security.keystore.KeyGenParameterSpec spec=new android.security.keystore.KeyGenParameterSpec.Builder(ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT|android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).build();
            kg.init(spec); kg.generateKey();
        }
        return (SecretKey)ks.getKey(ALIAS,null);
    }
    public void save(JSONArray sites) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key());
        byte[] encrypted=cipher.doFinal(sites.toString().getBytes(StandardCharsets.UTF_8));
        String value=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+"."+Base64.encodeToString(encrypted,Base64.NO_WRAP);
        context.getSharedPreferences(PREFS,0).edit().putString("data",value).apply();
    }
    public JSONArray load() {
        try {
            String value=context.getSharedPreferences(PREFS,0).getString("data",null);
            if(value==null)return new JSONArray();
            String[] p=value.split("\\.",2);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)));
            return new JSONArray(new String(cipher.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),StandardCharsets.UTF_8));
        } catch(Exception e) { return new JSONArray(); }
    }
}
