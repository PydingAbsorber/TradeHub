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
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class BookScreen extends GuiScreen {
    private static final KeyBinding KEY=new KeyBinding("key.trade_hub.open",Keyboard.KEY_H,"key.categories.trade_hub");
    final TradeScreen screen;

    public static void setup() {
        ClientRegistry.registerKeyBinding(KEY);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(new Hooks());
        
    }

    public static final class Hooks {
        @SubscribeEvent public void tick(TickEvent.ClientTickEvent event) {
            Minecraft client=Minecraft.getMinecraft();
            if (event.phase!=TickEvent.Phase.END) return;
            if(KEY.isPressed() && client.currentScreen==null && client.thePlayer!=null) ClientPackets.open();
        }
    }

    private BookScreen(Market.Snapshot snapshot) { screen=new TradeScreen(this,snapshot); }
    static void show(Market.Snapshot snapshot) { Minecraft.getMinecraft().displayGuiScreen(new BookScreen(snapshot)); }
    static BookScreen current() {
        GuiScreen s=Minecraft.getMinecraft().currentScreen;
        return s instanceof BookScreen ? (BookScreen)s : null;
    }
    public static void receive(byte[] bytes) {
        Minecraft.getMinecraft().func_152344_a((Runnable)()->ClientPackets.accept(bytes));
    }
    @Override public void initGui() {
        Keyboard.enableRepeatEvents(true);
        screen.init(width,height);
    }
    @Override public void drawScreen(int x,int y,float delta) { screen.render(this,x,y,delta); }
    @Override public boolean doesGuiPauseGame() { return false; }
    @Override public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        if (mc.thePlayer!=null) screen.removed();
    }
    @Override protected void mouseClicked(int x,int y,int button) { screen.mouseClicked(x,y,button); }
    @Override public void handleMouseInput() {
        super.handleMouseInput();
        int amount=Mouse.getEventDWheel();
        if (amount!=0) screen.scrollCatalog(amount);
    }
    @Override protected void keyTyped(char ch,int code) {
        int key=code==Keyboard.KEY_ESCAPE?256:code==Keyboard.KEY_BACK?259:code==Keyboard.KEY_RETURN?257:
            code==Keyboard.KEY_LEFT?263:code==Keyboard.KEY_RIGHT?262:0;
        if (screen.type(ch) || screen.key(key)) return;
        if (code==mc.gameSettings.keyBindInventory.getKeyCode()) mc.displayGuiScreen(null);
        else super.keyTyped(ch,code);
    }

    ItemStack slot(int index) { return mc.thePlayer.inventory.getStackInSlot(index); }
    void clickSound() { mc.thePlayer.playSound("trade_hub:trade_hub_button",1,1); }
    String translate(String key,Object... args) { return I18n.format(key,args); }
    int textWidth(String text) { return fontRendererObj.getStringWidth(text); }
    String trimText(String text,int w) { return fontRendererObj.trimStringToWidth(text,w); }
    List<String> wrap(String text,int w) { return fontRendererObj.listFormattedStringToWidth(text,w); }
    void text(String text,int x,int y,int color) { fontRendererObj.drawString(text,x,y,color); }
    void box(int x,int y,int right,int bottom,int color) { drawRect(x,y,right,bottom,color); }
    void background() { drawDefaultBackground(); }
    void pushPose() { GL11.glPushMatrix(); }
    void popPose() { GL11.glPopMatrix(); }
    void translate(float x,float y,float z) { GL11.glTranslatef(x,y,z); }
    void scale(float x,float y,float z) { GL11.glScalef(x,y,z); }
    void enableScissor(int x,int y,int right,int bottom) {
        int scale=new ScaledResolution(mc,mc.displayWidth,mc.displayHeight).getScaleFactor();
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
        GL11.glColor4f(1,1,1,1); GL11.glEnable(GL11.GL_BLEND); GL11.glBlendFunc(770,771);
        Gui.func_152125_a(x,y,u,v,uw,vh,w,h,tw,th);
    }
    void item(ItemStack stack,int x,int y) {
        RenderHelper.enableGUIStandardItemLighting();
        itemRender.renderItemAndEffectIntoGUI(fontRendererObj,mc.getTextureManager(),stack,x,y);
        RenderHelper.disableStandardItemLighting();
    }
    void overlay(ItemStack stack,int x,int y) {
        itemRender.renderItemOverlayIntoGUI(fontRendererObj,mc.getTextureManager(),stack,x,y);
    }
    void face(UUID id,String name,int x,int y,int size) {
        net.minecraft.entity.player.EntityPlayer player=mc.theWorld.getPlayerEntityByName(name);
        ResourceLocation skin=player instanceof net.minecraft.client.entity.AbstractClientPlayer
            ? ((net.minecraft.client.entity.AbstractClientPlayer)player).getLocationSkin()
            : new ResourceLocation("textures/entity/steve.png");
        texture(skin,x,y,size,size,8,8,8,8,64,32);
    }
    void tip(String text,int x,int y) { drawHoveringText(Collections.singletonList(text),x,y,fontRendererObj); }
    void tip(ItemStack stack,int x,int y) { renderToolTip(stack,x,y); }
}
