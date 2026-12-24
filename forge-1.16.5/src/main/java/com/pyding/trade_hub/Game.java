package com.pyding.trade_hub;

import com.pyding.trade_hub.server.Market;
import java.util.UUID;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.storage.WorldSavedData;

public final class Game {
    public final UUID id;
    public final String name;
    final ServerPlayerEntity player;

    public Game(ServerPlayerEntity player) {
        this.player=player;
        id=player.getUUID();
        name=player.getGameProfile().getName();
    }

    public ItemStack get(int slot) { return player.inventory.getItem(slot); }
    public void set(int slot, ItemStack stack) {
        player.inventory.setItem(slot,stack);
        player.inventory.setChanged();
    }
    public void giveBook() {
        ItemStack stack=new ItemStack(TradeHub.BOOK.get());
        if (!player.inventory.add(stack)) player.drop(stack,false);
    }
    public void send(byte[] data) { TradeHub.reply(player,data); }
    public static void request(byte[] data) { TradeHub.request(data); }

    public static final class Data extends WorldSavedData {
        static final String KEY="trade_hub_world";
        final Market market=new Market(this::setDirty);
        public Data() { super(KEY); }
        public Data(String name) { super(name); }
        @Override public void load(CompoundNBT tag) { market.load(tag.getByteArray("market")); }
        @Override public CompoundNBT save(CompoundNBT tag) {
            tag.putByteArray("market",market.save());
            return tag;
        }
    }

    public static Market market(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(Data::new,Data.KEY).market;
    }
}
