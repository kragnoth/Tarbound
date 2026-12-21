package com.tarbound.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.tarbound.block.ShadeBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.skull.SkullModel;
import net.minecraft.client.model.object.skull.SkullModelBase;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A Shade: a see-through head floating over its spot, wearing the face of whoever's online (a new one
 * every few seconds). While it watches an order, ghostly copies of what it holds circle it, fading in and out.
 */
public class ShadeRenderer implements BlockEntityRenderer<ShadeBlockEntity, ShadeRenderer.State> {
    /** Ticks each face is worn for. */
    private static final int FACE_TICKS = 120;
    /** Ticks before the circle swaps which held items it shows. */
    private static final int ITEM_TICKS = 80;
    private static final int MAX_SHOWN = 6;

    public static class State extends BlockEntityRenderState {
        float time;
        boolean busy;
        Identifier face = DefaultPlayerSkin.getDefaultTexture();
        final List<ItemStackRenderState> items = new ArrayList<>();
    }

    private final SkullModel head;

    public ShadeRenderer(BlockEntityRendererProvider.Context context) {
        this.head = new SkullModel(context.bakeLayer(ModelLayers.PLAYER_HEAD));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ShadeBlockEntity shade, State state, float partialTick, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(shade, state, partialTick, cameraPosition, breakProgress);
        state.items.clear();
        if (shade.getLevel() == null) {
            return;
        }
        long seed = shade.getBlockPos().asLong();
        long ticks = shade.getLevel().getGameTime() + Math.floorMod(seed, 1000L);
        state.time = ticks + partialTick;
        state.busy = !shade.free();
        state.face = face(ticks / FACE_TICKS + seed);
        List<ItemStack> held = shade.shown();
        if (!state.busy || held.isEmpty()) {
            return;
        }
        int n = Math.min(MAX_SHOWN, held.size());
        int offset = (int) Math.floorMod(ticks / ITEM_TICKS, (long) held.size());
        for (int i = 0; i < n; i++) {
            ItemStackRenderState item = new ItemStackRenderState();
            Minecraft.getInstance().getItemModelResolver().updateForTopItem(item, held.get((offset + i) % held.size()),
                    ItemDisplayContext.FIXED, shade.getLevel(), null, (int) seed + i);
            state.items.add(item);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        float time = state.time;
        // the head: bobbing, slowly turning, see-through and a little blue
        float bob = Mth.sin(time * 0.05F) * 0.05F;
        pose.pushPose();
        pose.translate(0.5, 0.3 + bob, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees((time * (state.busy ? 1.2F : 0.5F)) % 360F));
        pose.scale(-1.0F, -1.0F, 1.0F);
        int alpha = state.busy ? 0xB0 : 0x80;
        collector.submitModel(head, new SkullModelBase.State(), pose, RenderTypes.entityTranslucent(state.face), LightCoordsUtil.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, alpha << 24 | 0xC8E6FF, null, 0, null);
        pose.popPose();

        // what it holds, circling
        int n = state.items.size();
        for (int i = 0; i < n; i++) {
            float angle = time * 1.5F + i * 360F / n;
            pose.pushPose();
            pose.translate(0.5, 0.55 + Mth.sin(time * 0.07F + i) * 0.08, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.translate(0.0, 0.0, 0.5);
            pose.scale(0.3F, 0.3F, 0.3F);
            float fade = 0.25F + 0.45F * (0.5F + 0.5F * Mth.sin(time * 0.12F + i * 1.7F));
            state.items.get(i).submit(pose, FadedItems.wrap(collector, fade), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    /** One online player's skin, picked by {@code pick}; Steve and friends when nobody's listed. */
    private static Identifier face(long pick) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            List<PlayerInfo> online = new ArrayList<>(connection.getOnlinePlayers());
            if (!online.isEmpty()) {
                online.sort(Comparator.comparing(p -> p.getProfile().id()));
                return online.get((int) Math.floorMod(pick, (long) online.size())).getSkin().body().texturePath();
            }
        }
        return DefaultPlayerSkin.getDefaultTexture();
    }

    @Override
    public AABB getRenderBoundingBox(ShadeBlockEntity shade) {
        return new AABB(shade.getBlockPos()).inflate(1.0);
    }
}
