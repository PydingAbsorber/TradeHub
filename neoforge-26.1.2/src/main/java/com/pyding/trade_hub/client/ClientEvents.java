package com.pyding.trade_hub.client;

import com.pyding.trade_hub.TradeHub;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;

@EventBusSubscriber(modid = TradeHub.ID, value = Dist.CLIENT)
public final class ClientEvents {
    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(ClientBridge.KEY);
        NeoForge.EVENT_BUS.addListener((InputEvent.Key key) -> ClientBridge.key());
    }
}
