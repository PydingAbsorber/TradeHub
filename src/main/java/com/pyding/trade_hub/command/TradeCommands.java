package com.pyding.trade_hub.command;

import com.pyding.trade_hub.server.TradeUtils;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class TradeCommands {
    private TradeCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("trade_hub")
            .requires(source -> source.hasPermission(4))
            .then(Commands.literal("createTestingTrades")
                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000))
                    .executes(context -> TradeUtils.createTestingTrades(context.getSource(), IntegerArgumentType.getInteger(context, "amount"), false))
                    .then(Commands.argument("isAuction", BoolArgumentType.bool())
                        .executes(context -> TradeUtils.createTestingTrades(context.getSource(), IntegerArgumentType.getInteger(context, "amount"), BoolArgumentType.getBool(context, "isAuction"))))))
            .then(Commands.literal("clearTestingTrades")
                .executes(context -> TradeUtils.clearAllTrades(context.getSource())))
            .then(Commands.literal("ban")
                .then(Commands.argument("nickname", StringArgumentType.word())
                    .executes(context -> TradeUtils.banPlayer(context.getSource(), StringArgumentType.getString(context, "nickname"))))));
    }
}
