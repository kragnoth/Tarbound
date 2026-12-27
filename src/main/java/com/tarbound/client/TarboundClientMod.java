package com.tarbound.client;

import com.tarbound.Tarbound;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Client entry point. */
@Mod(value = Tarbound.MODID, dist = Dist.CLIENT)
public final class TarboundClientMod {
    public TarboundClientMod(ModContainer container) {
        TarboundClient.init(container.getEventBus());
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
