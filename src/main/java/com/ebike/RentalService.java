package com.ebike;

import java.sql.*;
import java.time.*;
import java.util.*;
import static com.ebike.Database.*;
import static com.ebike.Models.*;

public final class RentalService {
    private final Database db;
    private final Clock clock;
    public RentalService(Database db) { this(db,Clock.systemDefaultZone()); }
    public RentalService(Database db,Clock clock) { this.db=db; this.clock=clock; }
    private static final String SELECT="""
        SELECT r.*,c.name AS customer_name,b.code AS bike_code,
               p.status AS payment_status,p.method AS payment_method,p.paid_at
        FROM rentals r JOIN customers c ON c.id=r.customer_id
        JOIN bikes b ON b.id=r.bike_id LEFT JOIN payments p ON p.rental_id=r.id
        """;
    private static Rental rental(ResultSet r) throws SQLException {
        Timestamp returned=r.getTimestamp("returned_at"), paid=r.getTimestamp("paid_at");
        String ps=r.getString("payment_status"),pm=r.getString("payment_method");
        Number hours=(Number)r.getObject("billed_hours");
        return new Rental(r.getLong("id"),r.getLong("customer_id"),r.getString("customer_name"),
                r.getLong("bike_id"),r.getString("bike_code"),r.getTimestamp("started_at").toLocalDateTime(),
                r.getTimestamp("expected_return_at").toLocalDateTime(),returned==null?null:returned.toLocalDateTime(),
                r.getBigDecimal("hourly_rate"),hours==null?null:hours.longValue(),r.getBigDecimal("amount"),
                RentalStatus.valueOf(r.getString("status")),ps==null?null:PaymentStatus.valueOf(ps),
                pm==null?null:PaymentMethod.valueOf(pm),paid==null?null:paid.toLocalDateTime());
    }
    public long rent(User actor,long customerId,long bikeId,LocalDateTime startedAt,int plannedHours) throws SQLException {
        Validation.owner(actor,customerId); Validation.id(customerId); Validation.id(bikeId);
        if (plannedHours<1 || plannedHours>720) throw new AppException("validation.plannedHours");
        validateTime(startedAt);
        LocalDateTime start=startedAt.withNano(0);
        return db.transaction(c -> {
            one(c,"SELECT id FROM customers WHERE id=?",r->r.getLong(1),customerId);
            Bike b=one(c,"SELECT * FROM bikes WHERE id=? FOR UPDATE",CatalogService::bike,bikeId);
            if (b.status()!=BikeStatus.AVAILABLE) throw new AppException("bike.unavailable");
            List<LocalDateTime> last=query(c,"SELECT returned_at FROM rentals WHERE bike_id=? AND status='RETURNED' ORDER BY returned_at DESC LIMIT 1",
                    r->r.getTimestamp(1).toLocalDateTime(),bikeId);
            if (!last.isEmpty() && start.isBefore(last.get(0))) throw new AppException("rental.overlap");
            long id=insert(c,"INSERT INTO rentals(customer_id,bike_id,started_at,expected_return_at,hourly_rate) VALUES (?,?,?,?,?)",
                    customerId,bikeId,start,start.plusHours(plannedHours),b.hourlyRate());
            update(c,"UPDATE bikes SET status='RENTED' WHERE id=?",bikeId);
            return id;
        });
    }
    private void validateTime(LocalDateTime time) {
        if (time==null || time.getYear()<2000 || time.getYear()>9998
                || time.isAfter(LocalDateTime.now(clock))) throw new AppException("validation.time");
    }
    public Charge returnBike(User actor,long rentalId,LocalDateTime returnedAt) throws SQLException {
        Validation.id(rentalId); validateTime(returnedAt);
        LocalDateTime end=returnedAt.withNano(0);
        return db.transaction(c -> {
            // Lock rental first; concurrent returns serialize here.
            record Active(long customerId,long bikeId,LocalDateTime start,java.math.BigDecimal rate,String status) {}
            Active r=one(c,"SELECT * FROM rentals WHERE id=? FOR UPDATE",rs->new Active(
                    rs.getLong("customer_id"),rs.getLong("bike_id"),rs.getTimestamp("started_at").toLocalDateTime(),
                    rs.getBigDecimal("hourly_rate"),rs.getString("status")),rentalId);
            Validation.owner(actor,r.customerId());
            if (!r.status().equals("ACTIVE")) throw new AppException("rental.returned");
            Charge charge=Billing.calculate(r.start(),end,r.rate());
            Bike bike=one(c,"SELECT * FROM bikes WHERE id=? FOR UPDATE",CatalogService::bike,r.bikeId());
            if (bike.status()!=BikeStatus.RENTED) throw new AppException("error.inconsistent");
            update(c,"UPDATE rentals SET returned_at=?,billed_hours=?,amount=?,status='RETURNED' WHERE id=?",
                    end,charge.hours(),charge.amount(),rentalId);
            insert(c,"INSERT INTO payments(rental_id,amount) VALUES (?,?)",rentalId,charge.amount());
            update(c,"UPDATE bikes SET status='AVAILABLE' WHERE id=?",r.bikeId());
            return charge;
        });
    }
    /** Records a manually confirmed payment; does not call a payment gateway. */
    public void pay(User actor,long rentalId,PaymentMethod method) throws SQLException {
        Validation.id(rentalId);
        if (method==null) throw new AppException("validation.method");
        db.transaction(c -> {
            record Owner(long id,String status) {}
            Owner r=one(c,"SELECT customer_id,status FROM rentals WHERE id=? FOR UPDATE",
                    rs->new Owner(rs.getLong(1),rs.getString(2)),rentalId);
            Validation.owner(actor,r.id());
            if (!r.status().equals("RETURNED")) throw new AppException("payment.notReturned");
            String status=one(c,"SELECT status FROM payments WHERE rental_id=? FOR UPDATE",rs->rs.getString(1),rentalId);
            if (status.equals("PAID")) throw new AppException("payment.alreadyPaid");
            update(c,"UPDATE payments SET status='PAID',method=?,paid_at=? WHERE rental_id=?",method,
                    LocalDateTime.now(clock).withNano(0),rentalId);
            return null;
        });
    }
    public Rental get(User actor,long rentalId) throws SQLException {
        Validation.id(rentalId);
        return db.read(c -> {
            Rental r=one(c,SELECT+" WHERE r.id=?",RentalService::rental,rentalId);
            Validation.owner(actor,r.customerId()); return r;
        });
    }
    public List<Rental> history(User actor,String status) throws SQLException {
        if (actor==null) throw new AppException("error.forbidden");
        if (status!=null && !status.equals("ACTIVE") && !status.equals("RETURNED")) throw new AppException("validation.choice");
        List<Object> args=new ArrayList<>();
        String where=" WHERE 1=1";
        if (!actor.admin()) { where+=" AND r.customer_id=?"; args.add(actor.customerId()); }
        if (status!=null) { where+=" AND r.status=?"; args.add(status); }
        String sql=SELECT+where+" ORDER BY r.id DESC";
        return db.read(c -> query(c,sql,RentalService::rental,args.toArray()));
    }
    public Revenue revenue(User actor) throws SQLException {
        Validation.admin(actor);
        return db.read(c -> one(c,"""
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(status='ACTIVE'),0) AS active,
                   COALESCE(SUM(status='RETURNED'),0) AS returned,
                   (SELECT COALESCE(SUM(amount),0) FROM payments WHERE status='PAID') AS paid,
                   (SELECT COALESCE(SUM(amount),0) FROM payments WHERE status='PENDING') AS pending
            FROM rentals
            """,r->new Revenue(r.getLong("total"),r.getLong("active"),r.getLong("returned"),
                r.getBigDecimal("paid"),r.getBigDecimal("pending"))));
    }
}
