package com.tarbound.util;

import java.util.Map;

import com.tarbound.network.FluidKey;
import com.tarbound.network.ItemKey;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;

/** Saves the counted stock a Shade or Steward holds: one child per kind, {@code item}/{@code fluid} and {@code n}. */
public final class Held {
    private Held() {
    }

    public static void saveItems(ValueOutput.ValueOutputList out, Map<ItemKey, Long> held) {
        held.forEach((key, n) -> {
            ValueOutput t = out.addChild();
            t.store("item", ItemStack.CODEC, key.proto());
            t.putLong("n", n);
        });
    }

    public static void saveFluids(ValueOutput.ValueOutputList out, Map<FluidKey, Long> held) {
        held.forEach((key, n) -> {
            ValueOutput t = out.addChild();
            t.store("fluid", FluidStack.CODEC, key.proto());
            t.putLong("n", n);
        });
    }

    public static void loadItems(ValueInput.ValueInputList in, Map<ItemKey, Long> held) {
        held.clear();
        for (ValueInput t : in) {
            t.read("item", ItemStack.CODEC).ifPresent(s -> held.merge(ItemKey.of(s), t.getLongOr("n", 0L), Long::sum));
        }
    }

    public static void loadFluids(ValueInput.ValueInputList in, Map<FluidKey, Long> held) {
        held.clear();
        for (ValueInput t : in) {
            t.read("fluid", FluidStack.CODEC).ifPresent(f -> held.merge(FluidKey.of(f), t.getLongOr("n", 0L), Long::sum));
        }
    }
}
