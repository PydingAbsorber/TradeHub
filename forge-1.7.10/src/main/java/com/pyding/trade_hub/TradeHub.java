package com.pyding.trade_hub;

import com.pyding.trade_hub.client.BookScreen;
import com.pyding.trade_hub.config.TradeConfig;
import io.netty.buffer.ByteBuf;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.command.*;
import net.minecraft.entity.player.*;
import net.minecraft.item.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.util.*;
import cpw.mods.fml.common.*;
import cpw.mods.fml.common.event.*;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.*;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@Mod(modid=TradeHub.ID,name="Trade Hub",version="1.1.2",acceptedMinecraftVersions="[1.7.10]")
public final class TradeHub {
    public static final String ID="trade_hub";
    private static final SimpleNetworkWrapper CHANNEL=NetworkRegistry.INSTANCE.newSimpleChannel(ID);
    private static final ConcurrentLinkedQueue<Runnable> pending=new ConcurrentLinkedQueue<>();
    public static final Item BOOK=new Item() {
        @Override public ItemStack onItemRightClick(ItemStack item,World world,EntityPlayer player) {
            if (!world.isRemote) Game.market(MinecraftServer.getServer()).open(new Game((EntityPlayerMP)player));
            return item;
        }
    }.setUnlocalizedName("trade_hub.trade_charter").setTextureName("trade_hub:trade_charter")
        .setMaxStackSize(1).setCreativeTab(net.minecraft.creativetab.CreativeTabs.tabMisc);
    

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        TradeConfig.load(event.getModConfigurationDirectory().toPath());
        cpw.mods.fml.common.registry.GameRegistry.registerItem(BOOK,"trade_charter");
        CHANNEL.registerMessage(RequestHandler.class,Request.class,0,Side.SERVER);
        CHANNEL.registerMessage(ReplyHandler.class,Reply.class,1,Side.CLIENT);
        FMLCommonHandler.instance().bus().register(this);
        if (event.getSide().isClient()) BookScreen.setup();
    }
    @Mod.EventHandler public void init(FMLInitializationEvent e) {
        cpw.mods.fml.common.registry.GameRegistry.addRecipe(new ItemStack(BOOK),"P E"," B ","P E",
            'P',net.minecraft.init.Items.paper,'B',net.minecraft.init.Items.book,'E',net.minecraft.init.Items.emerald);
    }

    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if(e.player instanceof EntityPlayerMP) Game.market(MinecraftServer.getServer()).login(new Game((EntityPlayerMP)e.player));
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if(e.player instanceof EntityPlayerMP) Game.market(MinecraftServer.getServer()).logout(new Game((EntityPlayerMP)e.player));
    }
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        Runnable work;
        while((work=pending.poll())!=null) work.run();
        Game.market(MinecraftServer.getServer()).tick();
    }
    @Mod.EventHandler public void stopped(FMLServerStoppedEvent e) { pending.clear(); }
    @Mod.EventHandler public void commands(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandBase() {
            public String getCommandName() { return "trade_hub"; }
            public String getCommandUsage(ICommandSender sender) { return "/trade_hub <createTestingTrades|clearTestingTrades|ban>"; }
            public int getRequiredPermissionLevel() { return 4; }
            public void processCommand(ICommandSender sender,String[] args) {
                Game.market(event.getServer()).command(args,(key,values) ->
                    sender.addChatMessage(new ChatComponentTranslation("message.trade_hub."+key,values)));
            }
        });
    }

    public static class Request implements IMessage {
        byte[] data;
        public Request() {}
        public void fromBytes(ByteBuf buf) {
            if (buf.readableBytes()>(this instanceof Reply?24001:1024)) throw new IllegalArgumentException("Trade packet too large");
            data=new byte[buf.readableBytes()];
            buf.readBytes(data);
        }
        public void toBytes(ByteBuf buf) { buf.writeBytes(data); }
    }
    public static final class Reply extends Request { public Reply() {} }
    public static final class RequestHandler implements IMessageHandler<Request,IMessage> {
        public IMessage onMessage(Request request,MessageContext ctx) {
            EntityPlayerMP player=ctx.getServerHandler().playerEntity;
            pending.add(() -> {
                MinecraftServer server=MinecraftServer.getServer();
                if (server.getConfigurationManager().playerEntityList.contains(player))
                    Game.market(server).handle(new Game(player),request.data);
            });
            return null;
        }
    }
    public static final class ReplyHandler implements IMessageHandler<Reply,IMessage> {
        public IMessage onMessage(Reply reply,MessageContext ctx) {
            BookScreen.receive(reply.data);
            return null;
        }
    }
    static void request(byte[] bytes) {
        Request packet=new Request();
        packet.data=bytes;
        CHANNEL.sendToServer(packet);
    }
    static void reply(EntityPlayerMP player,byte[] bytes) {
        Reply packet=new Reply();
        packet.data=bytes;
        CHANNEL.sendTo(packet,player);
    }
}
