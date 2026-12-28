package com.tarbound.gametest;

import static com.tarbound.gametest.TarboundPlaytests.PLAYGROUND;
import static com.tarbound.gametest.TarboundPlaytests.chest;
import static com.tarbound.gametest.TarboundPlaytests.contractItem;
import static com.tarbound.gametest.TarboundPlaytests.install;
import static com.tarbound.gametest.TarboundPlaytests.jobsLine;
import static com.tarbound.gametest.TarboundPlaytests.menu;
import static com.tarbound.gametest.TarboundPlaytests.pool;
import static com.tarbound.gametest.TarboundPlaytests.radio;
import static com.tarbound.gametest.TarboundPlaytests.reliquaryOn;
import static com.tarbound.gametest.TarboundPlaytests.requester;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlock;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.tarbound.Tarbound;
import com.tarbound.block.ScryingFontBlockEntity;
import com.tarbound.compat.create.CrafterGrid;
import com.tarbound.compat.create.CreateCompat;
import com.tarbound.config.TarboundConfig;
import com.tarbound.contract.ContractData;
import com.tarbound.contract.ContractJob;
import com.tarbound.network.BoundInventory;
import com.tarbound.network.ItemKey;
import com.tarbound.network.MachineLoader;
import com.tarbound.network.PoolAccess;
import com.tarbound.network.TarNetwork;
import com.tarbound.registry.ModBlocks;
import com.tarbound.registry.ModEntities;
import com.tarbound.registry.ModItems;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.createmod.catnip.math.Pointing;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The playtests that need Create; only registered with Create in the run (-Pdev_create=true). */
@PrefixGameTestTemplate(false)
public final class CreatePlaytests {
    /** Not a GameTestHolder: that would load this class without Create. */
    @EventBusSubscriber(modid = Tarbound.MODID, bus = EventBusSubscriber.Bus.MOD)
    static final class Registration {
        private Registration() {}

        @SubscribeEvent
        static void register(RegisterGameTestsEvent event) {
            if (CreateCompat.loaded()) {
                event.register(CreatePlaytests.class);
            }
        }
    }

    private static final BlockPos RADIO = new BlockPos(2, 3, 10);
    private static final BlockPos STORE = new BlockPos(3, 3, 10);

    private CreatePlaytests() {}

    // ------------------------------------------------------------------------------------------ building helpers

    private static Block block(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", name));
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", name));
    }

    /** Tar from x 2 along z 10 under a radio and a chest of {@code items}. */
    private static ScryingFontBlockEntity base(GameTestHelper h, int tarTo, ItemStack... items) {
        for (int x = 2; x <= tarTo; x++) {
            h.setBlock(new BlockPos(x, 2, 10), ModBlocks.TAR.get());
        }
        ScryingFontBlockEntity font = radio(h, RADIO);
        chest(h, STORE, items);
        return font;
    }

    private static void motor(GameTestHelper h, BlockPos pos, Direction out, int rpm) {
        h.setBlock(pos, block("creative_motor").defaultBlockState().setValue(BlockStateProperties.FACING, out));
        h.<CreativeMotorBlockEntity>getBlockEntity(pos).generatedSpeed.setValue(rpm);
    }

