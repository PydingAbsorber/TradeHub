package com.pyding.trade_hub.data;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

public final class TradeSavedData extends PlatformSavedData {
    public final Map<UUID,TradeRecord> listings=new LinkedHashMap<>();
    public final Map<UUID,List<ItemStack>> mailbox=new HashMap<>();
    public final Set<UUID> charterRecipients=new HashSet<>();
    public final Set<UUID> bannedPlayers=new HashSet<>();
    public final Set<String> bannedNames=new HashSet<>();
    public static TradeSavedData get(MinecraftServer server) {
        return lookup(server);
    }
    public static TradeSavedData load(CompoundTag t, HolderLookup.Provider registries) {
        TradeSavedData d=new TradeSavedData();
        for(Tag x:t.getList("listings",Tag.TAG_COMPOUND)) {
            try { TradeRecord r=TradeRecord.load((CompoundTag)x, registries); if(!r.offered.isEmpty()&&!r.wanted.isEmpty()&&r.offeredCount>0&&r.wantedCount>0)d.listings.put(r.id,r); } catch(RuntimeException ignored) {}
        }
        for(Tag x:t.getList("mailbox",Tag.TAG_COMPOUND)) {
            CompoundTag e=(CompoundTag)x; if(!e.hasUUID("player"))continue;
            UUID id=e.getUUID("player"); List<ItemStack> items=new ArrayList<>();
            for(Tag y:e.getList("items",Tag.TAG_COMPOUND)) { ItemStack s=StackIO.load((CompoundTag)y, registries); if(!s.isEmpty())items.add(s); }
            d.mailbox.put(id,items);
        }
        for(Tag x:t.getList("charters",Tag.TAG_INT_ARRAY)) { try {d.charterRecipients.add(NbtUtils.loadUUID(x));}catch(RuntimeException ignored){} }
        for(Tag x:t.getList("bannedPlayers",Tag.TAG_INT_ARRAY)) {
            try {d.bannedPlayers.add(NbtUtils.loadUUID(x));} catch(RuntimeException ignored) {}
        }
        for(Tag x:t.getList("bannedNames",Tag.TAG_STRING)) {
            String name=x.getAsString().toLowerCase(Locale.ROOT);
            if(name.matches("[a-z0-9_]{3,16}"))d.bannedNames.add(name);
        }
        return d;
    }
    @Override public CompoundTag writeData(CompoundTag t, HolderLookup.Provider registries) {
        ListTag ls=new ListTag(); for(TradeRecord r:listings.values())ls.add(r.save(registries)); t.put("listings",ls);
        ListTag mail=new ListTag(); for(var entry:mailbox.entrySet()) {
            CompoundTag e=new CompoundTag(); e.putUUID("player",entry.getKey()); ListTag items=new ListTag();
            for(ItemStack s:entry.getValue())items.add(StackIO.save(s, registries)); e.put("items",items); mail.add(e);
        } t.put("mailbox",mail);
        ListTag charters=new ListTag(); for(UUID id:charterRecipients)charters.add(NbtUtils.createUUID(id)); t.put("charters",charters);
        ListTag bannedIds=new ListTag(); for(UUID id:bannedPlayers)bannedIds.add(NbtUtils.createUUID(id)); t.put("bannedPlayers",bannedIds);
        ListTag bannedNamesTag=new ListTag(); for(String name:bannedNames)bannedNamesTag.add(StringTag.valueOf(name)); t.put("bannedNames",bannedNamesTag);
        return t;
    }
}
