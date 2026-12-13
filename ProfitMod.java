package com.example.profitpop;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class ProfitMod implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) ProfitTracker.onMessage(message.getString());
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) ->
                ProfitTracker.onMessage(message.getString()));

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("profitpop", "popup"), ProfitAnimation::extract);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommands.literal("profit")
                        // /profit test            -> preview a 1.25M profit
                        // /profit test 5000000    -> preview any amount
                        .then(ClientCommands.literal("test")
                                .executes(ctx -> {
                                    ProfitAnimation.trigger(1_250_000, "Test Item");
                                    return 1;
                                })
                                .then(ClientCommands.argument("amount", DoubleArgumentType.doubleArg(1))
                                        .executes(ctx -> {
                                            ProfitAnimation.trigger(DoubleArgumentType.getDouble(ctx, "amount"), "Test Item");
                                            return 1;
                                        })))
                        .then(ClientCommands.literal("debug").executes(ctx -> {
                            ProfitTracker.debug = !ProfitTracker.debug;
                            ctx.getSource().sendFeedback(Component.literal(
                                    "ProfitPop debug: " + (ProfitTracker.debug ? "ON" : "OFF")));
                            return 1;
                        }))
                        .then(ClientCommands.literal("reset").executes(ctx -> {
                            ProfitTracker.reset();
                            ctx.getSource().sendFeedback(Component.literal("ProfitPop: tracked purchases cleared."));
                            return 1;
                        }))));
    }
}
