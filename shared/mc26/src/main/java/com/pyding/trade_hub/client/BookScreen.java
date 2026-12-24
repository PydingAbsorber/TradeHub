package com.pyding.trade_hub.client;

import com.mojang.authlib.GameProfile;
import com.pyding.trade_hub.data.TradeRecord;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

abstract class BookScreen extends Screen {
    protected BookScreen(Component title) {
        super(title);
    }

    protected HolderLookup.Provider registries() {
        return Minecraft.getInstance().level.registryAccess();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double amount) {
        return scrollCatalog(amount);
    }

    protected abstract boolean scrollCatalog(double amount);

    protected net.minecraft.world.entity.player.PlayerSkin face(TradeRecord record) {
        var info = minecraft.getConnection() == null ? null : minecraft.getConnection().getPlayerInfo(record.owner);
        return info == null ? DefaultPlayerSkin.get(record.owner) : info.getSkin();
    }
}
