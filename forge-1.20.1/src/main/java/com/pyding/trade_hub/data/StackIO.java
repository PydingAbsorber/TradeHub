package com.pyding.trade_hub.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public final class StackIO {
    private StackIO() {}

    public static CompoundTag save(ItemStack stack, HolderLookup.Provider registries) {
        return stack.save(new CompoundTag());
    }

    public static ItemStack load(CompoundTag tag, HolderLookup.Provider registries) {
        return ItemStack.of(tag);
    }

    public static boolean same(ItemStack first, ItemStack second) {
        return ItemStack.isSameItemSameTags(first, second);
    }

    public static ItemStack withTag(ItemStack stack, CompoundTag tag) {
        stack.setTag(tag.copy());
        return stack;
    }
}
