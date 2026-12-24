package com.pyding.trade_hub.network;

import com.pyding.trade_hub.TradeHub;
import com.pyding.trade_hub.network.TradeNetwork.*;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class Transport {
    private static final ResourceLocation REQUEST = new ResourceLocation(TradeHub.ID,"request");
    public static final ResourceLocation SNAPSHOT = new ResourceLocation(TradeHub.ID,"snapshot");
    public static final ResourceLocation NOTICE = new ResourceLocation(TradeHub.ID,"notice");

    public static void init() {
        ServerPlayNetworking.registerGlobalReceiver(REQUEST, (server, player, listener, buf, sender) -> {
            Request request = Request.decode(buf);
            server.execute(() -> request.handle(player));
        });
    }

    static void send(Request request) {
        var buf = PacketByteBufs.create();
        Request.encode(request, buf);
        ClientPlayNetworking.send(REQUEST, buf);
    }

    static void send(ServerPlayer player, Snapshot snapshot) {
        var buf = PacketByteBufs.create();
        Snapshot.encode(snapshot, buf);
        ServerPlayNetworking.send(player, SNAPSHOT, buf);
    }

    static void send(ServerPlayer player, Notice notice) {
        var buf = PacketByteBufs.create();
        Notice.encode(notice, buf);
        ServerPlayNetworking.send(player, NOTICE, buf);
    }
}
