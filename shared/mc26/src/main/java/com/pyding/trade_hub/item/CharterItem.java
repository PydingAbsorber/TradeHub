package com.pyding.trade_hub.item;

import com.pyding.trade_hub.server.TradeUtils;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;

public final class CharterItem extends Item {
    public CharterItem(Properties properties) { super(properties); }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) TradeUtils.open(serverPlayer);
        return InteractionResult.SUCCESS;
    }
}
