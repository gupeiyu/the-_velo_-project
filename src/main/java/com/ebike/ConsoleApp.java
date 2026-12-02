package com.ebike;

import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.*;
import java.time.format.*;
import java.util.*;
import static com.ebike.Models.*;

/** Console presentation only. Authorization and lifecycle rules live in the services. */
public final class ConsoleApp {
    private final I18n i;
    private final Scanner input=new Scanner(System.in,StandardCharsets.UTF_8);
    private final AuthService auth;
    private final CatalogService catalog;
    private final RentalService rentals;
    private User user;
    private static final DateTimeFormatter FORMAT=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm")
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DISPLAY=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");
    public ConsoleApp(Database db,I18n i) {
        this.i=i; auth=new AuthService(db); catalog=new CatalogService(db); rentals=new RentalService(db);
    }
    public void run() {
        say("welcome"); say("billing.rule");
        boolean running=true;
        while (running) {
            try {
                if (user==null) {
                    say("menu.start");
                    switch (read("prompt.choice")) {
                        case "1" -> login();
                        case "2" -> i.toggle();
                        case "0" -> running=false;
                        default -> say("validation.choice");
                    }
                } else {
                    say("session",user.username(),i.text("role."+user.role()));
                    say(user.admin()?"menu.admin":"menu.customer");
                    String choice=read("prompt.choice");
                    if (choice.equals("0")) { user=null; continue; }
                    if (choice.equals("98")) { i.toggle(); continue; }
                    if (choice.equals("9")) { changePassword(); continue; }
                    if (user.admin()) adminAction(choice); else customerAction(choice);
                }
            } catch (EndOfInput e) { running=false; }
            catch (AppException e) { say(e.key(),e.arguments()); }
            catch (SQLException e) { showDatabaseError(i,e); }
        }
        say("goodbye");
    }
    private void login() throws SQLException {
        user=auth.login(read("prompt.username"),password("prompt.password"));
        say("auth.welcome",user.username());
    }
    public void createAdmin() throws SQLException {
        String username=read("prompt.username"),password=password("prompt.newPassword");
        if (!password.equals(password("prompt.repeatPassword"))) throw new AppException("auth.mismatch");
        auth.bootstrapAdmin(username,password); say("auth.adminCreated");
    }
    private void changePassword() throws SQLException {
        String old=password("prompt.password"),next=password("prompt.newPassword");
        if (!next.equals(password("prompt.repeatPassword"))) throw new AppException("auth.mismatch");
        auth.changePassword(user,old,next); say("saved");
    }
    private void adminAction(String choice) throws SQLException {
        switch (choice) {
            case "1" -> customerMenu();
            case "2" -> bikeMenu();
            case "3" -> history();
            case "4" -> rent();
            case "5" -> returnBike();
            case "6" -> bill();
            case "7" -> pay();
            case "8" -> revenue();
            default -> say("validation.choice");
        }
    }
    private void customerAction(String choice) throws SQLException {
        switch (choice) {
            case "1" -> showBikes(catalog.bikes(user,"",true));
            case "2" -> showBikes(catalog.bikes(user,read("prompt.search"),false));
            case "3" -> rent();
            case "4" -> returnBike();
            case "5" -> history();
            case "6" -> bill();
            case "7" -> pay();
            case "8" -> showCustomer(catalog.customer(user,user.customerId()));
            default -> say("validation.choice");
        }
    }
    private void customerMenu() throws SQLException {
        say("menu.customers");
        switch (read("prompt.choice")) {
            case "1" -> showCustomers(catalog.customers(user,""));
            case "2" -> showCustomers(catalog.customers(user,read("prompt.search")));
            case "3" -> {
                String name=read("prompt.name"),phone=read("prompt.phone"),email=read("prompt.email");
                String username=read("prompt.username"),password=password("prompt.newPassword");
                if (!password.equals(password("prompt.repeatPassword"))) throw new AppException("auth.mismatch");
                if (confirm()) say("created",catalog.addCustomer(user,name,phone,email,username,password));
            }
            case "4" -> {
                long id=id("prompt.customerId"); Customer c=catalog.customer(user,id); showCustomer(c);
                say("edit.keep");
                String name=keep("prompt.name",c.name()),phone=keep("prompt.phone",c.phone());
                String email=read("prompt.emailEdit");
                email=email.isEmpty()?c.email():email.equals("-")?null:email;
                if (confirm()) { catalog.updateCustomer(user,id,name,phone,email); say("saved"); }
            }
            case "0" -> { }
            default -> say("validation.choice");
        }
    }
    private void bikeMenu() throws SQLException {
        say("menu.bikes");
        switch (read("prompt.choice")) {
            case "1" -> showBikes(catalog.bikes(user,"",false));
            case "2" -> showBikes(catalog.bikes(user,"",true));
            case "3" -> showBikes(catalog.bikes(user,read("prompt.search"),false));
            case "4" -> {
                String code=read("prompt.code"),brand=read("prompt.brand"),model=read("prompt.model");
                BigDecimal rate=money(read("prompt.rate"));
                if (confirm()) say("created",catalog.addBike(user,code,brand,model,rate));
            }
            case "5" -> {
                long id=id("prompt.bikeId"); Bike b=catalog.bike(user,id); showBikes(List.of(b)); say("edit.keep");
                String code=keep("prompt.code",b.code()),brand=keep("prompt.brand",b.brand()),model=keep("prompt.model",b.model());
                String raw=read("prompt.rate"); BigDecimal rate=raw.isEmpty()?b.hourlyRate():money(raw);
                if (confirm()) { catalog.updateBike(user,id,code,brand,model,rate); say("saved"); }
            }
            case "6" -> {
                long id=id("prompt.bikeId"); showBikes(List.of(catalog.bike(user,id)));
                say("menu.availability"); BikeStatus status=switch (read("prompt.choice")) {
                    case "1" -> BikeStatus.AVAILABLE;
                    case "2" -> BikeStatus.MAINTENANCE;
                    default -> throw new AppException("validation.choice");
                };
                if (confirm()) { catalog.setAvailability(user,id,status); say("saved"); }
            }
            case "0" -> { }
            default -> say("validation.choice");
        }
    }
    private void rent() throws SQLException {
        long customerId=user.admin()?id("prompt.customerId"):user.customerId();
        showCustomer(catalog.customer(user,customerId));
        showBikes(catalog.bikes(user,"",true));
        long bikeId=id("prompt.bikeId"); Bike bike=catalog.bike(user,bikeId); showBikes(List.of(bike));
        LocalDateTime start=time("prompt.startTime");
        int hours=integer(read("prompt.hours"));
        if (hours<1 || hours>720) throw new AppException("validation.plannedHours");
        say("rental.estimate",bike.hourlyRate().multiply(BigDecimal.valueOf(hours)).toPlainString());
        say("billing.rule");
        if (confirm()) say("rental.created",rentals.rent(user,customerId,bikeId,start,hours));
    }
    private void returnBike() throws SQLException {
        showRentals(rentals.history(user,"ACTIVE"));
        long id=id("prompt.rentalId"); Rental rental=rentals.get(user,id); showRental(rental);
        LocalDateTime end=time("prompt.returnTime");
        Charge quote=Billing.calculate(rental.startedAt(),end,rental.hourlyRate());
        say("billing.quote",quote.hours(),quote.amount().toPlainString());
        if (confirm()) {
            rentals.returnBike(user,id,end); say("rental.returnSuccess"); showBill(rentals.get(user,id));
        }
    }
    private void history() throws SQLException {
        say("menu.history");
        String status=switch (read("prompt.choice")) {
            case "0" -> null;
            case "1" -> "ACTIVE";
            case "2" -> "RETURNED";
            default -> throw new AppException("validation.choice");
        };
        showRentals(rentals.history(user,status));
    }
    private void bill() throws SQLException { showBill(rentals.get(user,id("prompt.rentalId"))); }
    private void pay() throws SQLException {
        long id=id("prompt.rentalId"); showBill(rentals.get(user,id)); say("payment.notice");
        say("menu.payment");
        PaymentMethod method=switch (read("prompt.choice")) {
            case "1" -> PaymentMethod.CASH;
            case "2" -> PaymentMethod.CARD;
            case "3" -> PaymentMethod.TRANSFER;
            default -> throw new AppException("validation.choice");
        };
        if (confirm()) { rentals.pay(user,id,method); say("payment.saved"); showBill(rentals.get(user,id)); }
    }
    private void revenue() throws SQLException {
        Revenue r=rentals.revenue(user);
        say("revenue.summary",r.rentals(),r.active(),r.returned(),r.paid().toPlainString(),r.pending().toPlainString());
    }
    private void showCustomers(List<Customer> customers) {
        if (customers.isEmpty()) say("empty");
        for (Customer c:customers) showCustomer(c);
    }
    private void showCustomer(Customer c) {
        say("row.customer",c.id(),c.name(),c.phone(),c.email()==null?"-":c.email());
    }
    private void showBikes(List<Bike> bikes) {
        if (bikes.isEmpty()) say("empty");
        for (Bike b:bikes) say("row.bike",b.id(),b.code(),b.brand(),b.model(),b.hourlyRate().toPlainString(),i.text("status."+b.status()));
    }
    private void showRentals(List<Rental> list) {
        if (list.isEmpty()) say("empty");
        for (Rental r:list) showRental(r);
    }
    private void showRental(Rental r) {
        say("row.rental",r.id(),r.customerName(),r.bikeCode(),format(r.startedAt()),format(r.expectedReturnAt()),i.text("status."+r.status()));
    }
    private void showBill(Rental r) {
        showRental(r);
        if (r.status()==RentalStatus.ACTIVE) { say("billing.active"); return; }
        say("billing.receipt",r.id(),format(r.startedAt()),format(r.returnedAt()),r.billedHours(),
                r.hourlyRate().toPlainString(),r.amount().toPlainString(),i.text("status."+r.paymentStatus()),
                r.paymentMethod()==null?"-":i.text("method."+r.paymentMethod()),format(r.paidAt()));
    }
    private String format(LocalDateTime t) { return t==null?"-":t.format(DISPLAY); }
    private LocalDateTime time(String prompt) {
        String s=read(prompt);
        if (s.isEmpty()) return LocalDateTime.now().withNano(0);
        try { return LocalDateTime.parse(s,FORMAT); }
        catch (DateTimeParseException e) { throw new AppException("validation.dateFormat"); }
    }
    private long id(String prompt) {
        try { return Validation.id(Long.parseLong(read(prompt))); }
        catch (NumberFormatException e) { throw new AppException("validation.id"); }
    }
    private int integer(String s) {
        try { return Integer.parseInt(s); }
        catch (NumberFormatException e) { throw new AppException("validation.number"); }
    }
    private BigDecimal money(String s) {
        try { return Validation.rate(new BigDecimal(s)); }
        catch (NumberFormatException e) { throw new AppException("validation.rate"); }
    }
    private String keep(String key,String old) { String s=read(key); return s.isEmpty()?old:s; }
    private boolean confirm() { return read("prompt.confirm").equals("1"); }
    private String password(String key) {
        Console console=System.console();
        if (console!=null) {
            char[] chars=console.readPassword("%s ",i.text(key));
            if (chars==null) throw new EndOfInput();
            try { return new String(chars); } finally { Arrays.fill(chars,'\0'); }
        }
        say("password.visible"); return raw(key);
    }
    private String read(String key) {
        return raw(key).strip();
    }
    private String raw(String key) {
        System.out.print(i.text(key)+" "); System.out.flush();
        if (!input.hasNextLine()) throw new EndOfInput();
        return input.nextLine();
    }
    private void say(String key,Object... args) { System.out.println(i.text(key,args)); }
    static void showDatabaseError(I18n i,SQLException e) {
        String state=e.getSQLState();
        String key=e.getErrorCode()==1062?"db.duplicate":state!=null && (state.startsWith("08") || state.equals("28000"))?"db.connection":
                e.getErrorCode()==1146?"db.schema":e.getErrorCode()==1213 || e.getErrorCode()==1205?"error.retry":"db.error";
        System.err.println(i.text(key));
        // Do not print JDBC URLs, passwords, SQL parameters, or customer records.
        if (key.equals("db.error")) System.err.println("SQLState="+state+", code="+e.getErrorCode());
    }
    static final class EndOfInput extends RuntimeException {}
}
