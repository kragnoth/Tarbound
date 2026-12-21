package com.tarbound.compat.jade;

import com.tarbound.Tarbound;
import com.tarbound.block.ScryingFontBlockEntity;
import com.tarbound.network.TarNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Scrying Font: what it has bound, its jobs, and any antennas it can't reach. */
public enum FontJadeProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final Identifier UID = Tarbound.id("scrying_font");

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof ScryingFontBlockEntity font) {
            TarNetwork net = font.network(); // this tick's shared scan
            data.putInt("inventories", net.storage().size());
            data.putInt("machines", net.machines().size());
            data.putInt("jobs", font.jobs().size());
            data.putInt("racks", font.racks());
            data.putInt("jobLimit", font.jobLimit());
            data.putInt("outOfRange", net.outOfRange());
            data.putBoolean("crafting", net.hasCraftingTable());
            data.putInt("energy", font.energy());
            data.putInt("energyCap", com.tarbound.block.ScryingFontBlockEntity.batteryCapacity());
            if (com.tarbound.spirit.Spirit.costs()) {
                data.putInt("spirit", font.spirit());
                data.putInt("spiritCap", com.tarbound.spirit.Spirit.capacity());
            }
        }
    }


    @Override
    public Identifier getUid() {
        return UID;
    }

    /** The tooltip half (Jade 26.1: data and component providers are separate objects with the same id). */
    public enum Client implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("inventories")) {
                return;
            }
            if (data.contains("spirit")) {
                int spirit = data.getIntOr("spirit", 0);
                tooltip.add(Component.translatable("gui.tarbound.spirit.meter", spirit, data.getIntOr("spiritCap", 0))
                        .withStyle(spirit > 0 ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE));
            }
            if (data.getIntOr("energyCap", 0) > 0) {
                tooltip.add(Component.translatable("jade.tarbound.font.battery", data.getIntOr("energy", 0), data.getIntOr("energyCap", 0))
                        .withStyle(ChatFormatting.DARK_PURPLE));
            }
            tooltip.add(Component.translatable("jade.tarbound.font.bound", data.getIntOr("inventories", 0), data.getIntOr("machines", 0))
                    .withStyle(ChatFormatting.GRAY));
            if (data.getIntOr("jobs", 0) > 0) {
                tooltip.add(Component.translatable("jade.tarbound.font.jobs", data.getIntOr("jobs", 0)).withStyle(ChatFormatting.AQUA));
            }
            if (data.getIntOr("racks", 0) > 0) {
                tooltip.add(Component.translatable("jade.tarbound.racks", data.getIntOr("racks", 0), data.getIntOr("jobLimit", 0)).withStyle(ChatFormatting.GOLD));
            }
            if (!data.getBooleanOr("crafting", false)) {
                tooltip.add(Component.translatable("jade.tarbound.font.no_crafting").withStyle(ChatFormatting.DARK_GRAY));
            }
            if (data.getIntOr("outOfRange", 0) > 0) {
                tooltip.add(Component.translatable("gui.tarbound.antennas_out_of_range", data.getIntOr("outOfRange", 0)).withStyle(ChatFormatting.RED));
            }
        }

        @Override
        public Identifier getUid() {
            return UID;
        }
    }
}
