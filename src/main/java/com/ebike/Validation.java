package com.ebike;

import java.math.*;
import java.util.Locale;

public final class Validation {
    private Validation() {}
    public static String text(String value, int max) {
        if (value==null || value.isBlank() || value.strip().length()>max
                || value.codePoints().anyMatch(Character::isISOControl))
            throw new AppException("validation.text",max);
        return value.strip();
    }
    public static String username(String value) {
        String s=text(value,40).toLowerCase(Locale.ROOT);
        if (!s.matches("[a-z0-9_.-]{3,40}")) throw new AppException("validation.username");
        return s;
    }
    public static String password(String value) {
        if (value==null || value.length()<8 || value.length()>128 || value.isBlank())
            throw new AppException("validation.password");
        return value;
    }
    public static String phone(String value) {
        String s=text(value,40).replaceAll("[ ()-]", "");
        if (!s.matches("\\+?[0-9]{6,20}")) throw new AppException("validation.phone");
        return s;
    }
    public static String email(String value) {
        if (value==null || value.isBlank()) return null;
        String s=text(value,120).toLowerCase(Locale.ROOT);
        if (!s.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) throw new AppException("validation.email");
        return s;
    }
    public static BigDecimal rate(BigDecimal value) {
        if (value==null || value.signum()<=0 || value.compareTo(new BigDecimal("9999.99"))>0)
            throw new AppException("validation.rate");
        try { return value.setScale(2,RoundingMode.UNNECESSARY); }
        catch (ArithmeticException e) { throw new AppException("validation.rate"); }
    }
    public static long id(long id) {
        if (id<1) throw new AppException("validation.id");
        return id;
    }
    public static void admin(Models.User user) {
        if (user==null || !user.admin()) throw new AppException("error.forbidden");
    }
    public static void owner(Models.User user,long customerId) {
        if (user==null || (!user.admin() && !Long.valueOf(customerId).equals(user.customerId())))
            throw new AppException("error.forbidden");
    }
}
