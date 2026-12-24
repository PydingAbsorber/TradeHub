package com.pyding.trade_hub.network;

import com.pyding.trade_hub.data.TradeRecord;
import com.pyding.trade_hub.data.TradeSavedData;
import com.pyding.trade_hub.server.TradeUtils;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public final class TradeNetwork {
    private static final Set<ServerPlayer> viewers = Collections.newSetFromMap(new WeakHashMap<>());
    private TradeNetwork() {}

    public static void send(Request request) {
        Transport.send(request);
    }
    public static void sendSnapshot(ServerPlayer player, boolean open) {
        if (open) viewers.add(player);
        TradeSavedData data = TradeSavedData.get(player.level().getServer());
        sendPages(player, open, data, pages(data.listings.values(), player.level().getServer().registryAccess()));
    }

    public static void broadcast(MinecraftServer server) {
        List<ListTag> parts = null;
        TradeSavedData data = TradeSavedData.get(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!viewers.contains(player)) continue;
            if (parts == null) parts = pages(data.listings.values(), server.registryAccess());
            sendPages(player, false, data, parts);
        }
    }

    // readNbt accounts for the in-memory tag tree, not just bytes on the wire.
    public static List<ListTag> pages(Collection<TradeRecord> records, HolderLookup.Provider registries) {
        List<ListTag> parts = new ArrayList<>();
        ListTag part = new ListTag();
        int size = 0;
        for (TradeRecord record : records) {
            CompoundTag tag = record.save(registries);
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
        header.store("self", net.minecraft.core.UUIDUtil.CODEC, player.getUUID());
        header.putBoolean("open", open);
        header.putLong("serverTime", System.currentTimeMillis());
        for (int i = 0; i < parts.size(); i++) {
            Transport.send(player, Snapshot.page(header, parts, i));
        }
    }

    public record Request(String action,UUID id,int slot,int amount,int wantedCount,String wanted,CompoundTag tag,boolean auction,int minutes) {
        public static void encode(Request r,FriendlyByteBuf b) {b.writeUtf(r.action,24);b.writeUUID(r.id);b.writeInt(r.slot);b.writeInt(r.amount);b.writeInt(r.wantedCount);b.writeUtf(r.wanted,256);b.writeNbt(r.tag);b.writeBoolean(r.auction);b.writeInt(r.minutes);}
        public static Request decode(FriendlyByteBuf b) {return new Request(b.readUtf(24),b.readUUID(),b.readInt(),b.readInt(),b.readInt(),b.readUtf(256),b.readNbt(),b.readBoolean(),b.readInt());}
        public void handle(ServerPlayer p) {
            switch (action) {
                case "open" -> TradeUtils.open(p);
                case "close" -> viewers.remove(p);
                case "create" -> TradeUtils.create(p,slot,amount,wanted,wantedCount,tag,auction,minutes);
                case "buy" -> TradeUtils.buy(p,id);
                case "bid" -> TradeUtils.bid(p,id,amount);
                case "delete" -> TradeUtils.manage(p,id,true);
                case "toggle" -> TradeUtils.manage(p,id,false);
                case "claim" -> TradeUtils.claim(p);
            }
        }
    }
    public static void sendNotice(ServerPlayer player, String key) {
        Transport.send(player, new Notice(key));
    }
    public record Notice(String translationKey) {
        public static void encode(Notice n, FriendlyByteBuf buf) {
            buf.writeUtf(n.translationKey, 128);
        }
        public static Notice decode(FriendlyByteBuf buf) {
            return new Notice(buf.readUtf(128));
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
    }
    public static Request request(String action,UUID id,int slot,int amount,int wantedCount,String wanted,CompoundTag tag,boolean auction,int minutes){return new Request(action,id,slot,amount,wantedCount,wanted,tag,auction,minutes);}
}
