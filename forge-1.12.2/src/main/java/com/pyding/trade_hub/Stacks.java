package com.pyding.trade_hub;

import java.io.*;
import java.util.List;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.util.ResourceLocation;

public final class Stacks {
    private Stacks() {}

    public static ItemStack none() { return ItemStack.EMPTY; }
    public static boolean empty(ItemStack stack) { return stack==null || stack.isEmpty(); }
    public static int count(ItemStack stack) { return empty(stack)?0:stack.getCount(); }
    public static String name(ItemStack stack) { return empty(stack)?"":stack.getDisplayName(); }

    public static ItemStack copy(ItemStack stack,int size) {
        if (empty(stack) || size<=0) return none();
        ItemStack result=stack.copy();
        result.setCount(size);
        return result;
    }

    public static boolean same(ItemStack a,ItemStack b) {
        return !empty(a) && !empty(b) && ItemStack.areItemsEqual(a,b) && ItemStack.areItemStackTagsEqual(a,b);
    }

    public static String id(ItemStack stack) {
        String key=String.valueOf(Item.REGISTRY.getNameForObject(stack.getItem()));
        return stack.getItemDamage()==0?key:key+"#"+stack.getItemDamage();
    }

    public static ItemStack lookup(String id) {
        try {
            String[] parts=id.split("#");
            Item item=Item.REGISTRY.getObject(new ResourceLocation(parts[0]));
            if (item==null || "minecraft:air".equals(parts[0])) return none();
            return new ItemStack(item,1,parts.length==1?0:Integer.parseInt(parts[1]));
        } catch (RuntimeException badId) { return none(); }
    }

    public static void catalog(List<ItemStack> items) {
        for (Object entry : Item.REGISTRY) {
            Item item=(Item)entry;
            if (item==null) continue;
            ItemStack stack=new ItemStack(item);
            if (empty(stack) || "minecraft:air".equals(id(stack))) continue;
            try {
                net.minecraft.util.NonNullList<ItemStack> variants=net.minecraft.util.NonNullList.create();
                item.getSubItems(net.minecraft.creativetab.CreativeTabs.SEARCH,variants);
                if (variants.isEmpty()) items.add(stack);
                else for (ItemStack variant : variants) if (!empty(variant)) items.add(variant);
            } catch (RuntimeException e) { items.add(stack); }
        }
    }

    public static void writeStack(DataOutput out,ItemStack stack) throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        NBTTagCompound tag=new NBTTagCompound();
        stack.writeToNBT(tag);
        CompressedStreamTools.writeCompressed(tag,bytes);
        out.writeInt(bytes.size());
        out.write(bytes.toByteArray());
    }

    public static ItemStack readStack(DataInput in) throws IOException {
        int size=in.readInt();
        if (size<0 || size>16777216) throw new IOException("Invalid stack length");
        byte[] bytes=new byte[size];
        in.readFully(bytes);
        NBTTagCompound tag=CompressedStreamTools.readCompressed(new ByteArrayInputStream(bytes));
        return new ItemStack(tag);
    }
}
