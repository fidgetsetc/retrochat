package scr.s73.retrochat;

import javax.crypto.*;
import javax.crypto.spec.*;

/** PBKDF2-SHA256, AES-256-CBC, HMAC-SHA256. Must match the iOS code in main.m. */
class Crypt {
    static byte[] hmac(byte[] key, byte[] data) throws Exception {
        Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key, "HmacSHA256")); return m.doFinal(data);
    }
    /** 64 bytes: AES key then MAC key. Written out because old Android lacks a PBKDF2 factory. */
    static byte[] derive(String password, byte[] salt, int rounds) throws Exception {
        Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(password.getBytes("UTF-8"), "HmacSHA256"));
        byte[] out = new byte[64];
        for (int block=1; block<=2; block++) {
            m.update(salt);
            byte[] u = m.doFinal(new byte[]{0,0,0,(byte)block}), t = u.clone();
            for (int i=1;i<rounds;i++) { u = m.doFinal(u); for (int j=0;j<32;j++) t[j] ^= u[j]; }
            System.arraycopy(t, 0, out, (block-1)*32, 32);
        }
        return out;
    }
    static byte[] aes(int mode, byte[] keys, byte[] iv, byte[] data) throws Exception {
        Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
        c.init(mode, new SecretKeySpec(keys, 0, 32, "AES"), new IvParameterSpec(iv));
        return c.doFinal(data);
    }
    static byte[] tag(byte[] keys, byte[] salt, byte[] iv, byte[] data) throws Exception {
        byte[] all = new byte[salt.length+iv.length+data.length];
        System.arraycopy(salt,0,all,0,salt.length); System.arraycopy(iv,0,all,salt.length,iv.length);
        System.arraycopy(data,0,all,salt.length+iv.length,data.length);
        byte[] key = new byte[32]; System.arraycopy(keys,32,key,0,32);
        return hmac(key, all);
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(String.format("%02x", x & 255)); return s.toString(); }
    static byte[] unhex(String s) {
        byte[] b = new byte[s.length()/2];
        for (int i=0;i<b.length;i++) b[i] = (byte)Integer.parseInt(s.substring(i*2,i*2+2), 16);
        return b;
    }
}
