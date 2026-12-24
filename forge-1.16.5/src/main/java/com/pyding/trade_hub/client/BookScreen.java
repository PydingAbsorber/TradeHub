package com.pyding.trade_hub.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.pyding.trade_hub.TradeHub;
import com.pyding.trade_hub.server.Market;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.opengl.GL11;

@Mod.EventBusSubscriber(modid=TradeHub.ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class BookScreen extends Screen {
    private static final KeyBinding KEY=new KeyBinding("key.trade_hub.open",72,"key.categories.trade_hub");
    final TradeScreen screen;
    private MatrixStack pose;
    @SubscribeEvent public static void setup(FMLClientSetupEvent setup) {
        ClientRegistry.registerKeyBinding(KEY);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
            Minecraft client=Minecraft.getInstance();
            if (event.phase!=TickEvent.Phase.END) return;
            if (KEY.consumeClick() && client.screen==null && client.player!=null) ClientPackets.open();
        });
    }
    private BookScreen(Market.Snapshot snapshot) {
        super(new StringTextComponent("Trade Hub"));
        screen=new TradeScreen(this,snapshot);
    }
    static void show(Market.Snapshot snapshot) { Minecraft.getInstance().setScreen(new BookScreen(snapshot)); }
    static BookScreen current() {
        Screen s=Minecraft.getInstance().screen;
        return s instanceof BookScreen ? (BookScreen)s : null;
    }
    public static void receive(byte[] bytes) { ClientPackets.accept(bytes); }
    @Override protected void init() { screen.init(width,height); }
    @Override public void render(MatrixStack matrix,int x,int y,float delta) {
        pose=matrix;
        screen.render(this,x,y,delta);
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() { if (minecraft.getConnection()!=null) screen.removed(); }
    @Override public boolean mouseClicked(double x,double y,int button) { return screen.mouseClicked(x,y,button); }
    @Override public boolean mouseScrolled(double x,double y,double amount) { return screen.scrollCatalog(amount); }
    @Override public boolean charTyped(char ch,int modifiers) { return screen.type(ch); }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if (screen.key(key)) return true;
        if (minecraft.options.keyInventory.matches(key,scan)) { onClose(); return true; }
        return super.keyPressed(key,scan,modifiers);
    }

    ItemStack slot(int index) { return minecraft.player.inventory.getItem(index); }
    void clickSound() { minecraft.player.playSound(TradeHub.CLICK.get(),1,1); }
    String translate(String key,Object... args) { return I18n.get(key,args); }
    int textWidth(String text) { return font.width(text); }
    String trimText(String text,int w) { return font.plainSubstrByWidth(text,w); }
    List<String> wrap(String text,int w) {
        List<String> lines=new ArrayList<>();
        while (!text.isEmpty()) {
            String line=trimText(text,w);
            if (line.isEmpty()) break;
            lines.add(line);
            text=text.substring(line.length());
        }
        return lines;
    }
    void text(String text,int x,int y,int color) { font.draw(pose,text,x,y,color); }
    void box(int x,int y,int right,int bottom,int color) { fill(pose,x,y,right,bottom,color); }
    void background() { renderBackground(pose); }
    void pushPose() { pose.pushPose(); }
    void popPose() { pose.popPose(); }
    void translate(float x,float y,float z) { pose.translate(x,y,z); }
    void scale(float x,float y,float z) { pose.scale(x,y,z); }
    void enableScissor(int x,int y,int right,int bottom) {
        double scale=minecraft.getWindow().getGuiScale();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor((int)(x*scale),minecraft.getWindow().getHeight()-(int)(bottom*scale),(int)((right-x)*scale),(int)((bottom-y)*scale));
    }
    void disableScissor() { GL11.glDisable(GL11.GL_SCISSOR_TEST); }
    void renderOutline(int x,int y,int w,int h,int color) {
        box(x,y,x+w,y+1,color); box(x,y+h-1,x+w,y+h,color);
        box(x,y,x+1,y+h,color); box(x+w-1,y,x+w,y+h,color);
    }
    void texture(ResourceLocation texture,int x,int y,int u,int v,int w,int h,int tw,int th) {
        texture(texture,x,y,w,h,u,v,w,h,tw,th);
    }
    void texture(ResourceLocation texture,int x,int y,int w,int h,int u,int v,int uw,int vh,int tw,int th) {
        minecraft.getTextureManager().bind(texture);
        RenderSystem.color4f(1,1,1,1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        blit(pose,x,y,w,h,u,v,uw,vh,tw,th);
    }
    void item(ItemStack stack,int x,int y) { minecraft.getItemRenderer().renderAndDecorateItem(stack,x,y); }
    void overlay(ItemStack stack,int x,int y) { minecraft.getItemRenderer().renderGuiItemDecorations(font,stack,x,y); }
    void face(UUID id,String name,int x,int y,int size) {
        net.minecraft.client.network.play.NetworkPlayerInfo info=minecraft.getConnection().getPlayerInfo(id);
        ResourceLocation skin=info==null?net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkin(id):info.getSkinLocation();
        texture(skin,x,y,size,size,8,8,8,8,64,64);
    }
    void tip(String text,int x,int y) { renderTooltip(pose,new StringTextComponent(text),x,y); }
    void tip(ItemStack stack,int x,int y) { renderTooltip(pose,stack,x,y); }
}
