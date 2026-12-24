package com.pyding.trade_hub.data;

import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public final class TradeRecord {
    public UUID id;
    public UUID owner;
    public String ownerName;
    public ItemStack offered;
    public int offeredCount;
    public ItemStack wanted;
    public int wantedCount;
    public boolean auction;
    public boolean enabled = true;
    public long endsAt;
    public UUID leader;
    public String leaderName = "";
    public int highestBid;
    public TradeRecord(UUID id, UUID owner, String ownerName, ItemStack offered, int offeredCount, ItemStack wanted, int wantedCount, boolean auction, long endsAt) {
        this.id=id; this.owner=owner; this.ownerName=ownerName; this.offered=offered.copyWithCount(1); this.offeredCount=offeredCount; this.wanted=wanted.copyWithCount(1); this.wantedCount=wantedCount; this.auction=auction; this.endsAt=endsAt;
    }
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag t=new CompoundTag(); t.store("id", net.minecraft.core.UUIDUtil.CODEC, id); t.store("owner", net.minecraft.core.UUIDUtil.CODEC, owner); t.putString("ownerName",ownerName);
        t.put("offered",StackIO.save(offered, registries)); t.putInt("offeredCount",offeredCount);
        t.put("wanted",StackIO.save(wanted, registries)); t.putInt("wantedCount",wantedCount);
        t.putBoolean("auction",auction); t.putBoolean("enabled",enabled); t.putLong("endsAt",endsAt);
        if(leader!=null)t.store("leader", net.minecraft.core.UUIDUtil.CODEC, leader); t.putString("leaderName",leaderName); t.putInt("highestBid",highestBid); return t;
    }
    public static TradeRecord load(CompoundTag t, HolderLookup.Provider registries) {
        TradeRecord r=new TradeRecord(t.read("id", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(),t.read("owner", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(),t.getStringOr("ownerName", ""),StackIO.load(t.getCompoundOrEmpty("offered"), registries),t.getIntOr("offeredCount", 0),StackIO.load(t.getCompoundOrEmpty("wanted"), registries),t.getIntOr("wantedCount", 0),t.getBooleanOr("auction", false),t.getLongOr("endsAt", 0L));
        r.enabled=t.getBooleanOr("enabled", false); if(t.contains("leader"))r.leader=t.read("leader", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(); r.leaderName=t.getStringOr("leaderName", ""); r.highestBid=t.getIntOr("highestBid", 0); return r;
    }
}
