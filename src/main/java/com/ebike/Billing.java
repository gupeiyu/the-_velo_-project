package com.ebike;

import java.math.*;
import java.time.*;

public final class Billing {
    private Billing() {}
    /** Started hours, minimum one hour. BigDecimal only; no floating-point money. */
    public static Models.Charge calculate(LocalDateTime start,LocalDateTime end,BigDecimal rate) {
        rate=Validation.rate(rate);
        if (start==null || end==null || !end.isAfter(start)) throw new AppException("validation.duration");
        Duration d=Duration.between(start,end);
        long hours=d.dividedBy(Duration.ofHours(1));
        if (!d.minusHours(hours).isZero()) hours++;
        BigDecimal amount=rate.multiply(BigDecimal.valueOf(hours)).setScale(2,RoundingMode.UNNECESSARY);
        if (amount.compareTo(new BigDecimal("99999999.99"))>0) throw new AppException("validation.amount");
        return new Models.Charge(hours,amount);
    }
}
