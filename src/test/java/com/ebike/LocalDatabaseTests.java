package com.ebike;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Requires an explicitly named empty local-runtime-test directory; never uses an existing service. */
public final class LocalDatabaseTests {
    public static void main(String[] args) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        if(args.length!=1)throw new IllegalArgumentException("Provide an empty local-runtime-test directory");
        Path root=Path.of(args[0]).toAbsolutePath();
        if(!root.getFileName().toString().startsWith("local-runtime-test"))throw new IllegalArgumentException("Use a local-runtime-test* directory");
        if(Files.exists(root))try(var files=Files.list(root)){if(files.findAny().isPresent())throw new IllegalStateException("Use a new empty test directory");}
        Files.createDirectories(root.resolve("config"));
        Files.writeString(root.resolve("config/local-database.properties"),"local.enabled=true\nlocal.port=33088\n",StandardCharsets.UTF_8);
        boolean started=false;
        try {
            AppConfig app=LocalDatabase.ensureRunning(root,System.out::println);started=true;
            Database db=new Database(app);AuthService auth=new AuthService(db);
            if(!auth.login("admin","Admin12345!").admin())throw new AssertionError("Admin login failed");
            if(auth.login("alice","Demo12345!").customerId()==null)throw new AssertionError("Customer login failed");
            System.out.println("PASS first-run initialization and both logins");
            long count=db.read(c->Database.one(c,"SELECT COUNT(*) FROM users",r->r.getLong(1)));
            AppConfig again=LocalDatabase.ensureRunning(root,System.out::println);
            if(!again.password().equals(app.password()))throw new AssertionError("Credentials changed on second startup");
            if(db.read(c->Database.one(c,"SELECT COUNT(*) FROM users",r->r.getLong(1)))!=count)throw new AssertionError("Duplicate seed users");
            System.out.println("PASS idempotent startup and existing server reuse");
            auth.changePassword(auth.login("admin","Admin12345!"),"Admin12345!","ChangedAdmin123!");
            LocalDatabase.stop(root);Thread.sleep(1200);
            AppConfig restarted=LocalDatabase.ensureRunning(root,System.out::println);
            if(!new AuthService(new Database(restarted)).login("admin","ChangedAdmin123!").admin())throw new AssertionError("Changed password was lost");
            if(new Database(restarted).read(c->Database.one(c,"SELECT COUNT(*) FROM users",r->r.getLong(1)))!=count)throw new AssertionError("Records lost after restart");
            System.out.println("PASS restart preserves records and changed passwords");
            if(!Files.isRegularFile(root.resolve("config/app.properties")))throw new AssertionError("Connection configuration was not saved");
            System.out.println("PASS generated connection settings");
            System.out.println("PASS: 4 local database startup checks");
        } finally {if(started)LocalDatabase.stop(root);}
    }
}
