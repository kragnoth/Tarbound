package com.tarbound.block;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;

import com.tarbound.network.FluidKey;
import com.tarbound.network.ItemKey;
import com.tarbound.network.RadioRegistry;
import com.tarbound.network.ShadeRegistry;
import com.tarbound.network.TarNetwork;
import com.tarbound.registry.ModBlockEntities;
import com.tarbound.registry.ModDataComponents;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * A Shade: a spirit left to watch over one order. While the order runs it holds everything the order
 * claimed (taken out of the pool, so nothing else can use it) and what the order's sub-crafts deliver.
 * The held items circle its head.
 */
public class ShadeBlockEntity extends net.minecraft.world.level.block.entity.BlockEntity implements com.tarbound.contract.OrderVessel {
    @Nullable
    private GlobalPos link;
    @Nullable
    private java.util.UUID linkId;
    /** The order it's holding for (0 = free). */
    private int orderId;
    /** How strong it is, 1 to {@link #MAX_RANK}: each Votive Skull fed to it adds one. Sets how big an order it can watch. */
    private int rank = 1;
    public static final int MAX_RANK = 5;
    private final Map<ItemKey, Long> held = new LinkedHashMap<>();
    private final Map<FluidKey, Long> heldFluids = new LinkedHashMap<>();
    /** Client: a few of the held items, most plentiful first, to circle the head. */
    private List<ItemStack> shown = List.of();

