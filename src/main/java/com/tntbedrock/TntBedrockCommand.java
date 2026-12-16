package com.tntbedrock;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

public final class TntBedrockCommand {
    public static void register(ClientModInitializer mod) {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            dispatcher.register(ClientCommands.literal("tb")
                    .executes(ctx -> {
                        builder(ctx.getSource());
                        return 1;
                    })
                    .then(ClientCommands.literal("build").executes(ctx -> {
                        builder(ctx.getSource());
                        return 1;
                    }))
                    .then(ClientCommands.literal("panel").executes(ctx -> {
                        TntBedrockClient.openScreen();
                        return 1;
                    }))
                    .then(ClientCommands.literal("place").executes(ctx -> {
                        TntBedrockClient.toggleAutoPlace();
                        return 1;
                    })));
        });
    }

    private static void builder(FabricClientCommandSource source) {
        AutoBuilder.start(source.getClient());
    }
}
