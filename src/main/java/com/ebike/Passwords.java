package com.ebike;

import java.security.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class Passwords {
    private static final int ITERATIONS=210_000;
    private Passwords() {}
    public static String hash(String password) {
        Validation.password(password);
        byte[] salt=new byte[16]; new SecureRandom().nextBytes(salt);
        return ITERATIONS+":"+Base64.getEncoder().encodeToString(salt)+":"+
                Base64.getEncoder().encodeToString(derive(password,salt,ITERATIONS));
    }
    public static boolean verify(String password,String stored) {
        if (password==null || password.length()>128) return false;
        try {
            String[] parts=stored.split(":");
            int iterations=Integer.parseInt(parts[0]);
            if (parts.length!=3 || iterations<100_000 || iterations>1_000_000) return false;
            return MessageDigest.isEqual(Base64.getDecoder().decode(parts[2]),
                    derive(password,Base64.getDecoder().decode(parts[1]),iterations));
        } catch (RuntimeException e) { return false; }
    }
    private static byte[] derive(String password,byte[] salt,int iterations) {
        PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,iterations,256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
        finally { spec.clearPassword(); }
    }
}
