package com.tarbound.compat.create;

import com.tarbound.config.TarboundConfig;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Create's machines and posts, by block id. They show every side the same slots, which looks like a chest from outside, so
 * touching tar makes them storage: seeds put away into a millstone come out as flour.
 */
public final class CreateMachines {
    private static final Set<String> MACHINES = Set.of("basin", "millstone", "mechanical_saw", "deployer", "crushing_wheel_controller",
            "mechanical_crafter", "item_drain", "spout", "packager", "repackager", "package_frogport", "stock_ticker", "track_station");

    private CreateMachines() {}

    /** A Create machine the pool has to leave alone. Off unless the server config says so: older bases may keep things in one. */
    public static boolean isMachine(BlockState state) {
        if (!TarboundConfig.SERVER.createSupport.get() || !TarboundConfig.SERVER.createMachinesArentStorage.get()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("create") && (MACHINES.contains(id.getPath()) || id.getPath().endsWith("_postbox"));
    }
}
