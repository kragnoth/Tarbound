package com.tarbound.client;

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.tarbound.block.ReliquaryBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A ring of lit candles floating around a Reliquary: one per contract slot it has open. */
public class ReliquaryRenderer implements BlockEntityRenderer<ReliquaryBlockEntity, ReliquaryRenderer.State> {
    private static final BlockState CANDLE = Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT, true);

    public static class State extends BlockEntityRenderState {
        final List<Vec3> candles = new ArrayList<>();
    }

    public ReliquaryRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ReliquaryBlockEntity reliquary, State state, float partialTick, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(reliquary, state, partialTick, cameraPosition, breakProgress);
        state.candles.clear();
        if (reliquary.getLevel() == null) {
            return;
        }
        int n = reliquary.unlocked();
        double time = reliquary.getLevel().getGameTime() + reliquary.getBlockPos().asLong() % 400 + partialTick;
        for (int i = 0; i < n; i++) {
            state.candles.add(ReliquaryBlockEntity.candlePos(reliquary.getBlockState(), i, n, time));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        for (Vec3 p : state.candles) {
            pose.pushPose();
            pose.translate(p.x, p.y, p.z);
            pose.scale(ReliquaryBlockEntity.CANDLE_SCALE, ReliquaryBlockEntity.CANDLE_SCALE, ReliquaryBlockEntity.CANDLE_SCALE);
            pose.translate(-0.5, 0.0, -0.5); // the candle model stands at the middle of its block
            collector.submitBlockModel(pose, net.minecraft.client.renderer.Sheets.cutoutBlockSheet(), candleParts(),
                    net.minecraft.client.renderer.block.BlockModelRenderState.EMPTY_TINTS, LightCoordsUtil.FULL_BRIGHT,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    private static List<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart> candleParts() {
        var model = net.minecraft.client.Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(CANDLE);
        List<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(net.minecraft.util.RandomSource.create(42L), parts);
        return parts;
    }

    @Override
    public AABB getRenderBoundingBox(ReliquaryBlockEntity reliquary) {
        return new AABB(reliquary.getBlockPos()).inflate(1.0);
    }
}
