package com.pyding.trade_hub.config;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import java.util.function.Supplier;

public final class TradeConfig {
    private static final Properties VALUES = new Properties();
    public static final Supplier<Integer> MAX_LISTINGS = () -> number("maxActiveListings",20,20,1000);
    public static final Supplier<Integer> MAX_AMOUNT = () -> number("maxItemAmount",100000,1,1000000);
    public static final Supplier<String> PREMIUM_URL = () -> VALUES.getProperty("premiumNamesUrl","");
    public static final Supplier<Integer> PREMIUM_REFRESH_MINUTES = () -> number("premiumRefreshMinutes",60,5,1440);

    private static int number(String key, int fallback, int min, int max) {
        try { return Math.max(min, Math.min(max, Integer.parseInt(VALUES.getProperty(key)))); }
        catch (NumberFormatException e) { return fallback; }
    }

    public static void load(Path directory) {
        Path path = directory.resolve("trade_hub.properties");
        try {
            Files.createDirectories(directory);
            if (Files.exists(path)) {
                try (InputStream in = Files.newInputStream(path)) { VALUES.load(in); }
            } else {
                VALUES.setProperty("maxActiveListings","20");
                VALUES.setProperty("maxItemAmount","100000");
                VALUES.setProperty("premiumNamesUrl","");
                VALUES.setProperty("premiumRefreshMinutes","60");
                try (OutputStream out = Files.newOutputStream(path)) { VALUES.store(out,"Trade Hub"); }
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
