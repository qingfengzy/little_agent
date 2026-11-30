package org.example.littleagent.wecom.attachment;

import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class WeComFileCrypto {

    private WeComFileCrypto() {
    }

    public static byte[] decrypt(byte[] encryptedBuffer, String aesKey) {
        try {
            byte[] key = Base64.getDecoder().decode(aesKey);
            Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(key, 0, 16));
            byte[] decrypted = cipher.doFinal(encryptedBuffer);
            return pkcs7Unpad(decrypted);
        } catch (Exception exception) {
            throw new IllegalStateException("企业微信附件解密失败", exception);
        }
    }

    private static byte[] pkcs7Unpad(byte[] data) {
        if (data.length == 0) {
            return data;
        }
        int pad = data[data.length - 1] & 0xFF;
        if (pad <= 0 || pad > 32 || pad > data.length) {
            return data;
        }
        int newLength = data.length - pad;
        byte[] result = new byte[newLength];
        System.arraycopy(data, 0, result, 0, newLength);
        return result;
    }
}
