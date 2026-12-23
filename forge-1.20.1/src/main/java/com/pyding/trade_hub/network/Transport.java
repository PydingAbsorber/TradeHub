package com.pyding.trade_hub.network;

import com.pyding.trade_hub.TradeHub;
import com.pyding.trade_hub.client.ClientBridge;
import com.pyding.trade_hub.network.TradeNetwork.*;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Transport {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(TradeHub.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Transport() {}

    public static void init() {
        CHANNEL.registerMessage(0, Request.class, Request::encode, Request::decode, (request, context) -> {
            var ctx = context.get();
            ctx.enqueueWork(() -> request.handle(ctx.getSender()));
            ctx.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, Snapshot.class, Snapshot::encode, Snapshot::decode, (snapshot, context) -> {
            var ctx = context.get();
            ctx.enqueueWork(() -> ClientBridge.snapshot(snapshot.data()));
            ctx.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, Notice.class, Notice::encode, Notice::decode, (notice, context) -> {
            var ctx = context.get();
            ctx.enqueueWork(() -> ClientBridge.notice(notice.translationKey()));
            ctx.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void send(Request request) {
        CHANNEL.sendToServer(request);
    }

    static void send(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
