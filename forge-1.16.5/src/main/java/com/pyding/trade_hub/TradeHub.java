package com.pyding.trade_hub;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.pyding.trade_hub.client.BookScreen;
import com.pyding.trade_hub.config.TradeConfig;
import net.minecraft.command.Commands;
import net.minecraft.entity.player.*;
import net.minecraft.item.*;
import net.minecraft.util.*;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.RegistryObject;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.network.*;
import net.minecraftforge.fml.network.simple.SimpleChannel;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import net.minecraftforge.registries.*;
import java.util.Optional;

@Mod(TradeHub.ID)
public final class TradeHub {
    public static final String ID="trade_hub";
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,ID);
    private static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,ID);
    public static final RegistryObject<SoundEvent> CLICK=SOUNDS.register("trade_hub_button",()->new SoundEvent(new ResourceLocation(ID,"trade_hub_button")));
    public static final RegistryObject<Item> BOOK=ITEMS.register("trade_charter",()->new Item(new Item.Properties().stacksTo(1).tab(ItemGroup.TAB_MISC)) {
        @Override public ActionResult<ItemStack> use(World world,PlayerEntity player,Hand hand) {
            if (player instanceof ServerPlayerEntity) Game.market(player.getServer()).open(new Game((ServerPlayerEntity)player));
            return ActionResult.sidedSuccess(player.getItemInHand(hand),world.isClientSide);
        }
    });
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        new ResourceLocation(ID,"main"),()->"1","1"::equals,"1"::equals);

    public TradeHub() {
        TradeConfig.load(FMLPaths.CONFIGDIR.get());
        ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());
        SOUNDS.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if(e.getPlayer() instanceof ServerPlayerEntity)
                Game.market(e.getPlayer().getServer()).login(new Game((ServerPlayerEntity)e.getPlayer()));
        });
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if(e.getPlayer() instanceof ServerPlayerEntity)
                Game.market(e.getPlayer().getServer()).logout(new Game((ServerPlayerEntity)e.getPlayer()));
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent e) -> {
            if(e.phase==TickEvent.Phase.END) Game.market(ServerLifecycleHooks.getCurrentServer()).tick();
        });
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
            Commands.literal("trade_hub").requires(source -> source.hasPermission(4))
            .then(Commands.argument("arguments",StringArgumentType.greedyString()).executes(context -> {
                Game.market(context.getSource().getServer()).command(
                    StringArgumentType.getString(context,"arguments").trim().split("\\s+"),
                    (key,values) -> context.getSource().sendSuccess(new TranslationTextComponent("message.trade_hub."+key,values),true));
                return 1;
            }))));
        CHANNEL.registerMessage(0,Request.class,(msg,buf)->buf.writeByteArray(msg.data),buf->new Request(buf.readByteArray(1024)),
            (packet,context)->{
                ServerPlayerEntity p=context.get().getSender();
                context.get().enqueueWork(()->Game.market(p.getServer()).handle(new Game(p),packet.data));
                context.get().setPacketHandled(true);
            },Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1,Reply.class,(msg,buf)->buf.writeByteArray(msg.data),buf->new Reply(buf.readByteArray(24001)),
            (packet,context)->{
                context.get().enqueueWork(()->BookScreen.receive(packet.data));
                context.get().setPacketHandled(true);
            },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static class Request { final byte[] data; Request(byte[] data) {this.data=data;} }
    private static final class Reply extends Request { Reply(byte[] data) {super(data);} }
    static void request(byte[] bytes) { CHANNEL.sendToServer(new Request(bytes)); }
    static void reply(ServerPlayerEntity player,byte[] bytes) {
        CHANNEL.send(PacketDistributor.PLAYER.with(()->player),new Reply(bytes));
    }
}
