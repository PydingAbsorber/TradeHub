package com.pyding.trade_hub.network;

import com.pyding.trade_hub.data.TradeRecord;
import com.pyding.trade_hub.data.TradeSavedData;
import com.pyding.trade_hub.server.TradeUtils;
import com.pyding.trade_hub.TradeHub;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class TradeNetwork {
    private static final String VERSION="3";
    private static final Set<ServerPlayer> viewers = Collections.newSetFromMap(new WeakHashMap<>());
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(new ResourceLocation(TradeHub.ID,"main"),()->VERSION,VERSION::equals,VERSION::equals);
    private TradeNetwork() {}
    public static void init() {
        CHANNEL.registerMessage(0,Request.class,Request::encode,Request::decode,Request::handle);
        CHANNEL.registerMessage(1,Snapshot.class,Snapshot::encode,Snapshot::decode,Snapshot::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2,Notice.class,Notice::encode,Notice::decode,Notice::handle);
    }
    public static void send(Request request) {CHANNEL.sendToServer(request);}
    public static void sendSnapshot(ServerPlayer player, boolean open) {
        if (open) viewers.add(player);
        TradeSavedData data = TradeSavedData.get(player.server);
        sendPages(player, open, data, pages(data.listings.values()));
    }

    public static void broadcast(MinecraftServer server) {
        List<ListTag> parts = null;
        TradeSavedData data = TradeSavedData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!viewers.contains(player)) continue;
            if (parts == null) parts = pages(data.listings.values());
            sendPages(player, false, data, parts);
        }
    }

    // readNbt accounts for the in-memory tag tree, not just bytes on the wire.
    public static List<ListTag> pages(Collection<TradeRecord> records) {
        List<ListTag> parts = new ArrayList<>();
        ListTag part = new ListTag();
        int size = 0;
        for (TradeRecord record : records) {
            CompoundTag tag = record.save();
            int cost = tag.sizeInBytes() + 8;
            if (!part.isEmpty() && size + cost > 512 * 1024) {
                parts.add(part);
                part = new ListTag();
                size = 0;
            }
            part.add(tag);
            size += cost;
        }
        parts.add(part);
        return parts;
    }

    private static void sendPages(ServerPlayer player, boolean open, TradeSavedData data, List<ListTag> parts) {
        CompoundTag header = new CompoundTag();
        header.putInt("limit", TradeUtils.limit(player));
        header.putInt("mine", TradeUtils.count(data, player.getUUID()));
        header.putInt("mail", data.mailbox.getOrDefault(player.getUUID(), List.of()).size());
        header.putUUID("self", player.getUUID());
        header.putBoolean("open", open);
        header.putLong("serverTime", System.currentTimeMillis());
        for (int i = 0; i < parts.size(); i++) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), Snapshot.page(header, parts, i));
        }
    }

    public record Request(String action,UUID id,int slot,int amount,int wantedCount,String wanted,CompoundTag tag,boolean auction,int minutes) {
        public static void encode(Request r,FriendlyByteBuf b) {b.writeUtf(r.action,24);b.writeUUID(r.id);b.writeInt(r.slot);b.writeInt(r.amount);b.writeInt(r.wantedCount);b.writeUtf(r.wanted,256);b.writeNbt(r.tag);b.writeBoolean(r.auction);b.writeInt(r.minutes);}
        public static Request decode(FriendlyByteBuf b) {return new Request(b.readUtf(24),b.readUUID(),b.readInt(),b.readInt(),b.readInt(),b.readUtf(256),b.readNbt(),b.readBoolean(),b.readInt());}
        public static void handle(Request r,Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context ctx=supplier.get();ctx.enqueueWork(()->{
                ServerPlayer p=ctx.getSender();if(p==null)return;
                switch(r.action){
                    case "open" -> TradeUtils.open(p);
                    case "close" -> viewers.remove(p);
                    case "create" -> TradeUtils.create(p,r.slot,r.amount,r.wanted,r.wantedCount,r.tag,r.auction,r.minutes);
                    case "buy" -> TradeUtils.buy(p,r.id);
                    case "bid" -> TradeUtils.bid(p,r.id,r.amount);
                    case "delete" -> TradeUtils.manage(p,r.id,true);
                    case "toggle" -> TradeUtils.manage(p,r.id,false);
                    case "claim" -> TradeUtils.claim(p);
                }
            });ctx.setPacketHandled(true);
        }
    }
    public static void sendNotice(ServerPlayer player, String key) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Notice(key));
    }
    public record Notice(String translationKey) {
        public static void encode(Notice n, FriendlyByteBuf buf) {
            buf.writeUtf(n.translationKey, 128);
        }
        public static Notice decode(FriendlyByteBuf buf) {
            return new Notice(buf.readUtf(128));
        }
        public static void handle(Notice notice, Supplier<NetworkEvent.Context> supplier) {
            NetworkEvent.Context context = supplier.get();
            context.enqueueWork(() -> com.pyding.trade_hub.client.ClientBridge.notice(notice.translationKey));
            context.setPacketHandled(true);
        }
    }
    public record Snapshot(CompoundTag data) {
        public static Snapshot page(CompoundTag header, List<ListTag> parts, int index) {
            CompoundTag tag = header.copy();
            tag.putBoolean("first", index == 0);
            tag.putBoolean("last", index == parts.size() - 1);
            tag.put("records", parts.get(index));
            return new Snapshot(tag);
        }

        public static void encode(Snapshot s,FriendlyByteBuf b){b.writeNbt(s.data);}
        public static Snapshot decode(FriendlyByteBuf b){return new Snapshot(b.readNbt());}
        public static void handle(Snapshot s,Supplier<NetworkEvent.Context> supplier){NetworkEvent.Context ctx=supplier.get();ctx.enqueueWork(()->com.pyding.trade_hub.client.ClientBridge.snapshot(s.data));ctx.setPacketHandled(true);}
    }
    public static Request request(String action,UUID id,int slot,int amount,int wantedCount,String wanted,CompoundTag tag,boolean auction,int minutes){return new Request(action,id,slot,amount,wantedCount,wanted,tag,auction,minutes);}
}
