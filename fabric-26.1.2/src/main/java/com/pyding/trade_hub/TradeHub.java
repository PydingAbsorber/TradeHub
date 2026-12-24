package com.pyding.trade_hub;

import com.pyding.trade_hub.command.TradeCommands;
import com.pyding.trade_hub.config.TradeConfig;
import com.pyding.trade_hub.item.CharterItem;
import com.pyding.trade_hub.network.Transport;
import com.pyding.trade_hub.server.TradeUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.*;
import java.util.function.Supplier;

public final class TradeHub implements ModInitializer {
    public static final String ID = "trade_hub";
    private static final Identifier BOOK = Identifier.tryBuild(ID, "trade_charter");
    private static final Identifier CLICK = Identifier.tryBuild(ID, "trade_hub_button");
    private static final Item ITEM = new CharterItem(new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath(ID,"trade_charter"))).stacksTo(1));
    private static final SoundEvent SOUND = SoundEvent.createVariableRangeEvent(CLICK);
    public static final Supplier<Item> CHARTER = () -> ITEM;
    public static final Supplier<SoundEvent> BUTTON_SOUND = () -> SOUND;

    @Override public void onInitialize() {
        TradeConfig.load(FabricLoader.getInstance().getConfigDir());
        Registry.register(BuiltInRegistries.ITEM, BOOK, ITEM);
        Registry.register(BuiltInRegistries.SOUND_EVENT, CLICK, SOUND);
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Identifier.tryBuild(ID, ID),
            FabricCreativeModeTab.builder().title(Component.translatable("itemGroup.trade_hub"))
                .icon(() -> new ItemStack(ITEM)).displayItems((params, output) -> output.accept(ITEM)).build());
        Transport.init();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> TradeUtils.firstJoin(handler.player));
        ServerTickEvents.END_SERVER_TICK.register(TradeUtils::serverTick);
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> TradeCommands.register(dispatcher));
    }
}
