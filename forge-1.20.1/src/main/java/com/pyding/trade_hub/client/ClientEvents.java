package com.pyding.trade_hub.client;

import com.pyding.trade_hub.TradeHub;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.common.MinecraftForge;

@EventBusSubscriber(modid = TradeHub.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(ClientBridge.KEY);
        MinecraftForge.EVENT_BUS.addListener((InputEvent.Key key) -> ClientBridge.key());
    }
}
