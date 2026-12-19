package com.bonoprimi;

import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;

import androidx.biometric.BiometricPrompt;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

public final class BiometricKeyManager {
    private static final String KEY_ALIAS = "bonoprimi_biometric_unlock";
    private static final String TRANSFORMATION = "AES/CBC/PKCS7Padding";
    private static final byte[] VERIFICATION_DATA = new byte[]{1, 2, 3, 4};

    public BiometricPrompt.CryptoObject createCryptoObject()
            throws GeneralSecurityException, IOException {
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                SecretKey key = getOrCreateKey();
                Cipher cipher = Cipher.getInstance(TRANSFORMATION);
                cipher.init(Cipher.ENCRYPT_MODE, key);
                return new BiometricPrompt.CryptoObject(cipher);
            } catch (KeyPermanentlyInvalidatedException exception) {
                deleteKey();
                if (attempt == 1) {
                    throw exception;
                }
            }
        }
        throw new GeneralSecurityException("No se pudo inicializar la clave biométrica");
    }

    public void verifyCryptoObject(BiometricPrompt.CryptoObject cryptoObject)
            throws GeneralSecurityException {
        if (cryptoObject == null || cryptoObject.getCipher() == null) {
            throw new GeneralSecurityException("El resultado no contiene un CryptoObject válido");
        }
        cryptoObject.getCipher().doFinal(VERIFICATION_DATA);
    }

    private SecretKey getOrCreateKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        java.security.Key existingKey = keyStore.getKey(KEY_ALIAS, null);
        if (existingKey instanceof SecretKey) {
            return (SecretKey) existingKey;
        }
        if (existingKey != null) {
            keyStore.deleteEntry(KEY_ALIAS);
        }

        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_CBC)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_PKCS7)
                .setUserAuthenticationRequired(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setInvalidatedByBiometricEnrollment(true);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        }

        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        keyGenerator.init(builder.build());
        return keyGenerator.generateKey();
    }

    private void deleteKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        keyStore.deleteEntry(KEY_ALIAS);
    }
}
