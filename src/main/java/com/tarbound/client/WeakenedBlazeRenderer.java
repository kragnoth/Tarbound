package com.tarbound.client;

import com.tarbound.Tarbound;
import com.tarbound.entity.WeakenedBlaze;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/**
 * Draws the Weakened Blaze with its own model ({@link WeakenedBlazeModel}) and texture
 * ({@code textures/entity/weakened_blaze.png}, which resource packs can replace). Only the model's ember and
 * flame draw full-bright (a layer drawing the same model with only those parts showing); the burnt-out body takes
 * the world's light, capped at {@link #BODY_LIGHT} block light so it's visibly duller than a blaze's always-lit body.
 */
public class WeakenedBlazeRenderer extends MobRenderer<WeakenedBlaze, WeakenedBlazeModel.State, WeakenedBlazeModel> {
    private static final Identifier TEXTURE = Tarbound.id("textures/entity/weakened_blaze.png");
    /** Block light the body is drawn with (a vanilla blaze uses 15). */
    private static final int BODY_LIGHT = 13;

    public WeakenedBlazeRenderer(EntityRendererProvider.Context context) {
        super(context, new WeakenedBlazeModel(context.bakeLayer(WeakenedBlazeModel.LAYER), WeakenedBlazeModel.Part.BODY), 0.45F);
        addLayer(new Glow(this, new WeakenedBlazeModel(context.bakeLayer(WeakenedBlazeModel.LAYER), WeakenedBlazeModel.Part.CORE)));
        addLayer(new Glow(this, new WeakenedBlazeModel(context.bakeLayer(WeakenedBlazeModel.LAYER), WeakenedBlazeModel.Part.FLAME)));
    }

    @Override
    public WeakenedBlazeModel.State createRenderState() {
        return new WeakenedBlazeModel.State();
    }

    @Override
    public void extractRenderState(WeakenedBlaze blaze, WeakenedBlazeModel.State state, float partialTicks) {
        super.extractRenderState(blaze, state, partialTicks);
        state.clockOffset = blaze.getId() * 37 % 400;
        state.shooting = blaze.isOnFire(); // a blaze reports "on fire" while it's shooting; the flame flares up for it
        WeakenedBlazeModel.glow(state);
    }

    @Override
    protected int getBlockLightLevel(WeakenedBlaze entity, BlockPos pos) {
        return BODY_LIGHT;
    }

    @Override
    public Identifier getTextureLocation(WeakenedBlazeModel.State state) {
        return TEXTURE;
    }

    /** The ember or the flame, full-bright, dimmed and brightened by its flicker. */
    private static final class Glow extends RenderLayer<WeakenedBlazeModel.State, WeakenedBlazeModel> {
        private final WeakenedBlazeModel model;

        Glow(WeakenedBlazeRenderer parent, WeakenedBlazeModel model) {
            super(parent);
            this.model = model;
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector collector, int light, WeakenedBlazeModel.State state, float yRot, float xRot) {
            collector.submitModel(model, state, pose, model.renderType(TEXTURE), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    WeakenedBlazeModel.glowColor(state, model.part()), null, state.outlineColor, null);
        }
    }
}
