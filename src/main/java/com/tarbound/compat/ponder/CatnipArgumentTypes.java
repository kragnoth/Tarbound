package com.tarbound.compat.ponder;

import com.mojang.brigadier.arguments.ArgumentType;
import java.util.function.Supplier;

import net.createmod.catnip.impl.command.argument.ConfigIdArgument;
import net.createmod.catnip.impl.command.argument.ConfigPathArgument;
import net.createmod.catnip.impl.command.argument.ModIdArgument;
import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Catnip 1.0.52+mc26.1.2 (Ponder's library) uses three command argument types it never registers, so with Ponder installed
 * nobody can join a world ("Unrecognized argument type ... ModIdArgument"). Register them, unless Catnip or another mod
 * with the same workaround (creating-minamalism, Slagworks) already has: listen with the lowest priority. Only touched
 * when Catnip is installed. Remove once Catnip registers them.
 */
public final class CatnipArgumentTypes {
    private CatnipArgumentTypes() {}

    public static void register(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.COMMAND_ARGUMENT_TYPE)) {
            add(event, "mod_id", ModIdArgument.class, ModIdArgument::modId);
            add(event, "config_id", ConfigIdArgument.class, ConfigIdArgument::configId);
            add(event, "config_path", ConfigPathArgument.class, ConfigPathArgument::path);
        }
    }

    private static <A extends ArgumentType<?>> void add(RegisterEvent event, String name, Class<A> type, Supplier<A> make) {
        Identifier id = Identifier.fromNamespaceAndPath("catnip", name);
        if (!event.getRegistry().containsKey(id) && !ArgumentTypeInfos.isClassRecognized(type)) {
            event.register(Registries.COMMAND_ARGUMENT_TYPE, id,
                    () -> ArgumentTypeInfos.registerByClass(type, SingletonArgumentInfo.contextFree(make)));
        }
    }
}
