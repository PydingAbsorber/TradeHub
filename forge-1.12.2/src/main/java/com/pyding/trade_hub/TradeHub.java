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
import net.minecraftforge.fml.common.*;
import net.minecraftforge.fml.common.event.*;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.*;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@Mod(modid=TradeHub.ID,name="Trade Hub",version="1.1.2",acceptedMinecraftVersions="[1.12.2]")
public final class TradeHub {
    public static final String ID="trade_hub";
    private static final SimpleNetworkWrapper CHANNEL=NetworkRegistry.INSTANCE.newSimpleChannel(ID);
    private static final ConcurrentLinkedQueue<Runnable> pending=new ConcurrentLinkedQueue<>();
    public static final Item BOOK=new Item() {
        @Override public ActionResult<ItemStack> onItemRightClick(World world,EntityPlayer player,EnumHand hand) {
            if (!world.isRemote) Game.market(player.getServer()).open(new Game((EntityPlayerMP)player));
            return new ActionResult<>(EnumActionResult.SUCCESS,player.getHeldItem(hand));
        }
    }.setRegistryName(ID,"trade_charter").setTranslationKey("trade_hub.trade_charter")
        .setMaxStackSize(1).setCreativeTab(net.minecraft.creativetab.CreativeTabs.MISC);
    public static final SoundEvent CLICK=new SoundEvent(new ResourceLocation(ID,"trade_hub_button")).setRegistryName(ID,"trade_hub_button");

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        TradeConfig.load(event.getModConfigurationDirectory().toPath());
        net.minecraftforge.fml.common.registry.ForgeRegistries.ITEMS.register(BOOK);
        net.minecraftforge.fml.common.registry.ForgeRegistries.SOUND_EVENTS.register(CLICK);
        CHANNEL.registerMessage(RequestHandler.class,Request.class,0,Side.SERVER);
        CHANNEL.registerMessage(ReplyHandler.class,Reply.class,1,Side.CLIENT);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(this);
        if (event.getSide().isClient()) BookScreen.setup();
    }
    

    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if(e.player instanceof EntityPlayerMP) Game.market(net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance()).login(new Game((EntityPlayerMP)e.player));
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent e) {
        if(e.player instanceof EntityPlayerMP) Game.market(net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance()).logout(new Game((EntityPlayerMP)e.player));
    }
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e) {
        if(e.phase!=TickEvent.Phase.END) return;
        Runnable work;
        while((work=pending.poll())!=null) work.run();
        Game.market(net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance()).tick();
    }
    @Mod.EventHandler public void stopped(FMLServerStoppedEvent e) { pending.clear(); }
    @Mod.EventHandler public void commands(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandBase() {
            public String getName() { return "trade_hub"; }
            public String getUsage(ICommandSender sender) { return "/trade_hub <createTestingTrades|clearTestingTrades|ban>"; }
            public int getRequiredPermissionLevel() { return 4; }
            public void execute(MinecraftServer server,ICommandSender sender,String[] args) {
                Game.market(event.getServer()).command(args,(key,values) ->
                    sender.sendMessage(new net.minecraft.util.text.TextComponentTranslation("message.trade_hub."+key,values)));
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
            EntityPlayerMP player=ctx.getServerHandler().player;
            pending.add(() -> {
                MinecraftServer server=net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
                if (server.getPlayerList().getPlayers().contains(player))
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
