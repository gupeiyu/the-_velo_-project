package com.ebike;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static com.ebike.Database.*;
import static com.ebike.Models.*;

/** Runs ONLY against an explicitly supplied, empty database named ebike_test*. */
public final class IntegrationTests {
    private static int checks;
    @FunctionalInterface interface Action { void run() throws Exception; }
    private static void check(boolean c,String message) {
        if (!c) throw new AssertionError(message);
        checks++; System.out.println("PASS "+message);
    }
    private static void fails(String key,Action action) throws Exception {
        try { action.run(); throw new AssertionError("Expected "+key); }
        catch (AppException e) { check(e.key().equals(key),key); }
    }
    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        String url=System.getenv("EBIKE_TEST_DB_URL");
        if (url==null || !url.matches("jdbc:mysql://[^/]+/ebike_test[a-zA-Z0-9_]*(\\?.*)?"))
            throw new IllegalStateException("Set EBIKE_TEST_DB_URL to a NEW empty ebike_test* database. No existing data is permitted.");
        Database db=new Database(new AppConfig(url,System.getenv().getOrDefault("EBIKE_TEST_DB_USER","root"),
                System.getenv().getOrDefault("EBIKE_TEST_DB_PASSWORD",""),"en"));
        long tables=db.read(c->one(c,"SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE()",r->r.getLong(1)));
        if (tables!=0) throw new IllegalStateException("Test database must be empty. Create a new ebike_test* database.");
        db.initialize(); db.initialize(); check(true,"idempotent schema initialization");
        AuthService auth=new AuthService(db);
        auth.bootstrapAdmin("admin","Admin12345!");
        User admin=auth.login("ADMIN","Admin12345!");
        check(admin.admin(),"admin login");
        fails("auth.adminExists",()->auth.bootstrapAdmin("otheradmin","Admin12345!"));
        fails("auth.invalid",()->auth.login("admin","incorrect"));
        CatalogService catalog=new CatalogService(db);
        long aliceId=catalog.addCustomer(admin,"Alice Chen","13800000001","alice@example.com","alice","Customer123!");
        long bobId=catalog.addCustomer(admin,"Bob Li","13800000002",null,"bob","Customer123!");
        User alice=auth.login("alice","Customer123!"), bob=auth.login("bob","Customer123!");
        check(alice.customerId()==aliceId && bob.customerId()==bobId,"customer accounts linked");
        catalog.updateCustomer(admin,aliceId,"Alice Updated","13800000001","updated@example.com");
        check(catalog.customers(admin,"updated").size()==1,"customer search and update");
        fails("error.forbidden",()->catalog.customers(alice,""));
        fails("error.forbidden",()->catalog.customer(alice,bobId));
        long before=db.read(c->one(c,"SELECT COUNT(*) FROM customers",r->r.getLong(1)));
        try {
            catalog.addCustomer(admin,"Must roll back","13800000003",null,"alice","Customer123!");
            throw new AssertionError("Expected duplicate username");
        } catch (SQLException expected) { check(expected.getErrorCode()==1062,"duplicate username rejected"); }
        check(db.read(c->one(c,"SELECT COUNT(*) FROM customers",r->r.getLong(1)))==before,"customer-account transaction rollback");
        long bike=catalog.addBike(admin,"EB-001","Aima","City",new BigDecimal("10.50"));
        long maintenance=catalog.addBike(admin,"EB-002","Yadea","Pro",new BigDecimal("12.00"));
        catalog.setAvailability(admin,maintenance,BikeStatus.MAINTENANCE);
        check(catalog.bikes(alice,"",true).size()==1,"available filter");
        check(catalog.bikes(alice,"Aima",false).size()==1,"bike search");
        fails("error.forbidden",()->catalog.addBike(alice,"BAD","B","M",BigDecimal.ONE));
        Clock clock=Clock.fixed(Instant.parse("2026-11-06T04:00:00Z"),ZoneId.of("Asia/Shanghai"));
        LocalDateTime now=LocalDateTime.now(clock),start=now.minusHours(4);
        RentalService rentals=new RentalService(db,clock);
        fails("bike.unavailable",()->rentals.rent(alice,aliceId,maintenance,start,2));
        fails("validation.plannedHours",()->rentals.rent(alice,aliceId,bike,start,0));
        fails("validation.time",()->rentals.rent(alice,aliceId,bike,now.plusHours(1),2));
        fails("error.forbidden",()->rentals.rent(alice,bobId,bike,start,2));
        long rental=rentals.rent(alice,aliceId,bike,start,2);
        check(catalog.bike(admin,bike).status()==BikeStatus.RENTED,"rent marks bike rented");
        fails("bike.unavailable",()->rentals.rent(bob,bobId,bike,start,2));
        fails("bike.rented",()->catalog.setAvailability(admin,bike,BikeStatus.AVAILABLE));
        fails("payment.notReturned",()->rentals.pay(alice,rental,PaymentMethod.CASH));
        fails("error.forbidden",()->rentals.get(bob,rental));
        fails("error.forbidden",()->rentals.returnBike(bob,rental,now));
        fails("validation.duration",()->rentals.returnBike(alice,rental,start.minusMinutes(1)));
        check(rentals.get(alice,rental).status()==RentalStatus.ACTIVE,"failed return retains active status");
        catalog.updateBike(admin,bike,"EB-001","Aima","City",new BigDecimal("20.00"));
        check(rentals.get(alice,rental).hourlyRate().equals(new BigDecimal("10.50")),"checkout price snapshot");
        // Inject a failure after rental UPDATE and before bike availability UPDATE.
        db.read(c->{ try (Statement s=c.createStatement()) {
            s.execute("CREATE TRIGGER test_payment_failure BEFORE INSERT ON payments FOR EACH ROW SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT='test failure'");
        } return null; });
        try {
            rentals.returnBike(alice,rental,start.plusHours(2).plusSeconds(1));
            throw new AssertionError("Injected failure did not happen");
        } catch (SQLException expected) { check(true,"injected SQL failure reached"); }
        finally { db.read(c->{try (Statement s=c.createStatement()) {s.execute("DROP TRIGGER test_payment_failure");} return null;}); }
        check(rentals.get(alice,rental).status()==RentalStatus.ACTIVE
                && catalog.bike(admin,bike).status()==BikeStatus.RENTED,"return transaction rollback");
        Charge bill=rentals.returnBike(alice,rental,start.plusHours(2).plusSeconds(1));
        check(bill.amount().equals(new BigDecimal("31.50")),"returned bill uses snapshot and started hours");
        check(catalog.bike(admin,bike).status()==BikeStatus.AVAILABLE,"return releases bike");
        check(rentals.get(alice,rental).paymentStatus()==PaymentStatus.PENDING,"pending payment created");
        fails("rental.returned",()->rentals.returnBike(alice,rental,now));
        fails("error.forbidden",()->rentals.pay(bob,rental,PaymentMethod.CASH));
        rentals.pay(alice,rental,PaymentMethod.TRANSFER);
        fails("payment.alreadyPaid",()->rentals.pay(alice,rental,PaymentMethod.CASH));
        check(rentals.get(alice,rental).paymentMethod()==PaymentMethod.TRANSFER,"payment method persisted");
        fails("rental.overlap",()->rentals.rent(alice,aliceId,bike,start.plusHours(1),1));
        long raceBike=catalog.addBike(admin,"RACE-01","Aima","Race",new BigDecimal("8.00"));
        race(()->rentals.rent(alice,aliceId,raceBike,start,1),
                ()->rentals.rent(bob,bobId,raceBike,start,1),"bike.unavailable","concurrent rent: one success");
        Rental raceRental=rentals.history(admin,"ACTIVE").stream().filter(r->r.bikeId()==raceBike).findFirst().orElseThrow();
        race(()->rentals.returnBike(admin,raceRental.id(),start.plusHours(1)),
                ()->rentals.returnBike(admin,raceRental.id(),start.plusHours(1)),"rental.returned","concurrent return: one success");
        race(()->rentals.pay(admin,raceRental.id(),PaymentMethod.CASH),
                ()->rentals.pay(admin,raceRental.id(),PaymentMethod.CASH),"payment.alreadyPaid","concurrent payment: one success");
        check(db.read(c->one(c,"SELECT COUNT(*) FROM payments WHERE rental_id=?",r->r.getLong(1),raceRental.id()))==1,
                "exactly one payment per rental");
        check(rentals.history(alice,null).stream().allMatch(r->r.customerId()==aliceId),"history owner scope");
        Revenue revenue=rentals.revenue(admin);
        check(revenue.paid().compareTo(new BigDecimal("39.50"))==0 && revenue.pending().signum()==0,"paid revenue aggregate");
        fails("error.forbidden",()->rentals.revenue(alice));
        auth.changePassword(alice,"Customer123!","Updated123!");
        fails("auth.invalid",()->auth.login("alice","Customer123!"));
        check(auth.login("alice","Updated123!").customerId()==aliceId,"password change persisted");
        check(catalog.bikes(alice,"' OR 1=1 --",false).isEmpty(),"search uses SQL parameters");
        System.out.println("PASS: "+checks+" integration checks (database retained for inspection)");
    }
    private static void race(Action a,Action b,String expectedFailure,String label) throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);
        CountDownLatch ready=new CountDownLatch(2),start=new CountDownLatch(1);
        try {
            List<Future<Boolean>> tasks=new ArrayList<>();
            for (Action action:List.of(a,b)) tasks.add(pool.submit(()->{
                ready.countDown(); start.await(10,TimeUnit.SECONDS);
                try { action.run(); return true; }
                catch (AppException e) { if (e.key().equals(expectedFailure)) return false; throw e; }
            }));
            if (!ready.await(10,TimeUnit.SECONDS)) throw new AssertionError("Race workers not ready");
            start.countDown();
            int successes=0;
            for (Future<Boolean> task:tasks) if (task.get(30,TimeUnit.SECONDS)) successes++;
            check(successes==1,label);
        } finally { pool.shutdownNow(); }
    }
}
