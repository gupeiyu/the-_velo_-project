package com.ebike;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Immutable data transferred between the JDBC/service and console layers. */
public final class Models {
    private Models() {}
    public enum Role { ADMIN, CUSTOMER }
    public enum BikeStatus { AVAILABLE, RENTED, MAINTENANCE }
    public enum RentalStatus { ACTIVE, RETURNED }
    public enum PaymentStatus { PENDING, PAID }
    public enum PaymentMethod { CASH, CARD, TRANSFER }
    public record User(long id, String username, Role role, Long customerId) {
        public boolean admin() { return role == Role.ADMIN; }
    }
    public record Customer(long id, String name, String phone, String email) {}
    public record Bike(long id, String code, String brand, String model,
                       BigDecimal hourlyRate, BikeStatus status) {}
    public record Rental(long id, long customerId, String customerName, long bikeId,
                         String bikeCode, LocalDateTime startedAt, LocalDateTime expectedReturnAt,
                         LocalDateTime returnedAt, BigDecimal hourlyRate, Long billedHours,
                         BigDecimal amount, RentalStatus status, PaymentStatus paymentStatus,
                         PaymentMethod paymentMethod, LocalDateTime paidAt) {}
    public record Charge(long hours, BigDecimal amount) {}
    public record Revenue(long rentals, long active, long returned,
                          BigDecimal paid, BigDecimal pending) {}
}
