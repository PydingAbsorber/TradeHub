package com.pyding.trade_hub.network;

import com.pyding.trade_hub.TradeHub;
import com.pyding.trade_hub.client.ClientBridge;
import com.pyding.trade_hub.network.TradeNetwork.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class Transport {
    private Transport() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(RequestPacket.TYPE, RequestPacket.CODEC,
            (packet, ctx) -> packet.value().handle((ServerPlayer) ctx.player()));
        registrar.playToClient(SnapshotPacket.TYPE, SnapshotPacket.CODEC,
            (packet, ctx) -> ClientBridge.snapshot(packet.value().data()));
        registrar.playToClient(NoticePacket.TYPE, NoticePacket.CODEC,
            (packet, ctx) -> ClientBridge.notice(packet.value().translationKey()));
    }

    static void send(Request request) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new RequestPacket(request));
    }

    static void send(ServerPlayer player, Snapshot snapshot) {
        PacketDistributor.sendToPlayer(player, new SnapshotPacket(snapshot));
    }

    static void send(ServerPlayer player, Notice notice) {
        PacketDistributor.sendToPlayer(player, new NoticePacket(notice));
    }

    private record RequestPacket(Request value) implements CustomPacketPayload {
        static final Type<RequestPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TradeHub.ID, "request"));
        static final StreamCodec<FriendlyByteBuf, RequestPacket> CODEC = StreamCodec.of(
            (buf, packet) -> Request.encode(packet.value(), buf), buf -> new RequestPacket(Request.decode(buf)));

        @Override
        public Type<RequestPacket> type() {
            return TYPE;
        }
    }

    private record SnapshotPacket(Snapshot value) implements CustomPacketPayload {
        static final Type<SnapshotPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TradeHub.ID, "snapshot"));
        static final StreamCodec<FriendlyByteBuf, SnapshotPacket> CODEC = StreamCodec.of(
            (buf, packet) -> Snapshot.encode(packet.value(), buf), buf -> new SnapshotPacket(Snapshot.decode(buf)));

        @Override
        public Type<SnapshotPacket> type() {
            return TYPE;
        }
    }

    private record NoticePacket(Notice value) implements CustomPacketPayload {
        static final Type<NoticePacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TradeHub.ID, "notice"));
        static final StreamCodec<FriendlyByteBuf, NoticePacket> CODEC = StreamCodec.of(
            (buf, packet) -> Notice.encode(packet.value(), buf), buf -> new NoticePacket(Notice.decode(buf)));

        @Override
        public Type<NoticePacket> type() {
            return TYPE;
        }
    }
}
