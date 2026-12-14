package cn.zhilian.hub.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.security.*;
import java.util.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.io.IOException;
import static java.nio.charset.StandardCharsets.UTF_8;

@Component
public class Secrets {
    private final SecureRandom rng = new SecureRandom();
    private final SecretKeySpec key;
    private final SecretKeySpec signingKey;
    public Secrets(@Value("${hub.secret}") String secret) {
        if(secret.isBlank()) secret=localSecret();
        if(secret.length()<32) throw new IllegalArgumentException("HUB_SECRET 至少 32 字符");
        key = new SecretKeySpec(hash("aes:"+secret),"AES");
        signingKey = new SecretKeySpec(hash("jwt:"+secret),"HmacSHA256");
    }
    SecretKeySpec signingKey() { return signingKey; }

    private String localSecret() {
        Path file=Path.of(".hub-master.key");
        try {
            if(Files.notExists(file)) Files.writeString(file,random(48),StandardOpenOption.CREATE_NEW);
            return Files.readString(file).trim();
        } catch(IOException e) {
            throw new IllegalStateException("无法读取或创建 .hub-master.key，可设置环境变量 HUB_SECRET",e);
        }
    }
    static byte[] hash(String s) {
        try { return MessageDigest.getInstance("SHA-256").digest(s.getBytes(UTF_8)); }
        catch(GeneralSecurityException e){ throw new IllegalStateException(e); }
    }
    public static String digest(String s) { return HexFormat.of().formatHex(hash(s)); }
    public String random(int size) {
        byte[] bytes = new byte[size];
        rng.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    public String encrypt(String s) {
        try {
            byte[] iv=new byte[12];
            rng.nextBytes(iv);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(128,iv));
            byte[] data=cipher.doFinal(s.getBytes(UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(12+data.length).put(iv).put(data).array());
        } catch(GeneralSecurityException e) { throw new IllegalStateException(e); }
    }
    public String decrypt(String encoded) {
        try {
            byte[] data=Base64.getDecoder().decode(encoded);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,data,0,12));
            return new String(cipher.doFinal(data,12,data.length-12),UTF_8);
        } catch(GeneralSecurityException e) { throw new IllegalStateException("密钥解密失败"); }
    }
}
