package com.tarbound.compat.ponder;

import com.mojang.logging.LogUtils;

import net.createmod.ponder.api.client.PonderIndex;
import net.createmod.ponder.impl.client.PonderClientConfig;
import net.neoforged.fml.config.ConfigTracker;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.fml.loading.FMLPaths;

/** Registers Tarbound's ponder plugin, and makes sure Ponder's own client config is loaded. */
public final class PonderCompat {
    private PonderCompat() {}

    public static void init() {
        PonderIndex.addPlugin(new TarboundPonderPlugin());
    }

    /**
     * Ponder 1.0.52+mc26.1.2 registers its scene renderer (a picture-in-picture renderer) through Catnip in client
     * setup, but NeoForge gathers those renderers when the game renderer is built, before client setup runs. So the
     * Ponder screen opens with an empty scene. Register it here, on the mod bus at construction time, unless Catnip
     * already has it (Ponder fixed) or another mod with the same workaround got there first (creating-minamalism,
     * Slagworks): NeoForge crashes at startup when a renderer is registered twice. Listen with the lowest priority, so
     * every other mod has had its turn.
     */
    public static void registerPictureInPicture(net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent event) {
        Class<net.createmod.ponder.impl.client.gui.PonderSceneRenderState> state =
                net.createmod.ponder.impl.client.gui.PonderSceneRenderState.class;
        if (!net.createmod.catnip.impl.neoforge.service.NeoForgeClientHooksHelper.PIP_RENDERERS.containsKey(state)
                && !registered(event, state)) {
            event.register(state, net.createmod.ponder.impl.client.gui.PonderSceneRenderer::new);
        }
    }

    /** Whether a mod has already registered a renderer for {@code state} (the event only lets you add). */
    private static boolean registered(net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent event, Class<?> state) {
        try {
            java.lang.reflect.Field renderers = event.getClass().getDeclaredField("renderers");
            renderers.setAccessible(true);
            for (Object r : (java.util.List<?>) renderers.get(event)) {
                if (((net.neoforged.neoforge.client.gui.PictureInPictureRendererRegistration<?>) r).stateClass() == state) {
                    return true;
                }
            }
            return false;
        } catch (ReflectiveOperationException | RuntimeException e) {
            LogUtils.getLogger().warn("Could not check who draws Ponder scenes", e);
            // the mods known to register it themselves
            return net.neoforged.fml.ModList.get().isLoaded("create") || net.neoforged.fml.ModList.get().isLoaded("slagworks");
        }
    }

    /**
     * Ponder 1.0.52+mc26.1.2 registers its client config in client setup, after FML has loaded client configs, so it
     * never loads and opening any scene crashes ("Config value 'editingMode' accessed too early"). Open just that
     * config here. FML's public {@code loadConfigs} would reopen every client config, so this calls its package-private
     * {@code openConfig} for Ponder's alone. Catnip 1.0.52's loader can't fill an empty config either
     * ({@code ConfigValue.set} first checks that a value is already there), so every value starts at its default and the
     * file is read over that. Remove once Ponder registers its config at construction and Catnip can load it.
     */
    public static void loadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(() -> {
            try {
                PonderClientConfig.INSTANCE.editingMode.get();
                return; // loaded: Ponder is fixed
            } catch (IllegalStateException notLoaded) {
                // fall through
            }
            try {
                defaults(PonderClientConfig.INSTANCE);
                java.lang.reflect.Field byMod = ConfigTracker.class.getDeclaredField("configsByMod");
                byMod.setAccessible(true);
                java.lang.reflect.Method open = ConfigTracker.class.getDeclaredMethod("openConfig", ModConfig.class,
                        java.nio.file.Path.class, java.nio.file.Path.class);
                open.setAccessible(true);
                @SuppressWarnings("unchecked")
                java.util.Map<String, java.util.List<ModConfig>> configs =
                        (java.util.Map<String, java.util.List<ModConfig>>) byMod.get(ConfigTracker.INSTANCE);
                for (ModConfig config : configs.getOrDefault("ponder", java.util.List.of())) {
                    if (config.getType() == ModConfig.Type.CLIENT && config.getLoadedConfig() == null) {
                        open.invoke(null, config, FMLPaths.CONFIGDIR.get(), null);
                        LogUtils.getLogger().info("Loaded Ponder's client config late ({})", config.getFileName());
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                LogUtils.getLogger().error("Could not load Ponder's client config (its values stay at their defaults if they were set)", e);
            }
        });
    }

    /** Sets every unset value of {@code config} (and its nested sections) to its default. */
    private static void defaults(net.createmod.catnip.api.config.definition.CatnipConfig config) throws ReflectiveOperationException {
        java.lang.reflect.Field value = net.createmod.catnip.api.config.definition.ConfigValue.class.getDeclaredField("value");
        value.setAccessible(true);
        for (net.createmod.catnip.api.config.definition.ConfigValue<?> v : config.values()) {
            if (value.get(v) == null) {
                value.set(v, v.defaultValue);
            }
        }
        for (net.createmod.catnip.api.config.definition.CatnipConfig nested : config.nested().values()) {
            defaults(nested);
        }
    }
}
