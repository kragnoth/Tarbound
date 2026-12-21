package com.tarbound.client;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;

import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.ARGB;

/**
 * Draws items see-through. {@link #wrap} returns a collector that passes everything to the real one except item
 * quads, which it resubmits on the translucent item sheets with their alpha scaled. Hand it to
 * {@code ItemStackRenderState.submit}. Enchantment glint is left out (it would show solid over the faded item);
 * special-model items (chests, shields) stay solid.
 */
public final class FadedItems {
    private FadedItems() {}

    public static SubmitNodeCollector wrap(SubmitNodeCollector inner, float alpha) {
        return (SubmitNodeCollector) Proxy.newProxyInstance(SubmitNodeCollector.class.getClassLoader(),
                new Class<?>[] { SubmitNodeCollector.class }, (proxy, method, args) -> {
                    if (method.getName().equals("submitItem") && args != null && args.length == 8) {
                        submit(inner, alpha, (PoseStack) args[0], (int) args[2], (int) args[3], (int[]) args[5],
                                (List<?>) args[6]);
                        return null;
                    }
                    try {
                        return method.invoke(inner, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
    }

    private static void submit(SubmitNodeCollector inner, float alpha, PoseStack pose, int light, int overlay, int[] tints,
            List<?> quads) {
        Map<RenderType, List<BakedQuad>> byType = new LinkedHashMap<>();
        for (Object o : quads) {
            BakedQuad quad = (BakedQuad) o;
            boolean blocks = quad.materialInfo().sprite().atlasLocation().equals(TextureAtlas.LOCATION_BLOCKS);
            byType.computeIfAbsent(blocks ? Sheets.translucentBlockItemSheet() : Sheets.translucentItemSheet(),
                    t -> new ArrayList<>()).add(quad);
        }
        byType.forEach((type, list) -> inner.submitCustomGeometry(pose, type, (p, buffer) -> {
            QuadInstance instance = new QuadInstance();
            instance.setLightCoords(light);
            instance.setOverlayCoords(overlay);
            for (BakedQuad quad : list) {
                BakedQuad.MaterialInfo m = quad.materialInfo();
                int tint = m.isTinted() && m.tintIndex() >= 0 && m.tintIndex() < tints.length ? tints[m.tintIndex()] : -1;
                instance.setColor(ARGB.multiplyAlpha(tint, alpha));
                buffer.putBakedQuad(p, quad, instance);
            }
        }));
    }
}
