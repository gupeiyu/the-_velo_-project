package com.ebike;

import java.sql.SQLException;
import static com.ebike.Database.*;

/** Explicit, opt-in sample data. Repeating this command never overwrites existing data. */
public final class DemoData {
    private DemoData() {}
    public static boolean seed(Database db) throws SQLException {
        String hash=Passwords.hash("Demo12345!");
        return db.transaction(c -> {
            if (one(c,"SELECT COUNT(*) FROM users WHERE username='alice'",r->r.getLong(1))>0) return false;
            long id=insert(c,"INSERT INTO customers(name,phone,email) VALUES ('Alice Chen','13800000001','alice@example.com')");
            insert(c,"INSERT INTO users(username,password_hash,role,customer_id) VALUES ('alice',?,'CUSTOMER',?)",hash,id);
            for (int i=1;i<=4;i++) {
                insert(c,"INSERT INTO bikes(code,brand,model,hourly_rate,status) VALUES (?,?,?,?,?)",
                        "EB-00"+i,i%2==0?"Yadea":"Aima",i%2==0?"City Pro":"Urban Lite",
                        new java.math.BigDecimal(i%2==0?"12.00":"10.00"),i==4?"MAINTENANCE":"AVAILABLE");
            }
            return true;
        });
    }
}
