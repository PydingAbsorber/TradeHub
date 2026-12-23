package com.pyding.trade_hub.client;

import com.mojang.authlib.GameProfile;
import com.pyding.trade_hub.data.TradeRecord;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

abstract class BookScreen extends Screen {
    protected BookScreen(Component title) {
        super(title);
    }

    protected HolderLookup.Provider registries() {
        return Minecraft.getInstance().level.registryAccess();
    }

    protected void drawBackdrop(GuiGraphics g, int x, int y, float delta) {
        renderBackground(g, x, y, delta);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double amount) {
        return scrollCatalog(amount);
    }

    protected abstract boolean scrollCatalog(double amount);

    protected ResourceLocation face(TradeRecord record) {
        try {
            if (minecraft != null) {
                return minecraft.getSkinManager().getInsecureSkin(new GameProfile(record.owner, record.ownerName)).texture();
            }
        } catch (RuntimeException ignored) {
        }
        return DefaultPlayerSkin.get(record.owner).texture();
    }
}
