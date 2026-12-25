package com.tarbound.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.tarbound.Tarbound;
import com.tarbound.registry.ModFluids;
import com.tarbound.registry.ModMenus;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Vector3f;

public final class TarboundClient {
    private static final Identifier TAR_STILL = Tarbound.id("block/tar_still");
    private static final Identifier TAR_FLOW = Tarbound.id("block/tar_flow");
    private static final Identifier ESSENCE_STILL = Tarbound.id("block/essence_of_the_void_still");
    private static final Identifier ESSENCE_FLOW = Tarbound.id("block/essence_of_the_void_flow");

    private TarboundClient() {
    }

    /** Called from {@link TarboundClientMod} (or from a host mod's client constructor). */
    public static void init(IEventBus modBus) {
        modBus.addListener(TarboundClient::registerScreens);
        modBus.addListener(TarboundClient::registerClientExtensions);
        modBus.addListener(TarboundClient::registerFluidModels);
        modBus.addListener(LinesThroughWalls::register);
        modBus.addListener(TarboundClient::clientSetup);
        if (ModList.get().isLoaded("ponder")) { // PonderCompat only loads with Ponder present
            modBus.addListener(com.tarbound.compat.ponder.PonderCompat::loadComplete);
            modBus.addListener(net.neoforged.bus.api.EventPriority.LOWEST, com.tarbound.compat.ponder.PonderCompat::registerPictureInPicture);
        }
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RecipesReceivedEvent e) ->
                ClientRecipes.set(e.getRecipeMap()));
        modBus.addListener(TarboundClient::addPacks);
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(com.tarbound.registry.ModEntities.WEAKENED_BLAZE.get(), WeakenedBlazeRenderer::new));
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(WeakenedBlazeModel.LAYER, WeakenedBlazeModel::createBodyLayer));
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(com.tarbound.registry.ModEntities.STEWARD.get(), StewardRenderer::new));
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(StewardModel.LAYER, StewardModel::createBodyLayer));
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(com.tarbound.registry.ModBlockEntities.RELIQUARY.get(), ReliquaryRenderer::new));
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(com.tarbound.registry.ModBlockEntities.SHADE.get(), ShadeRenderer::new));
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MachineHighlight::onSubmitGeometry);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(com.tarbound.fluid.TarSwallow::onPlaySound);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(BindingHighlight::onSubmitGeometry);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(BindingHighlight::onClientTick);
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        // Ponder scenes (the "hold W" tutorials) only when Ponder is installed (it ships with Create).
        // PonderCompat is only touched behind this check, so its Ponder imports never load without it.
        if (ModList.get().isLoaded("ponder")) {
            event.enqueueWork(com.tarbound.compat.ponder.PonderCompat::init);
        }
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.SCRYING_FONT.get(), ScryingFontScreen::new);
        event.register(ModMenus.RELIQUARY.get(), ReliquaryScreen::new);
        event.register(ModMenus.SCRIBING_LECTERN.get(), ScribingLecternScreen::new);
        event.register(ModMenus.OSSUARY.get(), OssuaryScreen::new);
        event.register(ModMenus.STEWARD.get(), StewardScreen::new);
    }

    /** Tar and Essence of the Void: thick, close fog in their own colour when the camera is inside. */
    private static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(fog(0.04F, 0.03F, 0.025F, 1.5F), ModFluids.TAR_TYPE.get());
        event.registerFluidType(fog(0.06F, 0.02F, 0.12F, 4.0F), ModFluids.ESSENCE_TYPE.get());
    }

    private static IClientFluidTypeExtensions fog(float r, float g, float b, float end) {
        return new IClientFluidTypeExtensions() {
            @Override
            public void modifyFogColor(Camera camera, float partialTick, ClientLevel level, int renderDistance, float darkenWorldAmount,
                    org.joml.Vector4f fluidFogColor) {
                fluidFogColor.set(r, g, b, fluidFogColor.w());
            }

            @Override
            public void modifyFogRender(Camera camera, net.minecraft.client.renderer.fog.environment.FogEnvironment environment,
                    float renderDistance, float partialTick, net.minecraft.client.renderer.fog.FogData fog) {
                fog.environmentalStart = 0.0F;
                fog.environmentalEnd = end;
            }
        };
    }

    /** 26.1: fluid textures are a FluidModel per fluid. */
    private static void registerFluidModels(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent event) {
        event.register(new net.minecraft.client.renderer.block.FluidModel.Unbaked(new net.minecraft.client.resources.model.sprite.Material(TAR_STILL),
                new net.minecraft.client.resources.model.sprite.Material(TAR_FLOW), null, null), ModFluids.TAR.get(), ModFluids.FLOWING_TAR.get());
        event.register(new net.minecraft.client.renderer.block.FluidModel.Unbaked(new net.minecraft.client.resources.model.sprite.Material(ESSENCE_STILL),
                new net.minecraft.client.resources.model.sprite.Material(ESSENCE_FLOW), null, null), ModFluids.ESSENCE.get(), ModFluids.FLOWING_ESSENCE.get());
    }

    /**
     * "Tarbound: Classic Cubes", shipped inside the mod (resourcepacks/classic_cubes): square radio, simple
     * antennas, flatter item icons. Off by default; players turn it on in the Resource Packs screen.
     */
    private static void addPacks(net.neoforged.neoforge.event.AddPackFindersEvent event) {
        event.addPackFinders(com.tarbound.Tarbound.id("resourcepacks/classic_cubes"),
                net.minecraft.server.packs.PackType.CLIENT_RESOURCES,
                net.minecraft.network.chat.Component.literal("Tarbound: Classic Cubes"),
                net.minecraft.server.packs.repository.PackSource.BUILT_IN, false,
                net.minecraft.server.packs.repository.Pack.Position.TOP);
    }
}
