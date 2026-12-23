package com.pyding.trade_hub.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

abstract class PlatformSavedData extends SavedData {
    static TradeSavedData lookup(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            tag -> TradeSavedData.load(tag, server.registryAccess()), TradeSavedData::new, "trade_hub_world");
    }

    protected abstract CompoundTag writeData(CompoundTag tag, HolderLookup.Provider registries);

    @Override
    public CompoundTag save(CompoundTag tag) {
        return writeData(tag, null);
    }
}
