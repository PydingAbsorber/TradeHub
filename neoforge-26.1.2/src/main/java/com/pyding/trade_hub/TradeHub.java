package com.pyding.trade_hub;

import com.pyding.trade_hub.command.TradeCommands;
import com.pyding.trade_hub.config.TradeConfig;
import com.pyding.trade_hub.item.CharterItem;
import com.pyding.trade_hub.network.Transport;
import com.pyding.trade_hub.server.TradeUtils;

import net.minecraft.world.item.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.minecraft.core.registries.Registries;
import java.util.function.Supplier;

@Mod(TradeHub.ID)
public final class TradeHub {
    public static final String ID = "trade_hub";
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    public static final Supplier<SoundEvent> BUTTON_SOUND = SOUNDS.register("trade_hub_button", () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(ID, "trade_hub_button")));
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, ID);
    public static final Supplier<Item> CHARTER = ITEMS.register("trade_charter", () -> new CharterItem(new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath(ID,"trade_charter"))).stacksTo(1)));
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, ID);
    public static final Supplier<CreativeModeTab> TAB = TABS.register("trade_hub", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.trade_hub")).icon(() -> new ItemStack(CHARTER.get())).displayItems((params, output) -> output.accept(CHARTER.get())).build());
    public TradeHub(IEventBus bus, ModContainer container) {
        ITEMS.register(bus);
        SOUNDS.register(bus);
        TABS.register(bus);
        container.registerConfig(ModConfig.Type.SERVER, TradeConfig.SPEC);
        bus.addListener(Transport::register);
        var events = NeoForge.EVENT_BUS;
        events.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) ->
            TradeUtils.firstJoin(e.getEntity()));
        events.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> TradeUtils.serverTick(e.getServer()));
        events.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) ->
            TradeCommands.register(e.getDispatcher()));
    }
}
