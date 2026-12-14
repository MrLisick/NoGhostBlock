package com.noghostblock.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;

import java.util.ArrayDeque;
import java.util.Queue;

public class NoghostblockClient implements ClientModInitializer {
    private static final int REQUESTS_PER_TICK = 8;
    private static final Queue<BlockPos> pending = new ArrayDeque<>();
    private static ClientLevel level;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(NoghostblockClient::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommands.literal("ghost").executes(context -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player == null || mc.level == null || mc.getConnection() == null) return 0;
                if (level == mc.level && !pending.isEmpty()) {
                    context.getSource().sendFeedback(Component.literal("[NoGhostBlock] Запросы ещё отправляются."));
                    return 0;
                }
                level = mc.level;
                pending.clear();
                BlockPos center = mc.player.blockPosition();
                for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4,-4,-4), center.offset(4,4,4))) {
                    pending.add(pos.immutable());
                }
                context.getSource().sendFeedback(Component.literal("[NoGhostBlock] Начата отправка запросов обновления."));
                return 1;
            })));
    }

    private static void tick(Minecraft mc) {
        if (level != mc.level || mc.player == null || mc.getConnection() == null) {
            pending.clear();
            level = null;
            return;
        }
        // An abort packet would interrupt ongoing mining on the server.
        if (mc.gameMode == null || mc.gameMode.isDestroying()) return;
        for (int i = 0; i < REQUESTS_PER_TICK && !pending.isEmpty(); i++) {
            requestUpdate(pending.remove(), Direction.DOWN);
        }
    }

    public static void requestUpdate(BlockPos pos, Direction face) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.send(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, pos, face));
        }
    }
}
