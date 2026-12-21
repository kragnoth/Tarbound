package com.tarbound.registry;

import com.tarbound.Tarbound;
import com.tarbound.block.ScryingFontBlockEntity;
import com.tarbound.block.ScribingLecternBlockEntity;
import com.tarbound.block.ReliquaryBlockEntity;
import com.tarbound.block.TarAntennaBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Tarbound.MODID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ScryingFontBlockEntity>> SCRYING_FONT = BLOCK_ENTITIES.register("scrying_font",
            () -> new BlockEntityType<>(ScryingFontBlockEntity::new, ModBlocks.SCRYING_FONT.get()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReliquaryBlockEntity>> RELIQUARY = BLOCK_ENTITIES.register("reliquary",
            () -> new BlockEntityType<>(ReliquaryBlockEntity::new, ModBlocks.RELIQUARY.get()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ScribingLecternBlockEntity>> SCRIBING_LECTERN = BLOCK_ENTITIES.register("scribing_lectern",
            () -> new BlockEntityType<>(ScribingLecternBlockEntity::new, ModBlocks.SCRIBING_LECTERN.get()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TarAntennaBlockEntity>> TAR_ANTENNA = BLOCK_ENTITIES.register("tar_antenna",
            () -> new BlockEntityType<>(TarAntennaBlockEntity::new, ModBlocks.TAR_ANTENNA.get()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.tarbound.block.TransientAntennaBlockEntity>> TRANSIENT_ANTENNA =
            BLOCK_ENTITIES.register("transient_antenna", () -> new BlockEntityType<>(com.tarbound.block.TransientAntennaBlockEntity::new,
                    ModBlocks.TRANSIENT_ANTENNA.get()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.tarbound.block.ShadeBlockEntity>> SHADE =
            BLOCK_ENTITIES.register("shade", () -> new BlockEntityType<>(com.tarbound.block.ShadeBlockEntity::new,
                    ModBlocks.SHADE.get()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.tarbound.block.OssuaryBlockEntity>> OSSUARY =
            BLOCK_ENTITIES.register("ossuary", () -> new BlockEntityType<>(com.tarbound.block.OssuaryBlockEntity::new,
                    ModBlocks.OSSUARY.get()));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.tarbound.block.PitchCaskBlockEntity>> PITCH_CASK =
            BLOCK_ENTITIES.register("pitch_cask", () -> new BlockEntityType<>(com.tarbound.block.PitchCaskBlockEntity::new,
                    ModBlocks.PITCH_CASK.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.tarbound.block.BottomlessSeepBlockEntity>> BOTTOMLESS_SEEP =
            BLOCK_ENTITIES.register("bottomless_seep", () -> new BlockEntityType<>(com.tarbound.block.BottomlessSeepBlockEntity::new,
                    ModBlocks.BOTTOMLESS_SEEP.get()));

    private ModBlockEntities() {}
}
