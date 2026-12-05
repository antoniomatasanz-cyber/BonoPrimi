package com.bonoprimi;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PinManager {
    private static final String PREFERENCES = "access_pin";
    private static final String SALT_KEY = "salt";
    private static final String HASH_KEY = "hash";
    private static final int ITERATIONS = 120000;
    private static final int KEY_LENGTH = 256;
    private final SharedPreferences preferences;

    public PinManager(Context context) {
        preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    public boolean hasPin() {
        return preferences.contains(SALT_KEY) && preferences.contains(HASH_KEY);
    }

    public void setPin(String pin) throws GeneralSecurityException {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        byte[] hash = derive(pin, salt);
        preferences.edit()
                .putString(SALT_KEY, Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(HASH_KEY, Base64.encodeToString(hash, Base64.NO_WRAP))
                .apply();
    }

    public boolean verify(String pin) throws GeneralSecurityException {
        String encodedSalt = preferences.getString(SALT_KEY, null);
        String encodedHash = preferences.getString(HASH_KEY, null);
        if (encodedSalt == null || encodedHash == null) {
            return false;
        }
        byte[] salt = Base64.decode(encodedSalt, Base64.NO_WRAP);
        byte[] expected = Base64.decode(encodedHash, Base64.NO_WRAP);
        byte[] actual = derive(pin, salt);
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] derive(String pin, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();
        } finally {
            spec.clearPassword();
        }
    }
}
