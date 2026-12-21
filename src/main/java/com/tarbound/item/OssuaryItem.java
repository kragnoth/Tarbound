package com.tarbound.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/** Ossuary item: shift-right-click a Scrying Font to tune it, then place it anywhere in that dimension. */
public class OssuaryItem extends BlockItem {
    public OssuaryItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        InteractionResult tuned = RadioTuning.tryTune(context);
        return tuned != null ? tuned : super.useOn(context);
    }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, net.minecraft.world.item.Item.TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
        RadioTuning.appendTuning(stack, tooltip);
        tooltip.accept(Component.translatable("tooltip.tarbound.ossuary.what").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("tooltip.tarbound.ossuary.how").withStyle(ChatFormatting.DARK_GRAY));
    }
}
