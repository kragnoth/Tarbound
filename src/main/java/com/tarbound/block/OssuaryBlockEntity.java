package com.tarbound.block;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

import com.tarbound.network.RadioRegistry;
import com.tarbound.registry.ModBlockEntities;
import com.tarbound.registry.ModDataComponents;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The Ossuary only remembers which radio it's tuned to. */
public class OssuaryBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity {
    @Nullable
    private GlobalPos link;
    @Nullable
    private java.util.UUID linkId;

    public OssuaryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OSSUARY.get(), pos, state);
    }

    @Nullable
    public GlobalPos link() {
        return link;
    }

    /** The loaded radio this Ossuary is tuned to, or null. */
    @Nullable
    public ScryingFontBlockEntity radio() {
        if (level == null || link == null || !link.dimension().equals(level.dimension())) {
            return null;
        }
        BlockPos at = linkId != null ? RadioRegistry.find(level, linkId) : null;
        if (at == null) {
            at = link.pos();
        }
        if (!level.isLoaded(at) || !(level.getBlockEntity(at) instanceof ScryingFontBlockEntity font)) {
            return null;
        }
        return linkId == null || linkId.equals(font.radioId()) ? font : null;
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter input) {
        super.applyImplicitComponents(input);
        GlobalPos fromItem = input.get(ModDataComponents.RADIO_LINK.get());
        if (fromItem != null) {
            link = fromItem;
            linkId = input.get(ModDataComponents.RADIO_ID.get());
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (link != null) {
            components.set(ModDataComponents.RADIO_LINK.get(), link);
            if (linkId != null) {
                components.set(ModDataComponents.RADIO_ID.get(), linkId);
            }
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        output.discard("link");
        output.discard("link_id");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("link", GlobalPos.CODEC, link);
        output.storeNullable("link_id", net.minecraft.core.UUIDUtil.CODEC, link == null ? null : linkId);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        link = input.read("link", GlobalPos.CODEC).orElse(null);
        linkId = input.read("link_id", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
    }
}
