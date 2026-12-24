package com.pyding.trade_hub;

import com.pyding.trade_hub.server.Market;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.storage.WorldSavedData;

public final class Game {
    public final UUID id;
    public final String name;
    final EntityPlayerMP player;

    public Game(EntityPlayerMP player) {
        this.player=player;
        id=player.getUniqueID();
        name=player.getGameProfile().getName();
    }

    public ItemStack get(int slot) { return player.inventory.getStackInSlot(slot); }
    public void set(int slot, ItemStack stack) {
        player.inventory.setInventorySlotContents(slot,stack);
        player.inventory.markDirty();
    }
    public void giveBook() {
        ItemStack stack=new ItemStack(TradeHub.BOOK);
        if (!player.inventory.addItemStackToInventory(stack)) player.dropItem(stack,false);
    }
    public void send(byte[] data) { TradeHub.reply(player,data); }
    public static void request(byte[] data) { TradeHub.request(data); }

    public static final class Data extends WorldSavedData {
        static final String KEY="trade_hub_world";
        final Market market=new Market(this::markDirty);
        public Data() { super(KEY); }
        public Data(String name) { super(name); }
        @Override public void readFromNBT(NBTTagCompound tag) { market.load(tag.getByteArray("market")); }
        @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
            tag.setByteArray("market",market.save());
            return tag;
        }
    }

    public static Market market(MinecraftServer server) {
        net.minecraft.world.World world=server.getWorld(0);
        Data data=(Data)world.getMapStorage().getOrLoadData(Data.class,Data.KEY);
        if (data==null) {
            data=new Data();
            world.getMapStorage().setData(Data.KEY,data);
        }
        return data.market;
    }
}
