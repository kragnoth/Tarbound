package com.tarbound.compat.ponder;

import com.tarbound.Tarbound;
import com.tarbound.registry.ModItems;
import net.createmod.ponder.api.client.registration.PonderPlugin;
import net.createmod.ponder.api.client.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.client.registration.PonderTagRegistrationHelper;
import net.minecraft.resources.Identifier;

/**
 * Ponder (optional, client): hold the ponder key over Tarbound items to watch how they work. Ships with
 * Create 6, or as the standalone Ponder library. Only loaded when Ponder is installed.
 */
public class TarboundPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return Tarbound.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<Identifier> helper) {
        Identifier font = ModItems.SCRYING_FONT.getId();
        Identifier bucket = ModItems.TAR_BUCKET.getId();
        Identifier antenna = ModItems.TAR_ANTENNA.getId();
        Identifier reliquary = ModItems.RELIQUARY.getId();
        Identifier lectern = ModItems.SCRIBING_LECTERN.getId();
        Identifier blank = ModItems.BLANK_CONTRACT.getId();
        Identifier contract = ModItems.SPIRIT_CONTRACT.getId();
        Identifier board = ModItems.SPIRIT_BOARD.getId();

        // Registration order is the order an item's scenes play in. The radio walks the whole story.
        helper.forComponents(font, bucket).addStoryBoard("tar_pool", TarboundScenes::tarPool);
        helper.forComponents(font).addStoryBoard("feeding_spirits", TarboundScenes::feedingSpirits);
        helper.forComponents(antenna, font).addStoryBoard("tar_antenna", TarboundScenes::antennas);
        helper.forComponents(antenna, font).addStoryBoard("antenna_range", TarboundScenes::antennaRange);
        helper.forComponents(antenna).addStoryBoard("antenna_modes", TarboundScenes::antennaModes);
        helper.forComponents(reliquary, font).addStoryBoard("reliquary", TarboundScenes::reliquary);
        helper.forComponents(lectern, blank, contract, reliquary, font).addStoryBoard("contracts", TarboundScenes::contracts);
        helper.forComponents(reliquary, contract).addStoryBoard("crafting_station", TarboundScenes::craftingStation);
        helper.forComponents(lectern, contract).addStoryBoard("standing_contracts", TarboundScenes::standingContracts);
        helper.forComponents(board, font).addStoryBoard("spirit_board", TarboundScenes::spiritBoard);
    }

    /** One "Tarbound" category in the ponder index, holding every item with a scene. */
    @Override
    public void registerTags(PonderTagRegistrationHelper<Identifier> helper) {
        Identifier tag = Tarbound.id("tarbound");
        helper.registerTag(tag)
                .addToIndex()
                // a texture, not .item(): ItemStacks cannot be made before data components are bound (26.1)
                .icon(tag)
                .title("Tarbound")
                .description("Tar pools, haunted radios and machine spirits")
                .register();
        helper.addToTag(tag)
                .add(ModItems.SCRYING_FONT.getId())
                .add(ModItems.TAR_BUCKET.getId())
                .add(ModItems.TAR_ANTENNA.getId())
                .add(ModItems.RELIQUARY.getId())
                .add(ModItems.SCRIBING_LECTERN.getId())
                .add(ModItems.BLANK_CONTRACT.getId())
                .add(ModItems.SPIRIT_CONTRACT.getId())
                .add(ModItems.SPIRIT_BOARD.getId());
    }
}