    public ShadeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHADE.get(), pos, state);
    }

    // ------------------------------------------------------------------------------------------ tuning

    @Nullable
    public GlobalPos link() {
        return link;
    }

    /** The loaded radio this Shade is tuned to, or null. */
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

    public boolean tunedTo(ScryingFontBlockEntity font) {
        return level != null && link != null
                && RadioRegistry.matches(link, linkId, GlobalPos.of(level.dimension(), font.getBlockPos()), font.radioId());
    }

    // ------------------------------------------------------------------------------------------ the order

    public int orderId() {
        return orderId;
    }

    public boolean free() {
        return orderId == 0;
    }

    public int rank() {
        return rank;
    }

    /** Most steps (sub-crafts plus the thing ordered) an order this Shade watches may have. */
    public int capacity() {
        return capacityOf(rank);
    }

    /** 4, 8, 16, 32, 64 steps for ranks 1 to 5. */
    public static int capacityOf(int rank) {
        return 4 << (Math.max(1, Math.min(MAX_RANK, rank)) - 1);
    }

    /** The lowest rank that can watch an order of {@code steps} steps (MAX_RANK + 1 if none can). */
    public static int rankFor(int steps) {
        for (int r = 1; r <= MAX_RANK; r++) {
            if (capacityOf(r) >= steps) {
                return r;
            }
        }
        return MAX_RANK + 1;
    }

    /** Feeds it a Votive Skull. @return false if it's already as strong as it gets */
    public boolean rankUp() {
        if (rank >= MAX_RANK) {
            return false;
        }
        rank++;
        changed();
        return true;
    }

    @Override
    public BlockPos vesselPos() {
        return worldPosition;
    }

    public void claim(int order) {
        orderId = order;
        changed();
    }

    public Map<ItemKey, Long> held() {
        return held;
    }

    public Map<FluidKey, Long> heldFluids() {
        return heldFluids;
    }

    public void hold(ItemStack stack) {
        if (!stack.isEmpty()) {
            held.merge(ItemKey.of(stack), (long) stack.getCount(), Long::sum);
            changed();
        }
    }

    public void hold(ItemKey key, long n) {
        if (n > 0) {
            held.merge(key, n, Long::sum);
            changed();
        }
    }

    public void holdFluid(FluidStack fluid) {
        if (!fluid.isEmpty()) {
            heldFluids.merge(FluidKey.of(fluid), (long) fluid.getAmount(), Long::sum);
            changed();
        }
    }

    /** Takes up to {@code amount} of exactly {@code proto}. @return how many */
    public int take(ItemStack proto, int amount) {
        ItemKey key = ItemKey.of(proto);
        long have = held.getOrDefault(key, 0L);
        int got = (int) Math.min(have, amount);
        if (got > 0) {
            if (have - got <= 0) {
                held.remove(key);
            } else {
                held.put(key, have - got);
            }
            changed();
        }
        return got;
    }

    public int takeFluid(FluidStack fluid, int amount) {
        FluidKey key = FluidKey.of(fluid);
        long have = heldFluids.getOrDefault(key, 0L);
        int got = (int) Math.min(have, amount);
        if (got > 0) {
            if (have - got <= 0) {
                heldFluids.remove(key);
            } else {
                heldFluids.put(key, have - got);
            }
            changed();
        }
        return got;
    }

    /**
     * Ends the order: everything held goes back into {@code net}'s pool (or, with no pool, drops here),
     * and the Shade is free again.
     */
    public void release(@Nullable TarNetwork net) {
        for (Map.Entry<ItemKey, Long> e : held.entrySet()) {
            long n = e.getValue();
            ItemStack proto = e.getKey().proto();
            while (n > 0) {
                int chunk = (int) Math.min(n, proto.getMaxStackSize());
                ItemStack rest = net != null ? net.insert(proto.copyWithCount(chunk)) : proto.copyWithCount(chunk);
                if (!rest.isEmpty() && level != null) {
                    Block.popResource(level, worldPosition, rest);
                }
                n -= chunk;
            }
        }
        if (net != null) {
            for (Map.Entry<FluidKey, Long> e : heldFluids.entrySet()) {
                net.insertFluid(e.getKey().proto().copyWithAmount((int) Math.min(Integer.MAX_VALUE, e.getValue())), false);
            }
        }
        held.clear();
        heldFluids.clear();
        orderId = 0;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    /** Client: the held items shown circling (up to nine kinds, most plentiful first). */
    public List<ItemStack> shown() {
        return shown;
    }

    /**
     * Every few seconds, a busy Shade checks its radio still knows the order (a radio broken and put back
     * forgets its orders); if not, it gives everything back.
     */
    public static void serverTick(Level level, BlockPos pos, BlockState state, ShadeBlockEntity shade) {
        if (shade.free() || (level.getGameTime() + pos.asLong()) % 100 != 0) {
            return;
        }
        ScryingFontBlockEntity font = shade.radio();
        if (font != null && !font.hasOrder(shade.orderId)) {
            shade.release(font.network());
        }
    }

    // ------------------------------------------------------------------------------------------ registry

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            ShadeRegistry.add(level, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            ShadeRegistry.remove(level, worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null && !level.isClientSide()) {
            ShadeRegistry.remove(level, worldPosition);
        }
    }

    // ------------------------------------------------------------------------------------------ item <-> block

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter input) {
        super.applyImplicitComponents(input);
        Integer r = input.get(ModDataComponents.SHADE_RANK.get());
        if (r != null) {
            rank = Math.max(1, Math.min(MAX_RANK, r));
        }
        GlobalPos fromItem = input.get(ModDataComponents.RADIO_LINK.get());
        if (fromItem != null) {
            link = fromItem;
            linkId = input.get(ModDataComponents.RADIO_ID.get());
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (rank > 1) {
            components.set(ModDataComponents.SHADE_RANK.get(), rank);
        }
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
        output.discard("rank");
    }

    // ------------------------------------------------------------------------------------------ save / sync

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("link", GlobalPos.CODEC, link);
        output.storeNullable("link_id", net.minecraft.core.UUIDUtil.CODEC, link == null ? null : linkId);
        output.putInt("order", orderId);
        output.putInt("rank", rank);
        com.tarbound.util.Held.saveItems(output.childrenList("held"), held);
        com.tarbound.util.Held.saveFluids(output.childrenList("held_fluids"), heldFluids);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        orderId = input.getIntOr("order", 0);
        var shownList = input.list("shown", ItemStack.CODEC);
        if (shownList.isPresent()) {
            // A client update: just the order flag, rank and the items to show.
            rank = Math.max(1, input.getIntOr("rank", 1));
            List<ItemStack> list = new ArrayList<>();
            shownList.get().forEach(list::add);
            shown = List.copyOf(list);
            return;
        }
        link = input.read("link", GlobalPos.CODEC).orElse(null);
        linkId = input.read("link_id", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        rank = Math.max(1, Math.min(MAX_RANK, input.getIntOr("rank", 1)));
        com.tarbound.util.Held.loadItems(input.childrenListOrEmpty("held"), held);
        com.tarbound.util.Held.loadFluids(input.childrenListOrEmpty("held_fluids"), heldFluids);
    }

    /** Clients get the order flag and up to nine held item kinds (most plentiful first), nothing more. */
    @Override
    public net.minecraft.nbt.CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, registries);
        output.putInt("order", orderId);
        output.putInt("rank", rank);
        var list = output.list("shown", ItemStack.CODEC);
        held.entrySet().stream()
                .sorted(Map.Entry.<ItemKey, Long>comparingByValue().reversed())
                .limit(9)
                .forEach(e -> list.add(e.getKey().proto()));
        return output.buildResult();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /**
     * The weakest free Shade loaded in {@code level}, tuned to {@code font}, that can watch an order of {@code steps}
     * steps (so the strong ones stay free for big orders), or null.
     */
    @Nullable
    public static ShadeBlockEntity freeFor(Level level, ScryingFontBlockEntity font, int steps) {
        ShadeBlockEntity best = null;
        for (BlockPos p : ShadeRegistry.all(level)) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof ShadeBlockEntity shade && shade.free() && shade.tunedTo(font)
                    && shade.capacity() >= steps && (best == null || shade.rank < best.rank)) {
                best = shade;
            }
        }
        return best;
    }

    /** The most steps any free Shade tuned to {@code font} can watch; 0 if none is free. */
    public static int bestFree(Level level, ScryingFontBlockEntity font) {
        int best = 0;
        for (BlockPos p : ShadeRegistry.all(level)) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof ShadeBlockEntity shade && shade.free() && shade.tunedTo(font)) {
                best = Math.max(best, shade.capacity());
            }
        }
        return best;
    }

    /** Broken mid-order: the order is called off and the radio gets its stock back (or it spills here). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide() && !free()) {
            ScryingFontBlockEntity font = radio();
            if (font != null) {
                font.cancelOrder(orderId(), this);
            }
            if (!free()) {
                release(null);
            }
        }
    }
}
