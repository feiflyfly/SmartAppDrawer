package com.zhao.appdrawer;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Hardware-backed Android Keystore AES-256-GCM storage for sensitive API keys.
 * Lives in a dedicated SharedPreferences file ("appdrawer_secrets") excluded from cloud backup.
 */
public final class SecretStore {
    private static final String PREF_NAME = "appdrawer_secrets";
    private static final String KEY_ALIAS = "appdrawer_aes_master_v2";
    private static final String PREF_ENC_KEY = "ai_key_enc";
    private static final String PREF_ENC_IV = "ai_key_iv";
    private static final int GCM_TAG_BITS = 128;

    private final SharedPreferences prefs;

    public SecretStore(Context ctx) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public boolean saveApiKey(String plainKey) {
        String clean = plainKey == null ? "" : plainKey.trim();
        if (clean.isEmpty()) {
            prefs.edit().remove(PREF_ENC_KEY).remove(PREF_ENC_IV).apply();
            return true;
        }
        try {
            SecretKey key = getOrCreateKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            byte[] iv = cipher.getIV();
            byte[] enc = cipher.doFinal(clean.getBytes(StandardCharsets.UTF_8));
            prefs.edit()
                    .putString(PREF_ENC_KEY, Base64.encodeToString(enc, Base64.NO_WRAP))
                    .putString(PREF_ENC_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                    .apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public String loadApiKey() {
        String encB64 = prefs.getString(PREF_ENC_KEY, null);
        String ivB64 = prefs.getString(PREF_ENC_IV, null);
        if (encB64 == null || ivB64 == null) return "";
        try {
            SecretKey key = getOrCreateKey();
            byte[] enc = Base64.decode(encB64, Base64.NO_WRAP);
            byte[] iv = Base64.decode(ivB64, Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(enc), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public boolean hasApiKey() {
        return prefs.contains(PREF_ENC_KEY) && prefs.contains(PREF_ENC_IV);
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }
}
