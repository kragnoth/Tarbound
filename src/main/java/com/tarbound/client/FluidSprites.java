package com.tarbound.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;

/** A fluid's still sprite and tint as its world model has them (26.1: fluid models replace client fluid extensions). */
public final class FluidSprites {
    private FluidSprites() {
    }

    public static TextureAtlasSprite stillSprite(FluidStack fluid) {
        return model(fluid).stillMaterial().sprite();
    }

    /** ARGB, opaque white when untinted. */
    public static int tint(FluidStack fluid) {
        BlockTintSource source = model(fluid).tintSource();
        if (source == null) {
            return -1;
        }
        int color = source instanceof FluidTintSource fluidTint ? fluidTint.colorAsStack(fluid)
                : source.color(fluid.getFluid().defaultFluidState().createLegacyBlock());
        return (color >>> 24) == 0 ? color | 0xFF000000 : color; // tint sources give RGB; unset alpha = opaque
    }

    private static FluidModel model(FluidStack fluid) {
        return Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.getFluid().defaultFluidState());
    }
}
