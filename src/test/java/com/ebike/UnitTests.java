package com.ebike;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static com.ebike.Models.*;

/** No test framework dependency; run build.ps1 -Tests or sh build.sh --tests. */
public final class UnitTests {
    private static int checks;
    public static void main(String[] args) {
        LocalDateTime start=LocalDateTime.of(2026,11,6,8,0);
        BigDecimal rate=new BigDecimal("10.50");
        check(Billing.calculate(start,start.plusSeconds(1),rate).hours()==1,"minimum one hour");
        check(Billing.calculate(start,start.plusHours(1),rate).hours()==1,"exact hour");
        Charge c=Billing.calculate(start,start.plusHours(2).plusSeconds(1),rate);
        check(c.hours()==3 && c.amount().equals(new BigDecimal("31.50")),"rounding and decimal money");
        check(Billing.calculate(start,start.plusHours(1).plusNanos(1),rate).hours()==2,"nanosecond boundary");
        fails("validation.duration",()->Billing.calculate(start,start,rate));
        fails("validation.duration",()->Billing.calculate(start,start.minusSeconds(1),rate));
        fails("validation.rate",()->Validation.rate(new BigDecimal("0")));
        fails("validation.rate",()->Validation.rate(new BigDecimal("-1")));
        fails("validation.rate",()->Validation.rate(new BigDecimal("1.001")));
        fails("validation.rate",()->Validation.rate(new BigDecimal("10000")));
        check(Validation.rate(new BigDecimal("9")).toPlainString().equals("9.00"),"rate normalization");
        check(Validation.phone("+86 (138) 0000-0000").equals("+8613800000000"),"phone normalization");
        fails("validation.phone",()->Validation.phone("abc123"));
        fails("validation.email",()->Validation.email("invalid"));
        fails("validation.text",()->Validation.text(" ",80));
        fails("validation.text",()->Validation.text("a\nb",80));
        check(Validation.email("")==null,"optional email");
        check(Validation.username("ALICE_01").equals("alice_01"),"username normalization");
        fails("validation.username",()->Validation.username("a' OR 1=1"));
        fails("validation.password",()->Validation.password("short"));
        String hash=Passwords.hash("TestPass123!");
        check(!hash.contains("TestPass123!"),"no plaintext password");
        check(Passwords.verify("TestPass123!",hash),"password verification");
        check(!Passwords.verify("wrong",hash),"wrong password");
        check(!Passwords.verify("value","broken"),"malformed stored hash");
        check(!Passwords.hash("TestPass123!").equals(hash),"random salts");
        User customer=new User(2,"customer",Role.CUSTOMER,5L);
        fails("error.forbidden",()->Validation.admin(customer));
        fails("error.forbidden",()->Validation.owner(customer,6));
        Validation.owner(customer,5); check(true,"owner access");
        ResourceBundle en=ResourceBundle.getBundle("messages",Locale.ENGLISH);
        ResourceBundle zh=ResourceBundle.getBundle("messages",Locale.SIMPLIFIED_CHINESE);
        check(en.keySet().equals(zh.keySet()),"translation key parity");
        I18n english=new I18n("en"),chinese=new I18n("zh");
        for (String key:en.keySet()) {
            english.text(key,1,2,3,4,5,6,7,8,9);
            chinese.text(key,1,2,3,4,5,6,7,8,9);
            checks++;
        }
        check(!english.text("menu.admin").equals(chinese.text("menu.admin")),"language switch");
        System.out.println("PASS: "+checks+" unit / localization checks");
    }
    static void check(boolean condition,String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
    static void fails(String key,Runnable action) {
        try { action.run(); throw new AssertionError("Expected "+key); }
        catch (AppException e) { check(e.key().equals(key),"Expected "+key+", got "+e.key()); }
    }
}
