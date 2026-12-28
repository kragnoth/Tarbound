package com.tarbound.compat.create.linked;

import com.simibubi.create.api.packager.unpacking.UnpackingHandler;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import com.tarbound.block.ScryingFontBlockEntity;
import com.tarbound.compat.create.CreateCompat;
import com.tarbound.network.ItemKey;
import com.tarbound.network.TarNetwork;
import com.tarbound.registry.ModBlocks;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** A packager on a radio opens packages into storage: the whole package, or it stays packed. */
enum RadioPackages implements UnpackingHandler {
    INSTANCE;

    static void register(IEventBus modBus) {
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(() -> REGISTRY.register(ModBlocks.SCRYING_FONT.get(), INSTANCE)));
    }

    @Override
    public boolean unpack(Level level, BlockPos pos, BlockState state, Direction side, List<ItemStack> items,
            @Nullable PackageOrderWithCrafts orderContext, boolean simulate) {
        if (!CreateCompat.packagesOn()) {
            return DEFAULT.unpack(level, pos, state, side, items, orderContext, simulate);
        }
        if (!(level.getBlockEntity(pos) instanceof ScryingFontBlockEntity font)) {
            return false;
        }
        Map<ItemKey, Integer> contents = new LinkedHashMap<>();
        items.stream().filter(s -> !s.isEmpty()).forEach(s -> contents.merge(ItemKey.of(s), s.getCount(), Integer::sum));
        List<ItemStack> stacks = contents.entrySet().stream().map(e -> e.getKey().proto().copyWithCount(e.getValue())).toList();
        TarNetwork net = font.network();
        if (simulate) {
            return net.canFitAll(stacks);
        }
        // Create has used the package up by now, so whatever lost its place since the check is dropped, not refused.
        for (ItemStack stack : stacks) {
            Block.popResource(level, pos.relative(side), net.insert(stack));
        }
        return true;
    }
}
