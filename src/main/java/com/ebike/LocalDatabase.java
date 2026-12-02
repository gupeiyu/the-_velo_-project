package com.ebike;

import java.io.*;
import java.net.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.sql.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Project-owned local MariaDB instance. Never changes system services or other databases. */
public final class LocalDatabase {
    private final Path project, runtime, data, stateFile;
    private final Properties settings,state;
    private final int port;
    private LocalDatabase(Path project) throws IOException {
        this.project=project.toAbsolutePath().normalize();runtime=this.project.resolve("runtime");data=runtime.resolve("database");
        stateFile=runtime.resolve("local-state.properties");settings=read(this.project.resolve("config/local-database.properties"));state=read(stateFile);
        port=Integer.parseInt(settings.getProperty("local.port","33087"));
        if(port<1024||port>65535)throw new IllegalArgumentException("Invalid local database port");
    }
    public static boolean enabled() {
        try{return Boolean.parseBoolean(read(Path.of("config/local-database.properties")).getProperty("local.enabled","false"));}
        catch(IOException e){return false;}
    }
    public static void disable() throws IOException {
        Path path=Path.of("config/local-database.properties");Properties p=read(path);p.setProperty("local.enabled","false");save(path,p);
    }
    public static AppConfig ensureRunning(Path project,Consumer<String> progress) throws Exception {
        LocalDatabase local=new LocalDatabase(project);Files.createDirectories(local.runtime);
        try(FileChannel channel=FileChannel.open(local.runtime.resolve("startup.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE)) {
            FileLock lock=null;long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(55);
            while(lock==null&&System.nanoTime()<until) {
                try{lock=channel.tryLock();}catch(OverlappingFileLockException ignored){}
                if(lock==null)Thread.sleep(200);
            }
            if(lock==null)throw new IOException("Another local database setup is still running. Retry shortly.");
            try{return local.prepare(progress);}finally{lock.release();}
        }
    }
    private AppConfig prepare(Consumer<String> progress) throws Exception {
        if(state.getProperty("root.password")==null) {
            if(Files.exists(data))throw new IOException("Database data exists without its state file. Restore runtime/local-state.properties before continuing.");
            state.setProperty("root.password",secret());state.setProperty("app.password",secret());save(stateFile,state);
        }
        AppConfig app=appConfig();
        if("true".equals(state.getProperty("setup.complete"))&&canConnect(app)) {
            saveAppConfig(app);progress.accept("数据库已就绪");return app;
        }
        Path bin=serverBin();
        if(!Files.exists(runtime.resolve("installed.ok"))) {
            progress.accept("正在初始化本机数据库，首次启动可能需要片刻…");
            Process install=new ProcessBuilder(bin.resolve("mariadb-install-db.exe").toString(),"--datadir="+data,"--port="+port,"--silent")
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(runtime.resolve("install.log").toFile())).start();
            if(!install.waitFor(60,TimeUnit.SECONDS)){install.destroyForcibly();throw new IOException("Database installation timed out; see runtime/install.log");}
            if(install.exitValue()!=0)throw new IOException("Database installation failed; see runtime/install.log");
            Files.writeString(runtime.resolve("installed.ok"),"installed\n",StandardCharsets.UTF_8);
        }
        if(!listening()) {
            progress.accept("正在启动项目专用数据库…");
            Process process=new ProcessBuilder(bin.resolve("mariadbd.exe").toString(),"--no-defaults","--basedir="+bin.getParent(),
                    "--datadir="+data,"--port="+port,"--bind-address=127.0.0.1","--max-connections=30","--innodb-buffer-pool-size=64M",
                    "--log-error="+runtime.resolve("database.log"))
                    .directory(runtime.toFile()).redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.appendTo(runtime.resolve("server-output.log").toFile())).start();
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
            while(!listening()&&process.isAlive()&&System.nanoTime()<until)Thread.sleep(150);
            if(!listening())throw new IOException("Local database could not start; see runtime/database.log");
        }
        if("true".equals(state.getProperty("setup.complete"))) {
            waitForApp(app);saveAppConfig(app);progress.accept("数据库已就绪");return app;
        }
        progress.accept("正在创建项目数据库与登录账号…");
        try(Connection root=rootConnection()) {
            try(Statement statement=root.createStatement()) {
                // Passwords are fresh random hexadecimal strings, never read from external SQL input.
                statement.execute("CREATE DATABASE IF NOT EXISTS velo_rental CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
                statement.execute("CREATE USER IF NOT EXISTS 'velo_app'@'localhost' IDENTIFIED BY '"+state.getProperty("app.password")+"'");
                statement.execute("GRANT SELECT,INSERT,UPDATE,CREATE,INDEX,REFERENCES ON velo_rental.* TO 'velo_app'@'localhost'");
                if(!"true".equals(state.getProperty("root.secured"))) {
                    statement.execute("ALTER USER 'root'@'localhost' IDENTIFIED BY '"+state.getProperty("root.password")+"'");
                    state.setProperty("root.secured","true");save(stateFile,state);
                }
            }
        }
        Database db=new Database(app);db.initialize();
        long admins=db.read(c->Database.one(c,"SELECT COUNT(*) FROM users WHERE role='ADMIN'",r->r.getLong(1)));
        if(admins==0)new AuthService(db).bootstrapAdmin("admin","Admin12345!");
        if(!"true".equals(state.getProperty("demo.created"))) {DemoData.seed(db);state.setProperty("demo.created","true");}
        saveAppConfig(app);state.setProperty("setup.complete","true");save(stateFile,state);progress.accept("数据库与账号已准备完成");return app;
    }
    private AppConfig appConfig() {
        return new AppConfig("jdbc:mysql://127.0.0.1:"+port+"/velo_rental?characterEncoding=UTF-8&connectionTimeZone=Asia/Shanghai&sslMode=DISABLED",
                "velo_app",state.getProperty("app.password"),"zh");
    }
    private void saveAppConfig(AppConfig app) throws IOException {
        Properties p=new Properties();p.setProperty("db.url",app.url());p.setProperty("db.user",app.user());p.setProperty("db.password",app.password());p.setProperty("app.language",app.language());
        save(project.resolve("config/app.properties"),p);
    }
    private boolean listening() {
        try(Socket socket=new Socket()){socket.connect(new InetSocketAddress("127.0.0.1",port),250);return true;}
        catch(IOException e){return false;}
    }
    private boolean canConnect(AppConfig app) {
        try(Connection c=new Database(app).connect()){return c.isValid(2)&&ownsDataDirectory(c);}catch(SQLException|IOException e){return false;}
    }
    private void waitForApp(AppConfig app) throws Exception {
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(System.nanoTime()<until){if(canConnect(app))return;Thread.sleep(200);}
        throw new IOException("Project database credentials were not accepted. Check the configured port and runtime/database.log.");
    }
    private Connection rootConnection() throws Exception {
        String url="jdbc:mysql://127.0.0.1:"+port+"/?sslMode=DISABLED&connectTimeout=1500&socketTimeout=5000";
        SQLException last=null;long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(System.nanoTime()<until) {
            try{return owned(DriverManager.getConnection(url,"root",state.getProperty("root.password")));}
            catch(SQLException e){last=e;}
            if(!"true".equals(state.getProperty("root.secured")))try{return owned(DriverManager.getConnection(url,"root",""));}catch(SQLException e){last=e;}
            Thread.sleep(200);
        }
        throw new IOException("Could not initialize the local database. The port may be in use by another program.",last);
    }
    private Connection owned(Connection connection) throws SQLException,IOException {
        if(ownsDataDirectory(connection))return connection;
        connection.close();throw new IOException("The configured port belongs to another database. Choose a different local.port; no changes were made to that server.");
    }
    private boolean ownsDataDirectory(Connection connection) throws SQLException,IOException {
        try(Statement s=connection.createStatement();ResultSet r=s.executeQuery("SELECT @@datadir")) {
            return r.next()&&Path.of(r.getString(1)).toRealPath().equals(data.toRealPath());
        }
    }
    private Path serverBin() throws IOException {
        String configured=settings.getProperty("local.server.bin");
        if(configured!=null&&Files.isRegularFile(Path.of(configured,"mariadbd.exe")))return Path.of(configured);
        Path programFiles=Path.of(System.getenv().getOrDefault("ProgramFiles","C:/Program Files"));
        try(var children=Files.list(programFiles)) {
            return children.filter(p->p.getFileName().toString().startsWith("MariaDB"))
                    .map(p->p.resolve("bin")).filter(p->Files.isRegularFile(p.resolve("mariadbd.exe"))&&Files.isRegularFile(p.resolve("mariadb-install-db.exe")))
                    .sorted(Comparator.reverseOrder()).findFirst().orElseThrow(()->new IOException("MariaDB is not installed. Use the database setup window to connect to MySQL instead."));
        }
    }
    public static void stop(Path project) throws Exception {
        LocalDatabase local=new LocalDatabase(project);if(!local.listening())return;
        try(Connection root=local.rootConnection();Statement statement=root.createStatement()){statement.execute("SHUTDOWN");}
    }
    private static String secret() {byte[] bytes=new byte[24];new SecureRandom().nextBytes(bytes);return HexFormat.of().formatHex(bytes);}
    private static Properties read(Path path) throws IOException {
        Properties p=new Properties();if(Files.exists(path))try(Reader in=Files.newBufferedReader(path,StandardCharsets.UTF_8)){p.load(in);}return p;
    }
    private static void save(Path path,Properties properties) throws IOException {
        Files.createDirectories(path.getParent());Path temporary=Files.createTempFile(path.getParent(),"local-",".tmp");
        try(Writer writer=Files.newBufferedWriter(temporary,StandardCharsets.UTF_8)){properties.store(writer,"Project-local database settings. Keep with the project.");}
        try{Files.move(temporary,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
        catch(AtomicMoveNotSupportedException e){Files.move(temporary,path,StandardCopyOption.REPLACE_EXISTING);}
    }
}
