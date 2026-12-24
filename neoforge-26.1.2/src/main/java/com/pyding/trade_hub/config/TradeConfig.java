package com.pyding.trade_hub.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class TradeConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MAX_LISTINGS;
    public static final ModConfigSpec.IntValue MAX_AMOUNT;
    public static final ModConfigSpec.ConfigValue<String> PREMIUM_URL;
    public static final ModConfigSpec.IntValue PREMIUM_REFRESH_MINUTES;
    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MAX_LISTINGS = b.defineInRange("maxActiveListings", 20, 20, 1000);
        MAX_AMOUNT = b.defineInRange("maxItemAmount", 100000, 1, 1000000);
        PREMIUM_URL = b.define("premiumNamesUrl", "");
        PREMIUM_REFRESH_MINUTES = b.defineInRange("premiumRefreshMinutes", 60, 5, 1440);
        SPEC = b.build();
    }
    private TradeConfig() {}
}
