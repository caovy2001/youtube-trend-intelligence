package com.example.youtubetrend.publishing.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

@Component
public class YouTubeTokenCipher {
    private final byte[] key;
    private final SecureRandom random=new SecureRandom();
    public YouTubeTokenCipher(@Value("${app.youtube.oauth.encryption-key:}") String encodedKey){
        try{key=encodedKey==null||encodedKey.isBlank()?null:Base64.getDecoder().decode(encodedKey);}
        catch(IllegalArgumentException ex){throw new IllegalStateException("YOUTUBE_TOKEN_ENCRYPTION_KEY must be base64 encoded",ex);}
        if(key!=null&&key.length!=32)throw new IllegalStateException("YOUTUBE_TOKEN_ENCRYPTION_KEY must decode to 32 bytes");
    }
    public String encrypt(String value){
        if(key==null)throw new IllegalStateException("YOUTUBE_TOKEN_ENCRYPTION_KEY must be configured before connecting YouTube");
        try{
            byte[] iv=new byte[12];random.nextBytes(iv);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
            byte[] encrypted=cipher.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] result=new byte[iv.length+encrypted.length];System.arraycopy(iv,0,result,0,iv.length);
            System.arraycopy(encrypted,0,result,iv.length,encrypted.length);return Base64.getEncoder().encodeToString(result);
        }catch(Exception ex){throw new IllegalStateException("Could not encrypt YouTube refresh token",ex);}
    }
    public String decrypt(String value){
        if(key==null)throw new IllegalStateException("YOUTUBE_TOKEN_ENCRYPTION_KEY is not configured");
        try{
            byte[] data=Base64.getDecoder().decode(value);byte[] iv=java.util.Arrays.copyOfRange(data,0,12);
            byte[] encrypted=java.util.Arrays.copyOfRange(data,12,data.length);
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
            return new String(cipher.doFinal(encrypted),java.nio.charset.StandardCharsets.UTF_8);
        }catch(Exception ex){throw new IllegalStateException("Could not decrypt YouTube refresh token",ex);}
    }
}
