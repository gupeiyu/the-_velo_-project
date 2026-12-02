package com.ebike;

import java.sql.*;
import java.time.ZoneId;
import java.util.TimeZone;

public final class Main {
    public static void main(String[] args) {
        // DATETIME values represent Asia/Shanghai wall time throughout this project.
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Asia/Shanghai")));
        if(args.length==0 || (args.length==1 && args[0].equals("--gui"))) {
            if(LocalDatabase.enabled())StartupWindow.open();else DesktopApp.launch();return;
        }
        I18n i=new I18n("zh");
        try {
            String initial=args.length==1?args[0]:"";
            if(initial.equals("--stop-local")){LocalDatabase.stop(java.nio.file.Path.of("."));System.out.println("Local database stopped.");return;}
            if(initial.equals("--setup-local")){LocalDatabase.ensureRunning(java.nio.file.Path.of("."),System.out::println);System.out.println("Local database ready. Admin: admin / Admin12345!");return;}
            AppConfig config=initial.equals("--console")&&LocalDatabase.enabled()?LocalDatabase.ensureRunning(java.nio.file.Path.of("."),System.out::println):AppConfig.load(); i=new I18n(config.language());
            Database db=new Database(config);
            String command=args.length==0?"":args[0];
            if (args.length>1) throw new AppException("validation.arguments");
            switch (command) {
                case "--init" -> { db.initialize(); System.out.println(i.text("setup.done")); }
                case "--create-admin" -> new ConsoleApp(db,i).createAdmin();
                case "--seed" -> System.out.println(i.text(DemoData.seed(db)?"setup.seeded":"setup.seedExists"));
                case "--check" -> {
                    db.read(c->Database.one(c,"SELECT COUNT(*) FROM users",r->r.getLong(1)));
                    System.out.println(i.text("setup.connected"));
                }
                case "--help" -> System.out.println(i.text("help"));
                case "--console" -> {
                    db.read(c->Database.one(c,"SELECT COUNT(*) FROM users",r->r.getLong(1)));
                    new ConsoleApp(db,i).run();
                }
                default -> throw new AppException("validation.arguments");
            }
        } catch (ConsoleApp.EndOfInput e) { System.err.println(i.text("cancelled")); System.exit(1); }
        catch (AppException e) { System.err.println(i.text(e.key(),e.arguments())); System.exit(1); }
        catch (SQLException e) { ConsoleApp.showDatabaseError(i,e); System.exit(1); }
        catch (Exception e) {
            System.err.println(i.text("error.unexpected")+" ("+e.getClass().getSimpleName()+")"); System.exit(1);
        }
    }
}
