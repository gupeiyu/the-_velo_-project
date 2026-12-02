package com.ebike;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Properties;

public record AppConfig(String url, String user, String password, String language) {
    public static AppConfig load() throws IOException {
        Properties p = new Properties();
        Path file = Path.of("config", "app.properties");
        if (Files.exists(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) { p.load(r); }
        }
        String url = value(p, "EBIKE_DB_URL", "db.url",
                "jdbc:mysql://127.0.0.1:3306/ebike_rental?characterEncoding=UTF-8&connectionTimeZone=Asia/Shanghai");
        if (!url.startsWith("jdbc:mysql:") && !url.startsWith("jdbc:mariadb:")) {
            throw new AppException("config.url");
        }
        return new AppConfig(url, value(p,"EBIKE_DB_USER","db.user","ebike"),
                value(p,"EBIKE_DB_PASSWORD","db.password",""),
                value(p,"EBIKE_LANG","app.language","zh"));
    }
    private static String value(Properties p, String env, String key, String fallback) {
        String v = System.getenv(env);
        return v != null ? v : p.getProperty(key, fallback);
    }
}
