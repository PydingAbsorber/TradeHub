package com.pyding.trade_hub;

import com.pyding.trade_hub.command.TradeCommands;
import com.pyding.trade_hub.config.TradeConfig;
import com.pyding.trade_hub.item.CharterItem;
import com.pyding.trade_hub.network.Transport;
import com.pyding.trade_hub.server.TradeUtils;

import net.minecraft.world.item.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.ModLoadingContext;

@Mod(TradeHub.ID)
public final class TradeHub {
    public static final String ID = "trade_hub";
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    public static final RegistryObject<SoundEvent> BUTTON_SOUND = SOUNDS.register("trade_hub_button", () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, "trade_hub_button")));
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Item> CHARTER = ITEMS.register("trade_charter", () -> new CharterItem(new Item.Properties().stacksTo(1)));
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, ID);
    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("trade_hub", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.trade_hub")).icon(() -> new ItemStack(CHARTER.get())).displayItems((params, output) -> output.accept(CHARTER.get())).build());
    public TradeHub() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        SOUNDS.register(bus);
        TABS.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, TradeConfig.SPEC);
        Transport.init();
        var events = MinecraftForge.EVENT_BUS;
        events.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) ->
            TradeUtils.firstJoin(e.getEntity()));
        events.addListener((net.minecraftforge.event.TickEvent.ServerTickEvent e) -> {
            if (e.phase == net.minecraftforge.event.TickEvent.Phase.END) TradeUtils.serverTick(e.getServer());
        });
        events.addListener((net.minecraftforge.event.RegisterCommandsEvent e) ->
            TradeCommands.register(e.getDispatcher()));
    }
}
