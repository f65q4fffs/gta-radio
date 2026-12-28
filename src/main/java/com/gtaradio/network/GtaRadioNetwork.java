package com.gtaradio.network;

import com.gtaradio.GtaRadioMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.Consumer;

/**
 * Optional NeoForge 1.21.1 networking registration and server-to-client dispatch helpers.
 * Contains ZERO client-side imports for safe dedicated server loading.
 */
public final class GtaRadioNetwork {
    private static final String PROTOCOL_VERSION = "1";

    private static volatile Consumer<ServerRadioSyncPayload> clientSyncHandler;

    private GtaRadioNetwork() {
    }

    /**
     * Registers the client-side callback invoked on the main thread when a sync payload arrives.
     * Should only be called from client initialization code.
     */
    public static void setClientSyncHandler(Consumer<ServerRadioSyncPayload> handler) {
        clientSyncHandler = handler;
    }

    /**
     * Registers optional play-to-client payloads so vanilla/unmodded peers remain compatible.
     */
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(PROTOCOL_VERSION).optional().playToClient(
                ServerRadioSyncPayload.TYPE,
                ServerRadioSyncPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    Consumer<ServerRadioSyncPayload> handler = clientSyncHandler;
                    if (handler != null) {
                        handler.accept(payload);
                    }
                })
        );
    }

    /**
     * Sends the server radio sync payload to a single player if they support the optional channel.
     */
    public static void sendToPlayer(ServerPlayer player, ServerRadioSyncPayload payload) {
        if (player == null || payload == null || player.connection == null) {
            return;
        }
        try {
            if (player.connection.hasChannel(ServerRadioSyncPayload.TYPE)) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        } catch (RuntimeException e) {
            GtaRadioMod.LOGGER.debug("Failed to send server radio sync payload to {}: {}",
                    player.getGameProfile().getName(), e.getMessage());
        }
    }

    /**
     * Broadcasts the server radio sync payload to all currently connected players that support it.
     */
    public static void sendToAllPlayers(MinecraftServer server, ServerRadioSyncPayload payload) {
        if (server == null || payload == null || server.getPlayerList() == null) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendToPlayer(player, payload);
        }
    }
}
