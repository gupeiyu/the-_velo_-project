package com.ebike;

import java.math.BigDecimal;
import java.sql.*;
import java.util.*;
import static com.ebike.Database.*;
import static com.ebike.Models.*;

public final class CatalogService {
    private final Database db;
    public CatalogService(Database db) { this.db=db; }
    static Customer customer(ResultSet r) throws SQLException {
        return new Customer(r.getLong("id"),r.getString("name"),r.getString("phone"),r.getString("email"));
    }
    static Bike bike(ResultSet r) throws SQLException {
        return new Bike(r.getLong("id"),r.getString("code"),r.getString("brand"),r.getString("model"),
                r.getBigDecimal("hourly_rate"),BikeStatus.valueOf(r.getString("status")));
    }
    public List<Customer> customers(User actor,String search) throws SQLException {
        Validation.admin(actor);
        String term=search==null?"":search.strip();
        return db.read(c -> query(c,"SELECT * FROM customers WHERE CAST(id AS CHAR)=? OR LOCATE(LOWER(?),LOWER(name))>0 ORDER BY id",
                CatalogService::customer,term,term));
    }
    public Customer customer(User actor,long id) throws SQLException {
        Validation.owner(actor,id); Validation.id(id);
        return db.read(c->one(c,"SELECT * FROM customers WHERE id=?",CatalogService::customer,id));
    }
    public long addCustomer(User actor,String name,String phone,String email,String username,String password) throws SQLException {
        Validation.admin(actor);
        String n=Validation.text(name,80),p=Validation.phone(phone),e=Validation.email(email);
        String u=Validation.username(username),hash=Passwords.hash(password);
        return db.transaction(c -> {
            long id=insert(c,"INSERT INTO customers(name,phone,email) VALUES (?,?,?)",n,p,e);
            insert(c,"INSERT INTO users(username,password_hash,role,customer_id) VALUES (?,?,'CUSTOMER',?)",u,hash,id);
            return id;
        });
    }
    public void updateCustomer(User actor,long id,String name,String phone,String email) throws SQLException {
        Validation.admin(actor); Validation.id(id);
        String n=Validation.text(name,80),p=Validation.phone(phone),e=Validation.email(email);
        db.transaction(c -> {
            one(c,"SELECT id FROM customers WHERE id=? FOR UPDATE",r->r.getLong(1),id);
            update(c,"UPDATE customers SET name=?,phone=?,email=? WHERE id=?",n,p,e,id);
            return null;
        });
    }
    public List<Bike> bikes(User actor,String search,boolean availableOnly) throws SQLException {
        if (actor==null) throw new AppException("error.forbidden");
        String term=search==null?"":search.strip();
        return db.read(c -> query(c,"SELECT * FROM bikes WHERE (CAST(id AS CHAR)=? OR LOCATE(LOWER(?),LOWER(CONCAT(code,' ',brand,' ',model)))>0)"
                +(availableOnly?" AND status='AVAILABLE'":"")+" ORDER BY id",CatalogService::bike,term,term));
    }
    public Bike bike(User actor,long id) throws SQLException {
        if (actor==null) throw new AppException("error.forbidden");
        return db.read(c -> one(c,"SELECT * FROM bikes WHERE id=?",CatalogService::bike,Validation.id(id)));
    }
    public long addBike(User actor,String code,String brand,String model,BigDecimal rate) throws SQLException {
        Validation.admin(actor);
        String co=Validation.text(code,30),br=Validation.text(brand,60),mo=Validation.text(model,60);
        BigDecimal price=Validation.rate(rate);
        return db.transaction(c -> insert(c,"INSERT INTO bikes(code,brand,model,hourly_rate) VALUES (?,?,?,?)",co,br,mo,price));
    }
    public void updateBike(User actor,long id,String code,String brand,String model,BigDecimal rate) throws SQLException {
        Validation.admin(actor); Validation.id(id);
        String co=Validation.text(code,30),br=Validation.text(brand,60),mo=Validation.text(model,60);
        BigDecimal price=Validation.rate(rate);
        db.transaction(c -> {
            one(c,"SELECT id FROM bikes WHERE id=? FOR UPDATE",r->r.getLong(1),id);
            update(c,"UPDATE bikes SET code=?,brand=?,model=?,hourly_rate=? WHERE id=?",co,br,mo,price,id);
            return null;
        });
    }
    public void setAvailability(User actor,long id,BikeStatus status) throws SQLException {
        Validation.admin(actor); Validation.id(id);
        if (status==null || status==BikeStatus.RENTED) throw new AppException("bike.statusRule");
        db.transaction(c -> {
            Bike b=one(c,"SELECT * FROM bikes WHERE id=? FOR UPDATE",CatalogService::bike,id);
            if (b.status()==BikeStatus.RENTED) throw new AppException("bike.rented");
            update(c,"UPDATE bikes SET status=? WHERE id=?",status,id);
            return null;
        });
    }
}
