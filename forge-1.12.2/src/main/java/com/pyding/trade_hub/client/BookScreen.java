package com.pyding.trade_hub.client;

import com.pyding.trade_hub.TradeHub;
import com.pyding.trade_hub.server.Market;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public final class BookScreen extends GuiScreen {
    private static final KeyBinding KEY=new KeyBinding("key.trade_hub.open",Keyboard.KEY_H,"key.categories.trade_hub");
    final TradeScreen screen;

    public static void setup() {
        ClientRegistry.registerKeyBinding(KEY);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new Hooks());
        net.minecraftforge.client.model.ModelLoader.setCustomModelResourceLocation(TradeHub.BOOK,0,
            new net.minecraft.client.renderer.block.model.ModelResourceLocation("trade_hub:trade_charter","inventory"));
    }

    public static final class Hooks {
        @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
            Minecraft client=Minecraft.getMinecraft();
            if (event.phase!=TickEvent.Phase.END) return;
            if(KEY.isPressed() && client.currentScreen==null && client.player!=null) ClientPackets.open();
        }
    }

    private BookScreen(Market.Snapshot snapshot) { screen=new TradeScreen(this,snapshot); }
    static void show(Market.Snapshot snapshot) { Minecraft.getMinecraft().displayGuiScreen(new BookScreen(snapshot)); }
    static BookScreen current() {
        GuiScreen s=Minecraft.getMinecraft().currentScreen;
        return s instanceof BookScreen ? (BookScreen)s : null;
    }
    public static void receive(byte[] bytes) {
        Minecraft.getMinecraft().addScheduledTask((Runnable)()->ClientPackets.accept(bytes));
    }
    @Override public void initGui() {
        Keyboard.enableRepeatEvents(true);
        screen.init(width,height);
    }
    @Override public void drawScreen(int x,int y,float delta) { screen.render(this,x,y,delta); }
    @Override public boolean doesGuiPauseGame() { return false; }
    @Override public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        if (mc.player!=null) screen.removed();
    }
    @Override protected void mouseClicked(int x,int y,int button) throws java.io.IOException { screen.mouseClicked(x,y,button); }
    @Override public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        int amount=Mouse.getEventDWheel();
        if (amount!=0) screen.scrollCatalog(amount);
    }
    @Override protected void keyTyped(char ch,int code) throws java.io.IOException {
        int key=code==Keyboard.KEY_ESCAPE?256:code==Keyboard.KEY_BACK?259:code==Keyboard.KEY_RETURN?257:
            code==Keyboard.KEY_LEFT?263:code==Keyboard.KEY_RIGHT?262:0;
        if (screen.type(ch) || screen.key(key)) return;
        if (code==mc.gameSettings.keyBindInventory.getKeyCode()) mc.displayGuiScreen(null);
        else super.keyTyped(ch,code);
    }

    ItemStack slot(int index) { return mc.player.inventory.getStackInSlot(index); }
    void clickSound() { mc.player.playSound(TradeHub.CLICK,1,1); }
    String translate(String key,Object... args) { return I18n.format(key,args); }
    int textWidth(String text) { return fontRenderer.getStringWidth(text); }
    String trimText(String text,int w) { return fontRenderer.trimStringToWidth(text,w); }
    List<String> wrap(String text,int w) { return fontRenderer.listFormattedStringToWidth(text,w); }
    void text(String text,int x,int y,int color) { fontRenderer.drawString(text,x,y,color); }
    void box(int x,int y,int right,int bottom,int color) { drawRect(x,y,right,bottom,color); }
    void background() { drawDefaultBackground(); }
    void pushPose() { GL11.glPushMatrix(); }
    void popPose() { GL11.glPopMatrix(); }
    void translate(float x,float y,float z) { GL11.glTranslatef(x,y,z); }
    void scale(float x,float y,float z) { GL11.glScalef(x,y,z); }
    void enableScissor(int x,int y,int right,int bottom) {
        int scale=new ScaledResolution(mc).getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x*scale,mc.displayHeight-bottom*scale,(right-x)*scale,(bottom-y)*scale);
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
        mc.getTextureManager().bindTexture(texture);
        net.minecraft.client.renderer.GlStateManager.color(1,1,1,1); net.minecraft.client.renderer.GlStateManager.enableBlend(); net.minecraft.client.renderer.GlStateManager.blendFunc(770,771);
        Gui.drawScaledCustomSizeModalRect(x,y,u,v,uw,vh,w,h,tw,th);
    }
    void item(ItemStack stack,int x,int y) {
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(stack,x,y);
        RenderHelper.disableStandardItemLighting();
    }
    void overlay(ItemStack stack,int x,int y) {
        itemRender.renderItemOverlays(fontRenderer,stack,x,y);
    }
    void face(UUID id,String name,int x,int y,int size) {
        net.minecraft.client.network.NetworkPlayerInfo info=mc.getConnection().getPlayerInfo(id);
        ResourceLocation skin=info==null?net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkin(id):info.getLocationSkin();
        texture(skin,x,y,size,size,8,8,8,8,64,64);
    }
    void tip(String text,int x,int y) { drawHoveringText(Collections.singletonList(text),x,y,fontRenderer); }
    void tip(ItemStack stack,int x,int y) { renderToolTip(stack,x,y); }
}
