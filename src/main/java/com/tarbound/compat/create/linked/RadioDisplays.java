package com.tarbound.compat.create.linked;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.source.SingleLineDisplaySource;
import com.simibubi.create.content.redstone.displayLink.source.ValueListDisplaySource;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.tarbound.Tarbound;
import com.tarbound.block.ScryingFontBlockEntity;
import com.tarbound.compat.create.CreateCompat;
import com.tarbound.contract.ContractJob;
import com.tarbound.network.ItemKey;
import com.tarbound.registry.ModBlockEntities;
import com.tarbound.spirit.Spirit;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import com.simibubi.create.foundation.lib.data.IntAttached;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What a Display Link on a radio can show: what's in storage, the running jobs, or the Spirit left. */
final class RadioDisplays {
    private static final DeferredRegister<DisplaySource> SOURCES = DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, Tarbound.MODID);
    static final DeferredHolder<DisplaySource, Storage> STORAGE = SOURCES.register("radio_storage", Storage::new);
    static final DeferredHolder<DisplaySource, Jobs> JOBS = SOURCES.register("radio_jobs", Jobs::new);
    static final DeferredHolder<DisplaySource, SpiritLeft> SPIRIT = SOURCES.register("radio_spirit", SpiritLeft::new);

    private RadioDisplays() {}

    static void register(IEventBus modBus) {
        SOURCES.register(modBus);
        modBus.addListener(FMLCommonSetupEvent.class, event -> event.enqueueWork(() -> {
            for (DeferredHolder<DisplaySource, ?> source : List.of(STORAGE, JOBS, SPIRIT)) {
                DisplaySource.BY_BLOCK_ENTITY.add(ModBlockEntities.SCRYING_FONT.get(), source.get());
            }
        }));
    }

    @Nullable
    private static ScryingFontBlockEntity radio(DisplayLinkContext context) {
        return CreateCompat.displaysOn() && context.getSourceBlockEntity() instanceof ScryingFontBlockEntity font ? font : null;
    }

    static final class Storage extends ValueListDisplaySource {
        @Override
        protected Stream<IntAttached<MutableComponent>> provideEntries(DisplayLinkContext context, int maxRows) {
            ScryingFontBlockEntity font = radio(context);
            return font == null ? Stream.empty() : font.network().countContents().entrySet().stream()
                    .sorted(Map.Entry.<ItemKey, Long>comparingByValue().reversed())
                    .limit(maxRows)
                    .map(e -> IntAttached.with((int) Math.min(e.getValue(), Integer.MAX_VALUE), e.getKey().proto().getHoverName().copy()));
        }

        @Override
        protected boolean valueFirst() {
            return true;
        }
    }

    static final class Jobs extends DisplaySource {
        @Override
        public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
            ScryingFontBlockEntity font = radio(context);
            if (font == null) {
                return EMPTY;
            }
            if (font.jobs().isEmpty()) {
                return List.of(Component.translatable("gui.tarbound.display.no_jobs"));
            }
            return font.jobs().stream().limit(stats.maxRows()).map(Jobs::line).toList();
        }

        private static MutableComponent line(ContractJob job) {
            Component what = job.contract().tracksFluid() ? job.contract().trackedFluid().getHoverName() : job.contract().primaryOutput().getHoverName();
            return Component.translatable("gui.tarbound.display.job", job.received(), job.expected(), what);
        }
    }

    static final class SpiritLeft extends SingleLineDisplaySource {
        @Override
        protected MutableComponent provideLine(DisplayLinkContext context, DisplayTargetStats stats) {
            ScryingFontBlockEntity font = radio(context);
            return font == null ? EMPTY_LINE : Component.literal(font.spirit() + "/" + Spirit.capacity());
        }

        @Override
        protected boolean allowsLabeling(DisplayLinkContext context) {
            return true;
        }
    }
}
