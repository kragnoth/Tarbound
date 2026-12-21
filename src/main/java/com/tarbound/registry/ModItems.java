package com.tarbound.registry;

import com.tarbound.Tarbound;
import com.tarbound.item.ReliquaryItem;
import com.tarbound.item.SpiritContractItem;
import com.tarbound.item.TarAntennaItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Tarbound.MODID);

    public static final DeferredItem<BucketItem> TAR_BUCKET = ITEMS.registerItem("tar_bucket", p -> new BucketItem(ModFluids.TAR.get(),
            p.craftRemainder(Items.BUCKET).stacksTo(1)));

    public static final DeferredItem<BlockItem> SCRYING_FONT = ITEMS.registerSimpleBlockItem("scrying_font", ModBlocks.SCRYING_FONT);

    public static final DeferredItem<ReliquaryItem> RELIQUARY = ITEMS.registerItem("reliquary", p -> new ReliquaryItem(ModBlocks.RELIQUARY.get(), p.useBlockDescriptionPrefix()));

    public static final DeferredItem<TarAntennaItem> TAR_ANTENNA = ITEMS.registerItem("tar_antenna", p -> new TarAntennaItem(ModBlocks.TAR_ANTENNA.get(), p.useBlockDescriptionPrefix()));

    /** Rendered animal fat; pigs and cows drop it. Candle wax, like honeycomb. */
    public static final DeferredItem<Item> TALLOW = ITEMS.registerSimpleItem("tallow");

    /** Vegan candle wax, mixed from seeds in a heated Create mixer. */
    public static final DeferredItem<Item> PLANT_WAX = ITEMS.registerSimpleItem("plant_wax");

    public static final DeferredItem<com.tarbound.item.SpiritBoardItem> SPIRIT_BOARD = ITEMS.registerItem("spirit_board", p -> new com.tarbound.item.SpiritBoardItem(p.stacksTo(1)));

    public static final DeferredItem<Item> BLANK_CONTRACT = ITEMS.registerSimpleItem("blank_contract");

    public static final DeferredItem<SpiritContractItem> SPIRIT_CONTRACT = ITEMS.registerItem("spirit_contract", p -> new SpiritContractItem(p.stacksTo(1)));

    public static final DeferredItem<BlockItem> SCRIBING_LECTERN = ITEMS.registerSimpleBlockItem("scribing_lectern", ModBlocks.SCRIBING_LECTERN);

    /** A scrap of soul, burned out of blazes or ground from soul sand. Makes tar, and the radio eats it. */
    public static final DeferredItem<Item> WEAKENED_SOUL = ITEMS.registerSimpleItem("weakened_soul");

    public static final DeferredItem<net.minecraft.world.item.SpawnEggItem> WEAKENED_BLAZE_SPAWN_EGG = ITEMS.registerItem(
            "weakened_blaze_spawn_egg", p -> new net.minecraft.world.item.SpawnEggItem(p.spawnEgg(ModEntities.WEAKENED_BLAZE.get())));

    public static final DeferredItem<BucketItem> ESSENCE_BUCKET = ITEMS.registerItem("essence_of_the_void_bucket", p -> new BucketItem(ModFluids.ESSENCE.get(),
            p.craftRemainder(Items.BUCKET).stacksTo(1)));

    public static final DeferredItem<com.tarbound.item.TarConduitItem> TAR_SOAKED_LOG = ITEMS.registerItem("tar_soaked_log", p -> new com.tarbound.item.TarConduitItem(ModBlocks.TAR_SOAKED_LOG.get(), p.useBlockDescriptionPrefix()));
    public static final DeferredItem<com.tarbound.item.TarConduitItem> TAR_SOAKED_PLANKS = ITEMS.registerItem("tar_soaked_planks", p -> new com.tarbound.item.TarConduitItem(ModBlocks.TAR_SOAKED_PLANKS.get(), p.useBlockDescriptionPrefix()));

    public static final DeferredItem<com.tarbound.item.OssuaryItem> OSSUARY = ITEMS.registerItem("ossuary", p -> new com.tarbound.item.OssuaryItem(ModBlocks.OSSUARY.get(), p.useBlockDescriptionPrefix()));

    public static final DeferredItem<com.tarbound.item.ShadeItem> SHADE = ITEMS.registerItem("shade", p -> new com.tarbound.item.ShadeItem(ModBlocks.SHADE.get(), p.useBlockDescriptionPrefix()));

    public static final DeferredItem<com.tarbound.item.TransientAntennaItem> TRANSIENT_ANTENNA = ITEMS.registerItem("transient_antenna", p -> new com.tarbound.item.TransientAntennaItem(ModBlocks.TRANSIENT_ANTENNA.get(), p.useBlockDescriptionPrefix()));

    public static final DeferredItem<com.tarbound.item.PitchCaskItem> PITCH_CASK = ITEMS.registerItem("pitch_cask", p -> new com.tarbound.item.PitchCaskItem(ModBlocks.PITCH_CASK.get(), p.useBlockDescriptionPrefix().stacksTo(16)));

    /** A mob head with a candle burning on it: fed to a Shade, it raises its rank by one. */
    public static final DeferredItem<net.minecraft.world.item.StandingAndWallBlockItem> VOTIVE_SKULL = ITEMS.registerItem("votive_skull", p -> new net.minecraft.world.item.StandingAndWallBlockItem(ModBlocks.VOTIVE_SKULL.get(), ModBlocks.VOTIVE_WALL_SKULL.get(),
                    net.minecraft.core.Direction.DOWN, p.stacksTo(16)));

    public static final DeferredItem<BlockItem> VOTIVE_RACK = ITEMS.registerItem("votive_rack", p -> new BlockItem(ModBlocks.VOTIVE_RACK.get(), p.useBlockDescriptionPrefix()) {
        @Override
        public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            lines.accept(net.minecraft.network.chat.Component.translatable("item.tarbound.votive_rack.tip")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    });

    public static final DeferredItem<BlockItem> WEEPING_SEEP = ITEMS.registerItem("weeping_seep", p -> new BlockItem(ModBlocks.WEEPING_SEEP.get(),
            p.useBlockDescriptionPrefix()) {
        @Override
        public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            lines.accept(net.minecraft.network.chat.Component.translatable("item.tarbound.weeping_seep.tip")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    });

    public static final DeferredItem<BlockItem> BOTTOMLESS_SEEP = ITEMS.registerItem("bottomless_seep", p -> new BlockItem(ModBlocks.BOTTOMLESS_SEEP.get(),
            p.useBlockDescriptionPrefix().rarity(net.minecraft.world.item.Rarity.EPIC)) {
        @Override
        public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> lines, net.minecraft.world.item.TooltipFlag flag) {
            lines.accept(net.minecraft.network.chat.Component.translatable("item.tarbound.bottomless_seep.tip")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    });

    public static final DeferredItem<com.tarbound.item.StewardItem> STEWARD = ITEMS.registerItem("steward", p -> new com.tarbound.item.StewardItem(p.stacksTo(1).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    private ModItems() {}
}
