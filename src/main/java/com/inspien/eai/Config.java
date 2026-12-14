package com.inspien.eai;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Reads config.properties (UTF-8, so the Korean applicant name survives). */
public final class Config {

    private final Properties props = new Properties();

    private Config() {}

    /** Path can be overridden with -Dconfig=/path/to/file. */
    public static Config load() throws IOException {
        Path path = Path.of(System.getProperty("config", "config.properties"));
        Config config = new Config();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            config.props.load(reader);
        }
        return config;
    }

    /** Fails fast on a missing value instead of passing null around. */
    public String get(String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Missing config value: " + key);
        }
        return value.trim();
    }

    public int getInt(String key) {
        return Integer.parseInt(get(key));
    }
}
