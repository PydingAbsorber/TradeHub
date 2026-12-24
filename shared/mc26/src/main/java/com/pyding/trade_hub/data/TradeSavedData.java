package com.pyding.trade_hub.data;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

public final class TradeSavedData extends net.minecraft.world.level.saveddata.SavedData {
    public final Map<UUID,TradeRecord> listings=new LinkedHashMap<>();
    public final Map<UUID,List<ItemStack>> mailbox=new HashMap<>();
    public final Set<UUID> charterRecipients=new HashSet<>();
    public final Set<UUID> bannedPlayers=new HashSet<>();
    public final Set<String> bannedNames=new HashSet<>();
    public static TradeSavedData get(MinecraftServer server) {
        var registries = server.registryAccess();
        // Storage keys use the identifier. Bind item codecs to this world's registries.
        var type = new net.minecraft.world.level.saveddata.SavedDataType<>(
            net.minecraft.resources.Identifier.fromNamespaceAndPath("trade_hub", "world"),
            TradeSavedData::new, CompoundTag.CODEC.xmap(tag -> load(tag, registries),
                (TradeSavedData data) -> data.writeData(new CompoundTag(), registries)), null);
        return server.overworld().getDataStorage().computeIfAbsent(type);
    }
    public static TradeSavedData load(CompoundTag t, HolderLookup.Provider registries) {
        TradeSavedData d=new TradeSavedData();
        for(Tag x:t.getListOrEmpty("listings")) {
            try { TradeRecord r=TradeRecord.load((CompoundTag)x, registries); if(!r.offered.isEmpty()&&!r.wanted.isEmpty()&&r.offeredCount>0&&r.wantedCount>0)d.listings.put(r.id,r); } catch(RuntimeException ignored) {}
        }
        for(Tag x:t.getListOrEmpty("mailbox")) {
            CompoundTag e=(CompoundTag)x; if(!e.contains("player"))continue;
            UUID id=e.read("player", net.minecraft.core.UUIDUtil.CODEC).orElseThrow(); List<ItemStack> items=new ArrayList<>();
            for(Tag y:e.getListOrEmpty("items")) { ItemStack s=StackIO.load((CompoundTag)y, registries); if(!s.isEmpty())items.add(s); }
            d.mailbox.put(id,items);
        }
        for(Tag x:t.getListOrEmpty("charters")) { try {d.charterRecipients.add(net.minecraft.core.UUIDUtil.CODEC.parse(NbtOps.INSTANCE, x).getOrThrow());}catch(RuntimeException ignored){} }
        for(Tag x:t.getListOrEmpty("bannedPlayers")) {
            try {d.bannedPlayers.add(net.minecraft.core.UUIDUtil.CODEC.parse(NbtOps.INSTANCE, x).getOrThrow());} catch(RuntimeException ignored) {}
        }
        for(Tag x:t.getListOrEmpty("bannedNames")) {
            String name=x.asString().orElse("").toLowerCase(Locale.ROOT);
            if(name.matches("[a-z0-9_]{3,16}"))d.bannedNames.add(name);
        }
        return d;
    }
    public CompoundTag writeData(CompoundTag t, HolderLookup.Provider registries) {
        ListTag ls=new ListTag(); for(TradeRecord r:listings.values())ls.add(r.save(registries)); t.put("listings",ls);
        ListTag mail=new ListTag(); for(var entry:mailbox.entrySet()) {
            CompoundTag e=new CompoundTag(); e.store("player", net.minecraft.core.UUIDUtil.CODEC, entry.getKey()); ListTag items=new ListTag();
            for(ItemStack s:entry.getValue())items.add(StackIO.save(s, registries)); e.put("items",items); mail.add(e);
        } t.put("mailbox",mail);
        ListTag charters=new ListTag(); for(UUID id:charterRecipients)charters.add(net.minecraft.core.UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, id).getOrThrow()); t.put("charters",charters);
        ListTag bannedIds=new ListTag(); for(UUID id:bannedPlayers)bannedIds.add(net.minecraft.core.UUIDUtil.CODEC.encodeStart(NbtOps.INSTANCE, id).getOrThrow()); t.put("bannedPlayers",bannedIds);
        ListTag bannedNamesTag=new ListTag(); for(String name:bannedNames)bannedNamesTag.add(StringTag.valueOf(name)); t.put("bannedNames",bannedNamesTag);
        return t;
    }
}
