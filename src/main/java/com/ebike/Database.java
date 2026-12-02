package com.ebike;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;

/** A connection per operation. All business writes run in one JDBC transaction. */
public final class Database {
    private final AppConfig config;
    public Database(AppConfig config) { this.config = config; }
    public Connection connect() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user", config.user());
        props.setProperty("password", config.password());
        props.setProperty("connectTimeout", "5000");
        props.setProperty("socketTimeout", "15000");
        return DriverManager.getConnection(config.url(), props);
    }
    @FunctionalInterface public interface Work<T> { T run(Connection c) throws SQLException; }
    @FunctionalInterface public interface Row<T> { T read(ResultSet r) throws SQLException; }
    public <T> T read(Work<T> work) throws SQLException {
        try (Connection c = connect()) { return work.run(c); }
    }
    public <T> T transaction(Work<T> work) throws SQLException {
        try (Connection c = connect()) {
            c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        }
    }
    private static void bind(PreparedStatement ps, Object... args) throws SQLException {
        for (int i=0; i<args.length; i++) {
            Object arg = args[i];
            if (arg instanceof LocalDateTime t) ps.setTimestamp(i+1, Timestamp.valueOf(t));
            else if (arg instanceof Enum<?> e) ps.setString(i+1,e.name());
            else ps.setObject(i+1,arg);
        }
    }
    public static int update(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps=c.prepareStatement(sql)) {
            bind(ps,args); return ps.executeUpdate();
        }
    }
    public static long insert(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement ps=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)) {
            bind(ps,args); ps.executeUpdate();
            try (ResultSet rs=ps.getGeneratedKeys()) {
                if (!rs.next()) throw new SQLException("No generated primary key");
                return rs.getLong(1);
            }
        }
    }
    public static <T> List<T> query(Connection c, String sql, Row<T> row, Object... args) throws SQLException {
        try (PreparedStatement ps=c.prepareStatement(sql)) {
            bind(ps,args);
            try (ResultSet rs=ps.executeQuery()) {
                List<T> result=new ArrayList<>();
                while (rs.next()) result.add(row.read(rs));
                return result;
            }
        }
    }
    public static <T> T one(Connection c, String sql, Row<T> row, Object... args) throws SQLException {
        List<T> list=query(c,sql,row,args);
        if (list.isEmpty()) throw new AppException("error.notFound");
        return list.get(0);
    }
    public void initialize() throws Exception {
        try (var input=Database.class.getResourceAsStream("/schema.sql")) {
            if (input==null) throw new IOExceptionWrapper();
            String sql=new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            try (Connection c=connect(); Statement s=c.createStatement()) {
                // This schema contains no procedures or semicolons inside literals.
                for (String command:sql.replaceAll("(?m)^--.*$", "").split(";")) {
                    if (!command.isBlank()) s.execute(command);
                }
            }
        }
    }
    private static class IOExceptionWrapper extends IllegalStateException {
        IOExceptionWrapper() { super("Missing schema.sql resource"); }
    }
}
