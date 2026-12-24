package com.pyding.trade_hub.client;

import com.pyding.trade_hub.network.Transport;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class TradeClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        KeyBindingHelper.registerKeyBinding(ClientBridge.KEY);
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientBridge.key());
        ClientPlayNetworking.registerGlobalReceiver(Transport.SNAPSHOT, (client, listener, buf, sender) ->
            ClientBridge.snapshot(buf.readNbt()));
        ClientPlayNetworking.registerGlobalReceiver(Transport.NOTICE, (client, listener, buf, sender) ->
            ClientBridge.notice(buf.readUtf(128)));
    }
}
