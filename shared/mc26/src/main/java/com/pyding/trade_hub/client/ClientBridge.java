package com.pyding.trade_hub.client;

import com.pyding.trade_hub.network.TradeNetwork;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.*;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

public final class ClientBridge {
    static final KeyMapping KEY=new KeyMapping("key.trade_hub.open",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_H,KeyMapping.Category.MISC);
    private static ListTag pending;
    static void key(){if(KEY.consumeClick())TradeNetwork.send(TradeNetwork.request("open",new UUID(0,0),0,0,0,"",new CompoundTag(),false,0));}
    public static void snapshot(CompoundTag data){
        Minecraft mc=Minecraft.getInstance();mc.execute(()->{
            if (data.getBooleanOr("first", false)) pending = new ListTag();
            if (pending == null) return;
            pending.addAll(data.getListOrEmpty("records"));
            if (!data.getBooleanOr("last", false)) return;
            data.put("records", pending);
            pending = null;
            if(mc.screen instanceof TradeScreen screen) {
                screen.applySnapshot(data);
            } else if(data.getBooleanOr("open", false)) {
                mc.setScreen(new TradeScreen(data));
            }
        });
    }
    public static void notice(String key) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.screen instanceof TradeScreen screen) {
                screen.showNotice(key);
            }
        });
    }
}