    /** A cogwheel in the crafters' plane, turned from behind. */
    private static void turn(GameTestHelper h, BlockPos cog, Direction front, int rpm) {
        h.setBlock(cog, block("cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, front.getAxis()));
        motor(h, cog.relative(front.getOpposite()), front, rpm);
    }

    private static BlockState crafter(Direction front, Direction to) {
        BlockState base = AllBlocks.MECHANICAL_CRAFTER.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front);
        for (Pointing p : Pointing.values()) {
            BlockState s = base.setValue(MechanicalCrafterBlock.POINTING, p);
            if (MechanicalCrafterBlock.getTargetDirection(s) == to) {
                return s;
            }
        }
        throw new IllegalStateException("no crafter facing " + front + " points " + to);
    }

    /** Columns hand down, the bottom row hands west: the result leaves west of the bottom left crafter. */
    private static void grid(GameTestHelper h, Direction front, int x0, int x1, int y1) {
        for (int x = x0; x <= x1; x++) {
            for (int y = 3; y <= y1; y++) {
                h.setBlock(new BlockPos(x, y, 10), crafter(front, y == 3 ? Direction.WEST : Direction.DOWN));
            }
        }
    }

    private static ItemStack held(GameTestHelper h, BlockPos crafter) {
        return h.<MechanicalCrafterBlockEntity>getBlockEntity(crafter).getInventory().getStackInSlot(0);
    }

    private static String loose(GameTestHelper h) {
        StringBuilder b = new StringBuilder();
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(8, 4, 8))).inflate(8))) {
            b.append(' ').append(e.getItem()).append('@').append(h.relativePos(e.blockPosition()).toShortString());
        }
        return b.toString();
    }

    private static void nothingThrownOut(GameTestHelper h) {
        h.onEachTick(() -> h.assertTrue(loose(h).isEmpty(), "thrown out:" + loose(h)));
    }

    private static String refusal(ScryingFontBlockEntity font) {
        return jobsLine(font) + (font.jobs().isEmpty() || font.jobs().get(0).refusal() == null ? "" : " refusal: " + font.jobs().get(0).refusal().getString());
    }

    private static ContractData contract(ItemStack out, ItemStack... in) {
        List<List<ItemStack>> inputs = new ArrayList<>();
        for (ItemStack s : in) {
            inputs.add(List.of(s));
        }
        return ContractData.of(inputs, List.of(out));
    }

    private static ItemStack of(Item item) {
        return new ItemStack(item);
    }

    private static void request(GameTestHelper h, ScryingFontBlockEntity font, BlockPos machine, int crafts) {
        ServerPlayer sp = requester(h);
        h.runAfterDelay(20, () -> {
            menu(h, sp, RADIO).requestJob(sp, h.absolutePos(machine), 0, crafts);
            h.assertTrue(!font.jobs().isEmpty(), "the job was refused");
        });
    }

    /** Whatever is asked for, up to what was put in; counts what was really taken. */
    private static final class Pocket implements MachineLoader.Source {
        final Map<ItemKey, Long> items = new HashMap<>();
        final int start;

        Pocket(ItemStack... stacks) {
            for (ItemStack s : stacks) {
                items.merge(ItemKey.of(s), (long) s.getCount(), Long::sum);
            }
            start = size();
        }

        int size() {
            return items.values().stream().mapToInt(Long::intValue).sum();
        }

        int taken() {
            return start - size();
        }

        @Override
        public Map<ItemKey, Long> snapshot() {
            return new HashMap<>(items);
        }

        @Override
        public int take(ItemStack proto, int amount) {
            int n = (int) Math.min(amount, items.getOrDefault(ItemKey.of(proto), 0L));
            items.merge(ItemKey.of(proto), (long) -n, Long::sum);
            return n;
        }

        @Override
        public void giveBack(ItemStack stack) {
            items.merge(ItemKey.of(stack), (long) stack.getCount(), Long::sum);
        }
    }

    // ------------------------------------------------------------------------------------------ mechanical crafters

    /** A 3x5 grid and a pattern with gaps: the grips come out of the last crafter into a chest the radio sees. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 2400)
    public static void createCrafterGrid(GameTestHelper h) {
        Item hand = item("brass_hand"), mech = item("precision_mechanism"), brass = item("brass_ingot"), grip = item("extendo_grip");
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(hand, 2), new ItemStack(mech, 2), new ItemStack(brass, 2), new ItemStack(Items.STICK, 12),
                new ItemStack(Items.CANDLE, 2));
        grid(h, Direction.SOUTH, 6, 8, 7);
        turn(h, new BlockPos(9, 3, 10), Direction.SOUTH, 64);
        chest(h, new BlockPos(5, 3, 10));
        BlockPos crafter = new BlockPos(7, 5, 10);
        install(h, reliquaryOn(h, RADIO, crafter, Direction.NORTH),
                contractItem(contract(of(grip), of(brass), of(mech), new ItemStack(Items.STICK, 6), of(hand))));
        request(h, font, crafter, 2);
        nothingThrownOut(h);
        h.succeedWhen(() -> {
            h.assertTrue(pool(font, grip) == 2, "grips: " + pool(font, grip) + ";" + refusal(font));
            h.assertTrue(pool(font, Items.STICK) == 0 && pool(font, brass) == 0, "leftovers: sticks " + pool(font, Items.STICK));
            h.assertTrue(font.jobs().isEmpty(), "job still listed:" + jobsLine(font));
        });
    }

    /** A 5x5 grid and 21 filled cells, from a contract folded down to three inputs. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 2400)
    public static void createCrafterBigPattern(GameTestHelper h) {
        Item alloy = item("andesite_alloy"), wheel = item("crushing_wheel");
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(alloy, 16), new ItemStack(Items.OAK_PLANKS, 4), new ItemStack(Items.STONE, 1),
                new ItemStack(Items.CANDLE, 2));
        grid(h, Direction.SOUTH, 6, 10, 7);
        turn(h, new BlockPos(11, 3, 10), Direction.SOUTH, 64);
        chest(h, new BlockPos(5, 3, 10));
        BlockPos crafter = new BlockPos(8, 5, 10);
        install(h, reliquaryOn(h, RADIO, crafter, Direction.NORTH),
                contractItem(contract(new ItemStack(wheel, 2), new ItemStack(alloy, 16), new ItemStack(Items.OAK_PLANKS, 4), of(Items.STONE))));
        request(h, font, crafter, 1);
        nothingThrownOut(h);
        h.succeedWhen(() -> h.assertTrue(pool(font, wheel) == 2 && pool(font, alloy) == 0, "wheels: " + pool(font, wheel) + ";" + refusal(font)));
    }

    /**
     * Handedness: a lopsided pattern that may not be mirrored (dirt+cobble over sand -> sponge) on a 2x2 grid facing the
     * other way. Laid out the wrong way round, Create would throw the items out instead.
     */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 1200)
    public static void createCrafterHandedness(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(Items.DIRT, 3), new ItemStack(Items.COBBLESTONE, 3), new ItemStack(Items.SAND, 3),
                new ItemStack(Items.CANDLE, 1));
        grid(h, Direction.NORTH, 6, 7, 4);
        turn(h, new BlockPos(8, 3, 10), Direction.NORTH, 64);
        chest(h, new BlockPos(5, 3, 10));
        BlockPos crafter = new BlockPos(7, 4, 10);
        install(h, reliquaryOn(h, RADIO, crafter, Direction.UP), contractItem(contract(of(Items.SPONGE), of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND))));
        request(h, font, crafter, 3);
        nothingThrownOut(h);
        h.succeedWhen(() -> h.assertTrue(pool(font, Items.SPONGE) == 3 && pool(font, Items.DIRT) == 0, "sponges: " + pool(font, Items.SPONGE) + ";" + refusal(font)));
    }

    /** Two L-shaped grids, one the mirror image of the other: only a recipe that may be mirrored goes into both. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 600)
    public static void createCrafterMirrorsOnlyWhereAllowed(GameTestHelper h) {
        Direction front = Direction.NORTH;
        h.setBlock(new BlockPos(6, 4, 10), crafter(front, Direction.WEST));
        h.setBlock(new BlockPos(5, 4, 10), crafter(front, Direction.DOWN));
        h.setBlock(new BlockPos(5, 3, 10), crafter(front, Direction.WEST));
        turn(h, new BlockPos(7, 4, 10), front, 64);
        h.setBlock(new BlockPos(10, 4, 10), crafter(front, Direction.EAST));
        h.setBlock(new BlockPos(11, 4, 10), crafter(front, Direction.DOWN));
        h.setBlock(new BlockPos(11, 3, 10), crafter(front, Direction.EAST));
        turn(h, new BlockPos(9, 4, 10), front, 64);
        BlockPos outA = new BlockPos(4, 3, 10), outB = new BlockPos(12, 3, 10);
        chest(h, outA);
        chest(h, outB);
        List<BlockPos> grids = List.of(h.absolutePos(new BlockPos(5, 4, 10)), h.absolutePos(new BlockPos(11, 4, 10)));
        ContractData fixed = contract(of(Items.SPONGE), of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND));
        ContractData mirrored = contract(of(Items.WET_SPONGE), of(Items.GRAVEL), of(Items.CLAY_BALL), of(Items.FLINT));
        nothingThrownOut(h);
        int[] went = {0};
        h.runAfterDelay(20, () -> {
            for (BlockPos grid : grids) {
                Pocket pocket = new Pocket(of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND));
                Component why = CrafterGrid.load(h.getLevel(), grid, fixed, pocket);
                h.assertTrue(pocket.taken() == (why == null ? 3 : 0), "took " + pocket.taken() + " though it said " + why);
                went[0] += why == null ? 1 : 0;
            }
            h.assertTrue(went[0] == 1, "a pattern that can't be mirrored went into " + went[0] + " of two mirrored grids");
        });
        h.runAfterDelay(300, () -> {
            for (BlockPos grid : grids) {
                Component why = CrafterGrid.load(h.getLevel(), grid, mirrored, new Pocket(of(Items.GRAVEL), of(Items.CLAY_BALL), of(Items.FLINT)));
                h.assertTrue(why == null, "refused: " + (why == null ? "" : why.getString()));
            }
        });
        h.succeedWhen(() -> {
            int plain = container(h, outA).countItem(Items.SPONGE) + container(h, outB).countItem(Items.SPONGE);
            h.assertTrue(plain == 1 && container(h, outA).countItem(Items.WET_SPONGE) == 1 && container(h, outB).countItem(Items.WET_SPONGE) == 1,
                    "sponges " + plain + ", wet " + container(h, outA).countItem(Items.WET_SPONGE) + " and " + container(h, outB).countItem(Items.WET_SPONGE));
        });
    }

    /** The recipe viewer's "+" at the radio lays the pattern out too, instead of filling crafters first to last. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 600)
    public static void createCrafterFilledFromViewer(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND));
        grid(h, Direction.NORTH, 6, 7, 4);
        turn(h, new BlockPos(8, 3, 10), Direction.NORTH, 64);
        chest(h, new BlockPos(5, 3, 10));
        BlockPos crafter = new BlockPos(6, 3, 10);
        reliquaryOn(h, RADIO, crafter, Direction.NORTH);
        ServerPlayer sp = requester(h);
        h.runAfterDelay(20, () -> menu(h, sp, RADIO).fillMachine(sp, h.absolutePos(crafter),
                List.of(List.of(of(Items.DIRT)), List.of(of(Items.COBBLESTONE)), List.of(of(Items.SAND))), List.of()));
        nothingThrownOut(h);
        h.succeedWhen(() -> h.assertTrue(pool(font, Items.SPONGE) == 1 && pool(font, Items.DIRT) == 0, "sponges: " + pool(font, Items.SPONGE)));
    }

    /** Something already lies in one crafter: the job waits and says why, takes nothing, and leaves that item alone. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 200)
    public static void createCrafterBusyIsLeftAlone(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND), new ItemStack(Items.CANDLE, 1));
        grid(h, Direction.NORTH, 6, 7, 4);
        turn(h, new BlockPos(8, 3, 10), Direction.NORTH, 64);
        BlockPos crafter = new BlockPos(7, 4, 10), other = new BlockPos(6, 4, 10);
        install(h, reliquaryOn(h, RADIO, crafter, Direction.UP), contractItem(contract(of(Items.SPONGE), of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND))));
        h.<MechanicalCrafterBlockEntity>getBlockEntity(other).getInventory().insertItem(0, of(Items.SPONGE), false);
        request(h, font, crafter, 1);
        h.runAfterDelay(100, () -> {
            h.assertTrue(held(h, other).is(Items.SPONGE) && pool(font, Items.SPONGE) == 0, "the item in the crafter went somewhere");
            h.assertTrue(pool(font, Items.DIRT) == 1 && pool(font, Items.COBBLESTONE) == 1 && pool(font, Items.SAND) == 1, "inputs were taken");
            ContractJob job = font.jobs().get(0);
            h.assertTrue(job.status() == ContractJob.Status.MACHINE_BUSY && job.refusal() != null, "job:" + refusal(font));
            h.succeed();
        });
    }

    /** Half the grid is in a chunk that isn't loaded: nothing is taken, and that chunk stays unloaded. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 600)
    public static void createCrafterHalfUnloaded(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos far = h.absolutePos(new BlockPos(0, 0, 7000));
        BlockPos near = new BlockPos((far.getX() & ~15) + 15, far.getY() + 3, (far.getZ() & ~15) + 8);
        BlockPos away = near.east();
        ChunkPos nearChunk = new ChunkPos(near), awayChunk = new ChunkPos(away);
        level.getChunkSource().addRegionTicket(TicketType.FORCED, nearChunk, 0, nearChunk);
        level.getChunkSource().addRegionTicket(TicketType.FORCED, awayChunk, 0, awayChunk);
        level.getChunk(near);
        level.getChunk(away);
        level.setBlockAndUpdate(near, crafter(Direction.SOUTH, Direction.EAST));
        level.setBlockAndUpdate(away, crafter(Direction.SOUTH, Direction.EAST));
        ContractData contract = contract(of(Items.SPONGE), of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND));
        boolean[] gone = {false};
        h.runAfterDelay(5, () -> {
            Pocket pocket = new Pocket(of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND));
            String loaded = String.valueOf(CrafterGrid.load(level, near, contract, pocket));
            h.assertTrue(loaded.contains("no_speed"), "both chunks loaded, but: " + loaded);
            level.getChunkSource().removeRegionTicket(TicketType.FORCED, awayChunk, 0, awayChunk);
            gone[0] = true;
        });
        h.succeedWhen(() -> {
            h.assertTrue(gone[0] && level.isLoaded(near) && !level.isLoaded(away), "the far half is still loaded");
            Pocket pocket = new Pocket(of(Items.DIRT), of(Items.COBBLESTONE), of(Items.SAND));
            String why = String.valueOf(CrafterGrid.load(level, near, contract, pocket));
            level.getChunkSource().removeRegionTicket(TicketType.FORCED, nearChunk, 0, nearChunk);
            h.assertTrue(why.contains("not_loaded") && pocket.taken() == 0, "said " + why + ", took " + pocket.taken());
            h.assertTrue(!level.isLoaded(away), "asking loaded the chunk");
        });
    }

    // ------------------------------------------------------------------------------------------ mixers and presses

    private static void mixer(GameTestHelper h, BlockPos basin, int rpm) {
        h.setBlock(basin, block("basin"));
        h.setBlock(basin.above(2), block("mechanical_mixer"));
        h.setBlock(basin.above(2).north(), block("cogwheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        motor(h, basin.above(1).north(), Direction.UP, rpm);
    }

    /** The press packs what's in its basin: a Reliquary on the press loads the nuggets and takes the ingots. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 1200)
    public static void createPressWorksItsBasin(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(Items.IRON_NUGGET, 18), new ItemStack(Items.CANDLE, 1));
        BlockPos basin = new BlockPos(9, 3, 6), press = basin.above(2);
        h.setBlock(basin, block("basin"));
        h.setBlock(press, block("mechanical_press").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        motor(h, press.north(), Direction.SOUTH, 128);
        install(h, reliquaryOn(h, RADIO, press, Direction.UP), contractItem(contract(of(Items.IRON_INGOT), new ItemStack(Items.IRON_NUGGET, 9))));
        request(h, font, press, 2);
        h.succeedWhen(() -> h.assertTrue(pool(font, Items.IRON_INGOT) == 2 && pool(font, Items.IRON_NUGGET) == 0,
                "ingots: " + pool(font, Items.IRON_INGOT) + ", nuggets " + pool(font, Items.IRON_NUGGET) + ";" + refusal(font)));
    }

    /** Plant wax: four seeds in a basin over a burning blaze burner, with the Reliquary on the basin. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 2000)
    public static void createPlantWax(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(Items.WHEAT_SEEDS, 8), new ItemStack(Items.CANDLE, 1));
        BlockPos basin = new BlockPos(9, 4, 6), burner = basin.below();
        h.setBlock(burner, block("blaze_burner").defaultBlockState().setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        BlockPos at = h.absolutePos(burner);
        h.assertTrue(BlazeBurnerBlock.tryInsert(h.getLevel().getBlockState(at), h.getLevel(), at, new ItemStack(Items.COAL), true, false, false).getResult().consumesAction(),
                "the blaze burner didn't take the coal");
        mixer(h, basin, 128);
        install(h, reliquaryOn(h, RADIO, basin, Direction.SOUTH), contractItem(contract(of(ModItems.PLANT_WAX.get()), of(Items.WHEAT_SEEDS), of(Items.WHEAT_SEEDS),
                of(Items.WHEAT_SEEDS), of(Items.WHEAT_SEEDS))));
        request(h, font, basin, 2);
        h.succeedWhen(() -> h.assertTrue(pool(font, ModItems.PLANT_WAX.get()) == 2 && pool(font, Items.WHEAT_SEEDS) == 0,
                "wax: " + pool(font, ModItems.PLANT_WAX.get()) + ", seeds " + pool(font, Items.WHEAT_SEEDS) + ";" + refusal(font)));
    }

    /**
     * The Reliquary on the mixer instead: items and water go into the basin beneath and the dough comes back. The basin
     * touches the tar, and still isn't storage while the mixer is bound.
     */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 2000)
    public static void createMixerWorksItsBasin(GameTestHelper h) {
        Item flour = item("wheat_flour"), dough = item("dough");
        ScryingFontBlockEntity font = base(h, 6, new ItemStack(flour, 3), new ItemStack(Items.CANDLE, 1));
        BlockPos tank = new BlockPos(4, 3, 10), basin = new BlockPos(6, 3, 10), mixer = basin.above(2);
        h.setBlock(tank, block("fluid_tank"));
        mixer(h, basin, 128);
        ContractData contract = ContractData.of(List.of(List.of(of(flour))), List.of(of(dough)), List.of(new FluidStack(Fluids.WATER, 1000)), List.of());
        install(h, reliquaryOn(h, RADIO, mixer, Direction.UP), contractItem(contract));
        h.runAfterDelay(5, () -> {
            int in = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(tank), Direction.UP).fill(new FluidStack(Fluids.WATER, 3000), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(in == 3000, "the tank took " + in);
        });
        request(h, font, mixer, 3);
        h.succeedWhen(() -> {
            TarNetwork net = font.network();
            BoundInventory bound = net.find(h.absolutePos(mixer));
            h.assertTrue(bound != null && bound.slots().size() > 0 && bound.tanksAt().equals(h.absolutePos(basin)), "the mixer isn't bound to its basin");
            h.assertTrue(net.bound().stream().noneMatch(b -> b.pos().equals(h.absolutePos(basin))), "the basin is in the pool as well");
            h.assertTrue(net.tanks().stream().noneMatch(t -> t.pos().equals(h.absolutePos(basin))), "the basin's tanks are in the pool as well");
            h.assertTrue(pool(font, dough) == 3 && pool(font, flour) == 0, "dough: " + pool(font, dough) + ";" + refusal(font));
            h.assertTrue(net.fluidAmount(new FluidStack(Fluids.WATER, 1)) == 0, "water left: " + net.fluidAmount(new FluidStack(Fluids.WATER, 1)));
        });
    }

    /** Spirit heats a Blaze Burner for plant wax: no fire while the basin is empty, then paid for, and never with the switch off. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 1200)
    public static void createSpiritHeatsBurner(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(Items.WHEAT_SEEDS, 8), new ItemStack(Items.CANDLE, 1));
        BlockPos basin = new BlockPos(9, 4, 6), burner = basin.below();
        h.setBlock(burner, block("blaze_burner").defaultBlockState().setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        mixer(h, basin, 128);
        reliquaryOn(h, RADIO, burner, Direction.SOUTH);
        install(h, reliquaryOn(h, RADIO, basin, Direction.SOUTH), contractItem(contract(of(ModItems.PLANT_WAX.get()), of(Items.WHEAT_SEEDS), of(Items.WHEAT_SEEDS),
                of(Items.WHEAT_SEEDS), of(Items.WHEAT_SEEDS))));
        BlazeBurnerBlockEntity fire = h.getBlockEntity(burner);
        h.runAfterDelay(18, () -> h.assertTrue(fire.getRemainingBurnTime() == 0, "it burns for an empty basin"));
        request(h, font, basin, 2);
        boolean[] lit = {false};
        h.onEachTick(() -> {
            lit[0] |= fire.getRemainingBurnTime() > 0;
            h.assertTrue(fire.getActiveFuel() != BlazeBurnerBlockEntity.FuelType.SPECIAL, "Spirit superheated the burner");
        });
        h.succeedWhen(() -> {
            h.assertTrue(pool(font, ModItems.PLANT_WAX.get()) == 2 && pool(font, Items.WHEAT_SEEDS) == 0, "wax: " + pool(font, ModItems.PLANT_WAX.get())
                    + ", burning " + fire.getRemainingBurnTime() + ";" + refusal(font));
            h.assertTrue(lit[0], "the wax was made without the burner ever burning");
        });
    }

    /** What the heat costs and when it's wanted, asked directly: the switch, an empty basin, and the bill for 200 ticks. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 200)
    public static void createBurnerHeatIsPaidFor(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(Items.CANDLE, 1));
        BlockPos basin = new BlockPos(9, 4, 6), burner = basin.below(), at = h.absolutePos(burner);
        h.setBlock(burner, block("blaze_burner").defaultBlockState().setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        mixer(h, basin, 32);
        BlazeBurnerBlockEntity fire = h.getBlockEntity(burner);
        int cost = TarboundConfig.SERVER.createBurnerCost.get();
        int[] before = {0};
        h.runAfterDelay(20, () -> {
            h.assertTrue(!CreateCompat.wantsHeat(h.getLevel(), at), "an empty basin wants heat");
            h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(basin), Direction.UP).insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 4), false);
            h.assertTrue(CreateCompat.wantsHeat(h.getLevel(), at), "a basin with seeds wants no heat");
            boolean off;
            TarboundConfig.SERVER.createBurners.set(false);
            try {
                off = CreateCompat.wantsHeat(h.getLevel(), at);
            } finally {
                TarboundConfig.SERVER.createBurners.set(true);
            }
            h.assertTrue(!off, "switched off, it still wants heat");
            before[0] = font.spirit();
            h.assertTrue(before[0] >= cost, "no Spirit to test with: " + before[0]);
            reliquaryOn(h, RADIO, burner, Direction.SOUTH);
        });
        h.runAfterDelay(27, () -> {
            h.assertTrue(fire.getRemainingBurnTime() > 150 && fire.getRemainingBurnTime() <= 200, "burn time: " + fire.getRemainingBurnTime());
            h.assertTrue(before[0] - font.spirit() == cost, "Spirit spent: " + (before[0] - font.spirit()) + ", expected " + cost);
            h.succeed();
        });
    }

    /** A Display Link on the radio writes storage, jobs and Spirit onto a sign, and nothing with the switch off. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 200)
    public static void createDisplayLinkReadsRadio(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(Items.COBBLESTONE, 48), new ItemStack(Items.CANDLE, 1));
        BlockPos link = RADIO.above(), sign = new BlockPos(6, 3, 6);
        h.setBlock(sign, Blocks.OAK_SIGN);
        h.setBlock(link, block("display_link").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        DisplayLinkBlockEntity be = h.getBlockEntity(link);
        be.target(h.absolutePos(sign));
        h.runAfterDelay(10, () -> {
            List<DisplaySource> sources = DisplaySource.getAll(h.getLevel(), h.absolutePos(RADIO));
            h.assertTrue(sources.size() == 3, "sources on a radio: " + sources.size());
            font.addJob(contract(of(Items.STONE), of(Items.COBBLESTONE)), 7);
            String storage = shown(h, be, sign, sources, "radio_storage"), jobs = shown(h, be, sign, sources, "radio_jobs"),
                    spirit = shown(h, be, sign, sources, "radio_spirit");
            h.assertTrue(storage.contains("48") && storage.contains("Cobblestone"), "storage: " + storage);
            h.assertTrue(jobs.contains("0/7") && jobs.contains("Stone"), "jobs: " + jobs);
            h.assertTrue(spirit.contains(font.spirit() + "/"), "spirit: " + spirit);
            String off;
            TarboundConfig.SERVER.createDisplays.set(false);
            try {
                off = shown(h, be, sign, sources, "radio_spirit");
            } finally {
                TarboundConfig.SERVER.createDisplays.set(true);
            }
            h.assertTrue(off.lines().findFirst().orElse("").isBlank(), "switched off, it shows " + off);
            h.succeed();
        });
    }

    /** A packager on the radio: a package goes into storage whole, a package that doesn't fit stays packed, and nothing with the switch off. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 200)
    public static void createPackagesUnpackIntoStorage(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5);
        BlockPos packager = RADIO.above();
        h.setBlock(packager, block("packager").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        ItemStack box = PackageItem.containing(List.of(new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.IRON_INGOT, 6), new ItemStack(Items.WHEAT, 5)));
        ItemStack twoKinds = PackageItem.containing(List.of(new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.EMERALD, 4)));
        h.runAfterDelay(5, () -> {
            var slot = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(packager), Direction.UP);
            TarboundConfig.SERVER.createPackages.set(false);
            boolean off;
            try {
                off = slot.insertItem(0, box, false).isEmpty();
            } finally {
                TarboundConfig.SERVER.createPackages.set(true);
            }
            h.assertTrue(!off && pool(font, Items.IRON_INGOT) == 0, "switched off, it opened the package");
            h.assertTrue(slot.insertItem(0, box, false).isEmpty(), "the package was refused");
            h.assertTrue(pool(font, Items.IRON_INGOT) == 70 && pool(font, Items.WHEAT) == 5,
                    "iron " + pool(font, Items.IRON_INGOT) + ", wheat " + pool(font, Items.WHEAT));
            for (int i = 0; i < container(h, STORE).getContainerSize() - 1; i++) {
                container(h, STORE).setItem(i, new ItemStack(Items.DIRT, 64));
            }
            container(h, STORE).setItem(container(h, STORE).getContainerSize() - 1, ItemStack.EMPTY);
        });
        nothingThrownOut(h);
        h.runAfterDelay(60, () -> {
            var slot = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(packager), Direction.UP);
            h.assertTrue(!slot.insertItem(0, twoKinds, false).isEmpty(), "it took a package with one slot free for two kinds");
            h.assertTrue(pool(font, Items.DIAMOND) == 0 && pool(font, Items.EMERALD) == 0, "part of the package was unpacked");
            container(h, STORE).setItem(0, ItemStack.EMPTY);
            h.assertTrue(slot.insertItem(0, twoKinds, false).isEmpty(), "with room for it, the package was refused");
            h.assertTrue(pool(font, Items.DIAMOND) == 3 && pool(font, Items.EMERALD) == 4, "the package didn't arrive");
            h.succeed();
        });
    }

    private static String shown(GameTestHelper h, DisplayLinkBlockEntity link, BlockPos sign, List<DisplaySource> sources, String id) {
        link.activeSource = sources.stream().filter(s -> s.getName().getString().equals(
                net.minecraft.network.chat.Component.translatable("tarbound.display_source." + id).getString())).findFirst().orElseThrow();
        link.updateGatheredData();
        StringBuilder text = new StringBuilder();
        for (var line : ((net.minecraft.world.level.block.entity.SignBlockEntity) h.getBlockEntity(sign)).getFrontText().getMessages(false)) {
            text.append(line.getString()).append('\n');
        }
        return text.toString();
    }

    /** The config switches: off, a mixer isn't a machine and a crafter is an ordinary block with a slot. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 100)
    public static void createSwitchesOff(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5);
        BlockPos basin = new BlockPos(9, 3, 6), mixer = basin.above(2), crafter = new BlockPos(12, 3, 6);
        h.setBlock(basin, block("basin"));
        h.setBlock(mixer, block("mechanical_mixer"));
        h.setBlock(crafter, crafter(Direction.NORTH, Direction.WEST));
        reliquaryOn(h, RADIO, mixer, Direction.UP);
        BlockState state = h.getLevel().getBlockState(h.absolutePos(crafter));
        h.runAfterDelay(5, () -> {
            BlockPos radio = font.getBlockPos(), at = h.absolutePos(mixer);
            h.assertTrue(TarNetwork.scan(h.getLevel(), radio).find(at) != null && CreateCompat.isCrafter(state), "on by default");
            for (var flag : List.of(TarboundConfig.SERVER.createSupport, TarboundConfig.SERVER.createBasins, TarboundConfig.SERVER.createCrafters)) {
                boolean all = flag == TarboundConfig.SERVER.createSupport;
                flag.set(false);
                boolean mixerBound = TarNetwork.scan(h.getLevel(), radio).find(at) != null;
                boolean grid = CreateCompat.isCrafter(state);
                flag.set(true);
                h.assertTrue(mixerBound == (!all && flag != TarboundConfig.SERVER.createBasins), "mixer bound: " + mixerBound + " with " + flag.getPath() + " off");
                h.assertTrue(grid == (!all && flag != TarboundConfig.SERVER.createCrafters), "crafter grid: " + grid + " with " + flag.getPath() + " off");
            }
            h.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------ sequenced assembly

    private static final BlockPos DEPLOYER = new BlockPos(7, 5, 6), PRESS = new BlockPos(11, 5, 6);

    /** A tool two blocks over a depot, turned from the north. */
    static net.minecraft.world.Container container(GameTestHelper h, BlockPos pos) {
        return h.getBlockEntity(pos);
    }

    private static void station(GameTestHelper h, BlockPos tool, BlockState state) {
        h.setBlock(tool.below(2), block("depot"));
        h.setBlock(tool, state);
        motor(h, tool.north(), Direction.SOUTH, 128);
    }

    private static void deployerStation(GameTestHelper h) {
        station(h, DEPLOYER, block("deployer").defaultBlockState().setValue(BlockStateProperties.FACING, Direction.DOWN)
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, false));
    }

    private static void pressStation(GameTestHelper h) {
        station(h, PRESS, block("mechanical_press").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    /** Paper, then twice over a stick, a press and a feather; written with one of each, as JEI shows it. */
    private static ContractData twoLoops(GameTestHelper h) {
        return CreateCompat.assemblyTotals(h.getLevel(), contract(of(Items.HEART_OF_THE_SEA), of(Items.PAPER), of(Items.STICK), of(Items.FEATHER)));
    }

    private static long halfMade(ScryingFontBlockEntity font) {
        return font.network().countContents().entrySet().stream().filter(e -> CreateCompat.isHalfMade(e.getKey().proto())).mapToLong(Map.Entry::getValue).sum();
    }

    /** Sturdy sheets: lava from the pool's tank at the spout, then two presses, with the Reliquaries on the tools. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 2400)
    public static void createAssemblySpoutAndPress(GameTestHelper h) {
        Item dust = item("powdered_obsidian"), sheet = item("sturdy_sheet");
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(dust, 2), new ItemStack(Items.CANDLE, 1));
        BlockPos tank = new BlockPos(4, 3, 10);
        h.setBlock(tank, block("fluid_tank"));
        h.setBlock(DEPLOYER.below(2), block("depot"));
        h.setBlock(DEPLOYER, block("spout"));
        pressStation(h);
        ContractData contract = ContractData.of(List.of(List.of(of(dust))), List.of(of(sheet)), List.of(new FluidStack(Fluids.LAVA, 500)), List.of());
        install(h, reliquaryOn(h, RADIO, DEPLOYER, Direction.UP), contractItem(contract));
        install(h, reliquaryOn(h, RADIO, PRESS, Direction.UP), contractItem(contract));
        h.runAfterDelay(5, () -> {
            int in = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(tank), Direction.UP).fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(in == 1000, "the tank took " + in);
        });
        request(h, font, PRESS, 2);
        nothingThrownOut(h);
        h.succeedWhen(() -> {
            h.assertTrue(pool(font, sheet) == 2 && font.jobs().isEmpty(), "sheets: " + pool(font, sheet) + ", unfinished " + halfMade(font) + ";" + refusal(font));
            h.assertTrue(pool(font, dust) == 0 && halfMade(font) == 0 && font.network().fluidAmount(new FluidStack(Fluids.LAVA, 1)) == 0, "something is left over");
        });
    }

    /** Four spouts to one press: the spouts work side by side, the sheets queue for the press, and no more are started than asked for. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 2400)
    public static void createAssemblyManySpoutsOnePress(GameTestHelper h) {
        Item dust = item("powdered_obsidian"), sheet = item("sturdy_sheet");
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(dust, 8), new ItemStack(Items.CANDLE, 2));
        BlockPos tank = new BlockPos(4, 3, 10);
        h.setBlock(tank, block("fluid_tank"));
        pressStation(h);
        ContractData contract = ContractData.of(List.of(List.of(of(dust))), List.of(of(sheet)), List.of(new FluidStack(Fluids.LAVA, 500)), List.of());
        List<BlockPos> spouts = List.of(new BlockPos(3, 5, 6), new BlockPos(5, 5, 6), new BlockPos(7, 5, 6), new BlockPos(9, 5, 6));
        for (BlockPos spout : spouts) {
            h.setBlock(spout.below(2), block("depot"));
            h.setBlock(spout, block("spout"));
            install(h, reliquaryOn(h, RADIO, spout, Direction.UP), contractItem(contract));
        }
        install(h, reliquaryOn(h, RADIO, PRESS, Direction.UP), contractItem(contract));
        h.runAfterDelay(5, () -> h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(tank), Direction.UP)
                .fill(new FluidStack(Fluids.LAVA, 4000), IFluidHandler.FluidAction.EXECUTE));
        request(h, font, PRESS, 6);
        nothingThrownOut(h);
        int[] most = {0};
        h.onEachTick(() -> {
            int busy = 0;
            for (BlockPos spout : spouts) {
                var depot = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(spout.below(2)), Direction.UP);
                busy += depot != null && !depot.getStackInSlot(0).isEmpty() ? 1 : 0;
            }
            most[0] = Math.max(most[0], busy);
            h.assertTrue(pool(font, dust) >= 2, "it started more than the six asked for");
        });
        h.succeedWhen(() -> {
            h.assertTrue(pool(font, sheet) == 6 && font.jobs().isEmpty(), "sheets: " + pool(font, sheet) + ", unfinished " + halfMade(font) + ";" + refusal(font));
            h.assertTrue(pool(font, dust) == 2 && halfMade(font) == 0 && font.network().fluidAmount(new FluidStack(Fluids.LAVA, 1)) == 1000, "something is left over");
            h.assertTrue(most[0] >= 3, "only " + most[0] + " spouts worked at once");
        });
    }

    /** One deployer for two parts, two loops, two at once: every part arrives when its step does, and none too many. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 3600)
    public static void createAssemblyLoops(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(Items.PAPER, 2), new ItemStack(Items.STICK, 5), new ItemStack(Items.FEATHER, 5), new ItemStack(Items.CANDLE, 1));
        deployerStation(h);
        pressStation(h);
        ContractData contract = twoLoops(h);
        h.assertTrue(contract.inputs().stream().map(alts -> alts.get(0).getCount()).toList().equals(List.of(1, 2, 2)), "the contract asks for " + contract.inputs());
        ContractData track = CreateCompat.assemblyTotals(h.getLevel(),
                contract(of(item("track")), of(Items.STONE_SLAB), of(Items.IRON_NUGGET), of(Items.IRON_NUGGET)));
        h.assertTrue(track.inputs().stream().map(alts -> alts.get(0).getCount()).toList().equals(List.of(1, 2)), "the track contract asks for " + track.inputs());
        install(h, reliquaryOn(h, RADIO, DEPLOYER, Direction.UP), contractItem(contract));
        install(h, reliquaryOn(h, RADIO, PRESS.below(2), Direction.SOUTH), contractItem(contract));
        request(h, font, DEPLOYER, 2);
        nothingThrownOut(h);
        h.succeedWhen(() -> {
            h.assertTrue(pool(font, Items.HEART_OF_THE_SEA) == 2 && font.jobs().isEmpty(),
                    "made " + pool(font, Items.HEART_OF_THE_SEA) + ", unfinished " + halfMade(font) + ";" + refusal(font));
            h.assertTrue(pool(font, Items.PAPER) == 0 && pool(font, Items.STICK) == 1 && pool(font, Items.FEATHER) == 1 && halfMade(font) == 0,
                    "left: sticks " + pool(font, Items.STICK) + ", feathers " + pool(font, Items.FEATHER) + ", unfinished " + halfMade(font));
        });
    }

    /** Cancelled part-way, the unfinished item comes back to storage, and the next job finishes it instead of starting another. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 3600)
    public static void createAssemblyCancelledAndResumed(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, new ItemStack(Items.PAPER, 2), new ItemStack(Items.STICK, 4), new ItemStack(Items.FEATHER, 4), new ItemStack(Items.CANDLE, 1));
        deployerStation(h);
        pressStation(h);
        ContractData contract = twoLoops(h);
        install(h, reliquaryOn(h, RADIO, DEPLOYER, Direction.UP), contractItem(contract));
        install(h, reliquaryOn(h, RADIO, PRESS, Direction.UP), contractItem(contract));
        request(h, font, DEPLOYER, 1);
        long[] cancelled = {0};
        boolean[] again = {false};
        h.onEachTick(() -> {
            if (cancelled[0] == 0 && !font.jobs().isEmpty() && pool(font, Items.PAPER) == 1) {
                font.cancelAllJobs();
                cancelled[0] = h.getTick();
            } else if (cancelled[0] > 0 && !again[0] && h.getTick() == cancelled[0] + 200) {
                h.assertTrue(halfMade(font) == 1 && pool(font, Items.PAPER) == 1, "in storage after cancelling: unfinished " + halfMade(font)
                        + ", paper " + pool(font, Items.PAPER));
                again[0] = true;
                menu(h, requester(h), RADIO).requestJob(requester(h), h.absolutePos(PRESS), 0, 1);
            }
        });
        nothingThrownOut(h);
        h.succeedWhen(() -> h.assertTrue(again[0] && pool(font, Items.HEART_OF_THE_SEA) == 1 && font.jobs().isEmpty() && halfMade(font) == 0
                && pool(font, Items.PAPER) == 1 && pool(font, Items.STICK) == 2 && pool(font, Items.FEATHER) == 2, "made " + pool(font, Items.HEART_OF_THE_SEA)
                        + ", unfinished " + halfMade(font) + ", paper " + pool(font, Items.PAPER) + ", sticks " + pool(font, Items.STICK) + ";" + refusal(font)));
    }

    /** With no press among the stations nothing is started, and the job says which step is missing; switched off, it's an ordinary contract. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 200)
    public static void createAssemblyNeedsEveryStation(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 5, of(Items.PAPER), new ItemStack(Items.STICK, 2), new ItemStack(Items.FEATHER, 2), new ItemStack(Items.CANDLE, 1));
        deployerStation(h);
        ContractData contract = twoLoops(h);
        install(h, reliquaryOn(h, RADIO, DEPLOYER, Direction.UP), contractItem(contract));
        request(h, font, DEPLOYER, 1);
        h.runAfterDelay(80, () -> {
            h.assertTrue(pool(font, Items.PAPER) == 1 && pool(font, Items.STICK) == 2 && pool(font, Items.FEATHER) == 2, "something was taken");
            h.assertTrue(font.jobs().get(0).status() == ContractJob.Status.MACHINE_BUSY && font.jobs().get(0).refusal() != null, "job:" + refusal(font));
            h.assertTrue(font.jobs().get(0).refusal().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents reason
                    && reason.getKey().equals("gui.tarbound.assembly.no_station"), "wrong reason:" + refusal(font));
            TarboundConfig.SERVER.createAssembly.set(false);
            boolean off;
            try {
                off = CreateCompat.isAssembly(h.getLevel(), contract);
            } finally {
                TarboundConfig.SERVER.createAssembly.set(true);
            }
            h.assertTrue(!off && CreateCompat.isAssembly(h.getLevel(), contract), "the switch does nothing");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------------------------------ recipes and tags

    /** A blaze burner through a millstone with a Reliquary on top: the empty burner and three souls or more. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 1200)
    public static void createMillsBlazeBurner(GameTestHelper h) {
        Item burner = item("blaze_burner"), empty = item("empty_blaze_burner");
        ScryingFontBlockEntity font = base(h, 5, of(burner), new ItemStack(Items.CANDLE, 1));
        BlockPos mill = new BlockPos(9, 4, 6);
        motor(h, mill.below(), Direction.UP, 256);
        h.setBlock(mill, block("millstone"));
        install(h, reliquaryOn(h, RADIO, mill, Direction.UP), contractItem(ContractData.of(List.of(List.of(of(burner))),
                List.of(new ItemStack(ModItems.WEAKENED_SOUL.get(), 3), of(empty)))));
        request(h, font, mill, 1);
        h.succeedWhen(() -> {
            long souls = pool(font, ModItems.WEAKENED_SOUL.get());
            h.assertTrue(souls >= 3 && souls <= 7 && pool(font, empty) == 1 && pool(font, burner) == 0,
                    "souls " + souls + ", empty burners " + pool(font, empty) + ";" + refusal(font));
        });
    }

    private static void crush(GameTestHelper h, ItemStack in, Item extra, int least, int most) {
        BlockPos left = new BlockPos(6, 4, 8), right = left.east(2), middle = left.east();
        BlockState wheel = block("crushing_wheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        h.setBlock(left, wheel);
        h.setBlock(right, wheel);
        motor(h, left.north(), Direction.SOUTH, 128);
        motor(h, right.north(), Direction.SOUTH, -128);
        boolean[] in1 = {false};
        h.succeedWhen(() -> {
            if (!in1[0]) {
                var wheels = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(middle), Direction.UP);
                h.assertTrue(wheels != null && h.getTick() > 10, "no crushing wheel controller");
                h.assertTrue(wheels.insertItem(0, in, false).isEmpty(), "the wheels didn't take " + in);
                in1[0] = true;
            }
            int souls = 0, others = 0;
            for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(middle)).inflate(4))) {
                souls += e.getItem().is(ModItems.WEAKENED_SOUL.get()) ? e.getItem().getCount() : 0;
                others += extra != null && e.getItem().is(extra) ? e.getItem().getCount() : 0;
            }
            h.assertTrue(souls >= least && souls <= most && (extra == null || others == 1), "souls " + souls + ", others " + others + "; loose:" + loose(h));
        });
    }

    /** A Reliquary right on a wheel feeds the gap; what falls out is swallowed by the tar below, and the job finishes. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 1200)
    public static void createWheelWorksItsGap(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 9, new ItemStack(Items.WHEAT, 4), new ItemStack(Items.CANDLE, 1));
        BlockPos left = new BlockPos(6, 4, 10), right = left.east(2), gap = left.east();
        BlockState wheel = block("crushing_wheel").defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Z);
        h.setBlock(left, wheel);
        h.setBlock(right, wheel);
        motor(h, left.north(), Direction.SOUTH, -128);
        motor(h, right.north(), Direction.SOUTH, 128);
        Item flour = item("wheat_flour");
        install(h, reliquaryOn(h, RADIO, left, Direction.UP), contractItem(contract(of(flour), of(Items.WHEAT))));
        request(h, font, left, 4);
        h.succeedWhen(() -> {
            BoundInventory bound = font.network().find(h.absolutePos(left));
            h.assertTrue(bound != null && bound.tanksAt().equals(h.absolutePos(gap)), "the wheel isn't bound to its gap");
            h.assertTrue(pool(font, flour) >= 4 && font.jobs().isEmpty(), "flour: " + pool(font, flour) + ", wheat " + pool(font, Items.WHEAT)
                    + "; loose:" + loose(h) + ";" + refusal(font));
        });
    }

    /** 64 soul sand through crushing wheels: about one soul each (three rolls of a third). */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 1200)
    public static void createCrushesSoulSand(GameTestHelper h) {
        crush(h, new ItemStack(Items.SOUL_SAND, 64), null, 25, 110);
    }

    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 1200)
    public static void createCrushesBlazeBurner(GameTestHelper h) {
        crush(h, of(item("blaze_burner")), item("empty_blaze_burner"), 3, 7);
    }

    /** Every Create block Tarbound's tags name exists and is really in the tag, and Create sees Weakened Blazes as capturable. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 20)
    public static void createTagsHitRealBlocks(GameTestHelper h) {
        int seen = 0;
        for (String name : List.of("never_pooled", "reliquary_ignores", "work_surface")) {
            TagKey<Block> tag = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("tarbound", name));
            var file = ModBlocks.class.getResourceAsStream("/data/tarbound/tags/block/" + name + ".json");
            h.assertTrue(file != null, "no tag file " + name);
            for (JsonElement e : JsonParser.parseReader(new InputStreamReader(file)).getAsJsonObject().getAsJsonArray("values")) {
                String id = e.isJsonObject() ? e.getAsJsonObject().get("id").getAsString() : e.getAsString();
                if (id.startsWith("create:")) {
                    h.assertTrue(BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(id)), name + " names " + id + ", which isn't a block");
                    h.assertTrue(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState().is(tag), id + " isn't in " + name);
                    seen++;
                }
            }
        }
        h.assertTrue(seen == 23, "Create blocks in the tags: " + seen);
        TagKey<EntityType<?>> capturable = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("create", "blaze_burner_capturable"));
        h.assertTrue(BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(ModEntities.WEAKENED_BLAZE.get()).is(capturable), "Weakened Blazes can't be caught in a burner");
        h.succeed();
    }

    /** A creative crate on the tar counts as plenty, gives, and is never put into. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 100)
    public static void createCreativeCrateOnlyGives(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 6);
        BlockPos crate = new BlockPos(6, 3, 10);
        h.setBlock(crate, block("creative_crate"));
        BlockEntityBehaviour.get(h.getLevel(), h.absolutePos(crate), FilteringBehaviour.TYPE).setFilter(of(Items.DIAMOND));
        h.runAfterDelay(5, () -> {
            TarNetwork net = font.network();
            BoundInventory bound = net.find(h.absolutePos(crate));
            h.assertTrue(bound != null && bound.bottomless() && bound.access() == PoolAccess.SCRY, "the crate isn't bound as an endless source");
            h.assertTrue(net.extract(of(Items.DIAMOND), 5).getCount() == 5, "it gave no diamonds");
            h.assertTrue(net.insert(new ItemStack(Items.DIRT, 64)).isEmpty() && container(h, STORE).countItem(Items.DIRT) == 64, "the dirt didn't go to the chest");
            h.succeed();
        });
    }

    /** An item vault of several blocks on the tar counts once. */
    @GameTest(templateNamespace = Tarbound.MODID, template = PLAYGROUND, timeoutTicks = 100)
    public static void createVaultCountsOnce(GameTestHelper h) {
        ScryingFontBlockEntity font = base(h, 8);
        for (int x = 6; x <= 8; x++) {
            h.setBlock(new BlockPos(x, 3, 10), block("item_vault").defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X));
        }
        h.runAfterDelay(40, () -> {
            for (int x = 6; x <= 8; x++) {
                h.assertTrue(h.getBlockEntity(new BlockPos(x, 3, 10)) != null, "no vault");
            }
            h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(new BlockPos(7, 3, 10)), Direction.UP).insertItem(0, new ItemStack(Items.DIAMOND, 7), false);
        });
        h.runAfterDelay(50, () -> {
            h.assertTrue(pool(font, Items.DIAMOND) == 7, "7 diamonds in the vault count as " + pool(font, Items.DIAMOND));
            h.succeed();
        });
    }
}
