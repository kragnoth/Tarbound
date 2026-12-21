package com.tarbound.util;

import java.util.Optional;
import java.util.function.Consumer;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** 1.21.1-style NBT helpers on top of 26.1 codecs (ItemStack.save / parse, FluidStack, handlers). */
public final class LegacyNbt {
    private LegacyNbt() {
    }

    public static HolderLookup.Provider registries(@Nullable Level level) {
        return level != null ? level.registryAccess() : RegistryAccess.EMPTY;
    }

    /** ItemStack.save(registries): an empty stack saves as an empty compound. */
    public static Tag save(ItemStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty()) {
            return new CompoundTag();
        }
        return ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    public static Optional<ItemStack> parse(HolderLookup.Provider registries, Tag tag) {
        return ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).result();
    }

    public static ItemStack parseOptional(HolderLookup.Provider registries, CompoundTag tag) {
        return tag.isEmpty() ? ItemStack.EMPTY : parse(registries, tag).orElse(ItemStack.EMPTY);
    }

    public static Tag save(FluidStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty()) {
            return new CompoundTag();
        }
        return FluidStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    public static FluidStack parseFluid(HolderLookup.Provider registries, CompoundTag tag) {
        if (tag.isEmpty()) {
            return FluidStack.EMPTY;
        }
        return FluidStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag).result().orElse(FluidStack.EMPTY);
    }

    public static String componentToJson(Component c, HolderLookup.Provider registries) {
        return ComponentSerialization.CODEC.encodeStart(registries.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE), c)
            .getOrThrow().toString();
    }

    @Nullable
    public static Component componentFromJson(String json, HolderLookup.Provider registries) {
        try {
            return ComponentSerialization.CODEC.parse(registries.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE),
                com.google.gson.JsonParser.parseString(json)).result().orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** 1.21.1 ItemStack.getCraftingRemainingItem(): the remainder as a stack, EMPTY for none. */
    public static ItemStack remainder(ItemStack stack) {
        net.minecraft.world.item.ItemStackTemplate r = stack.getCraftingRemainder();
        return r == null ? ItemStack.EMPTY : r.create();
    }

    /** Write something that saves to a ValueOutput (a handler, a tank) into a CompoundTag. */
    public static CompoundTag write(HolderLookup.Provider registries, Consumer<ValueOutput> writer) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        writer.accept(out);
        return out.buildResult();
    }

    public static void read(HolderLookup.Provider registries, CompoundTag tag, Consumer<ValueInput> reader) {
        reader.accept(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
    }
}
