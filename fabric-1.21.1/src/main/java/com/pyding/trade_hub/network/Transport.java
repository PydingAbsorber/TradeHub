package com.pyding.trade_hub.network;

import com.pyding.trade_hub.TradeHub;
import com.pyding.trade_hub.network.TradeNetwork.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class Transport {
    public static void init() {
        PayloadTypeRegistry.playC2S().register(RequestPacket.TYPE, RequestPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(SnapshotPacket.TYPE, SnapshotPacket.CODEC);
        PayloadTypeRegistry.playS2C().register(NoticePacket.TYPE, NoticePacket.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RequestPacket.TYPE,
            (packet, context) -> packet.value().handle(context.player()));
    }

    static void send(Request request) {
        ClientPlayNetworking.send(new RequestPacket(request));
    }

    static void send(ServerPlayer player, Snapshot snapshot) {
        ServerPlayNetworking.send(player, new SnapshotPacket(snapshot));
    }

    static void send(ServerPlayer player, Notice notice) {
        ServerPlayNetworking.send(player, new NoticePacket(notice));
    }

    public record RequestPacket(Request value) implements CustomPacketPayload {
        public static final Type<RequestPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TradeHub.ID, "request"));
        static final StreamCodec<FriendlyByteBuf, RequestPacket> CODEC = StreamCodec.of(
            (buf, packet) -> Request.encode(packet.value(), buf), buf -> new RequestPacket(Request.decode(buf)));

        @Override
        public Type<RequestPacket> type() {
            return TYPE;
        }
    }

    public record SnapshotPacket(Snapshot value) implements CustomPacketPayload {
        public static final Type<SnapshotPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TradeHub.ID, "snapshot"));
        static final StreamCodec<FriendlyByteBuf, SnapshotPacket> CODEC = StreamCodec.of(
            (buf, packet) -> Snapshot.encode(packet.value(), buf), buf -> new SnapshotPacket(Snapshot.decode(buf)));

        @Override
        public Type<SnapshotPacket> type() {
            return TYPE;
        }
    }

    public record NoticePacket(Notice value) implements CustomPacketPayload {
        public static final Type<NoticePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TradeHub.ID, "notice"));
        static final StreamCodec<FriendlyByteBuf, NoticePacket> CODEC = StreamCodec.of(
            (buf, packet) -> Notice.encode(packet.value(), buf), buf -> new NoticePacket(Notice.decode(buf)));

        @Override
        public Type<NoticePacket> type() {
            return TYPE;
        }
    }
}
