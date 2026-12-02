package com.ebike;

import java.sql.*;
import java.util.*;
import static com.ebike.Database.*;
import static com.ebike.Models.*;

public final class AuthService {
    private final Database db;
    public AuthService(Database db) { this.db=db; }
    public User login(String username,String password) throws SQLException {
        String name=Validation.username(username);
        return db.read(c -> {
            record Account(User user,String hash) {}
            List<Account> found=query(c,"SELECT * FROM users WHERE username=?",r ->
                    new Account(new User(r.getLong("id"),r.getString("username"),
                            Role.valueOf(r.getString("role")),r.getObject("customer_id")==null?null:r.getLong("customer_id")),
                            r.getString("password_hash")),name);
            if (found.isEmpty() || !Passwords.verify(password,found.get(0).hash()))
                throw new AppException("auth.invalid");
            return found.get(0).user();
        });
    }
    /** Bootstrap is available only before any admin exists; later changes require a logged-in admin. */
    public void bootstrapAdmin(String username,String password) throws SQLException {
        String name=Validation.username(username), hash=Passwords.hash(password);
        db.read(c -> {
            // MySQL advisory lock serializes two simultaneous bootstrap processes.
            long locked=one(c,"SELECT GET_LOCK('ebike_admin_bootstrap',5)",r -> r.getLong(1));
            if (locked!=1) throw new AppException("error.retry");
            c.setAutoCommit(false);
            try {
                long count=one(c,"SELECT COUNT(*) FROM users WHERE role='ADMIN'",r -> r.getLong(1));
                if (count>0) throw new AppException("auth.adminExists");
                insert(c,"INSERT INTO users(username,password_hash,role) VALUES (?,?,'ADMIN')",name,hash);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            } finally { query(c,"SELECT RELEASE_LOCK('ebike_admin_bootstrap')",r -> r.getInt(1)); }
            return null;
        });
    }
    public void changePassword(User user,String oldPassword,String newPassword) throws SQLException {
        if (user==null) throw new AppException("error.forbidden");
        String hash=Passwords.hash(newPassword);
        db.transaction(c -> {
            String oldHash=one(c,"SELECT password_hash FROM users WHERE id=? FOR UPDATE",r->r.getString(1),user.id());
            if (!Passwords.verify(oldPassword,oldHash)) throw new AppException("auth.invalid");
            update(c,"UPDATE users SET password_hash=? WHERE id=?",hash,user.id());
            return null;
        });
    }
}
