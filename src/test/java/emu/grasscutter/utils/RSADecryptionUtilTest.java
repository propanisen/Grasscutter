package emu.grasscutter.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import javax.crypto.Cipher;
import org.junit.jupiter.api.Test;

class RSADecryptionUtilTest {
    /** The Android 7.2 client encrypts the account password with the signing key's public half. */
    @Test
    void decryptsPasswordEncryptedWithSigningKey() throws Exception {
        var factory = KeyFactory.getInstance("RSA");
        var privateKey =
                (RSAPrivateCrtKey)
                        factory.generatePrivate(
                                new PKCS8EncodedKeySpec(
                                        FileUtils.readResource("/keys/SigningKey.der")));
        PublicKey publicKey =
                factory.generatePublic(
                        new RSAPublicKeySpec(
                                privateKey.getModulus(), privateKey.getPublicExponent()));

        var cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, publicKey);
        var encrypted =
                Base64.getEncoder()
                        .encodeToString(cipher.doFinal("hunter2".getBytes(StandardCharsets.UTF_8)));

        assertEquals("hunter2", RSADecryptionUtil.decrypt(encrypted));
    }
}
