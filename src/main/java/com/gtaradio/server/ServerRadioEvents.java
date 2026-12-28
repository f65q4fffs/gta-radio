package com.gtaradio.server;

import com.gtaradio.network.GtaRadioNetwork;
import com.gtaradio.network.ServerRadioSyncPayload;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import java.util.List;
import java.util.Locale;

/**
 * Server-side lifecycle hooks and {@code /gtaradioserver} operator command.
 * Contains ZERO client-side imports for safe dedicated server loading.
 */
public final class ServerRadioEvents {
    private static final List<String> UI_LAYOUTS = List.of(
            ServerRadioConfig.LAYOUT_GTAV_WHEEL,
            ServerRadioConfig.LAYOUT_GTAVI_CAROUSEL
    );
    private static final List<String> UI_STYLES = List.of(
            ServerRadioConfig.STYLE_GTA,
            ServerRadioConfig.STYLE_MINECRAFT
    );

    private ServerRadioEvents() {
    }

    public static void onServerStarting(ServerStartingEvent event) {
        ServerRadioConfig.load();
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && ServerRadioConfig.get().enabled) {
            GtaRadioNetwork.sendToPlayer(player, ServerRadioConfig.toPayload());
        }
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("gtaradioserver")
                        .requires(source -> source.hasPermission(2))
                        .executes(ServerRadioEvents::cmdStatus)
                        .then(Commands.literal("status").executes(ServerRadioEvents::cmdStatus))
                        .then(Commands.literal("enable").executes(ctx -> cmdSetEnabled(ctx, true)))
                        .then(Commands.literal("disable").executes(ctx -> cmdSetEnabled(ctx, false)))
                        .then(Commands.literal("reload").executes(ServerRadioEvents::cmdReload))
                        .then(Commands.literal("sync").executes(ServerRadioEvents::cmdSync))
                        .then(Commands.literal("name")
                                .then(Commands.argument("serverName", StringArgumentType.greedyString())
                                        .executes(ServerRadioEvents::cmdName)))
                        .then(Commands.literal("ui")
                                .then(Commands.argument("layout", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(UI_LAYOUTS, builder))
                                        .executes(ctx -> cmdUi(ctx, false))
                                        .then(Commands.argument("style", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(UI_STYLES, builder))
                                                .executes(ctx -> cmdUi(ctx, true)))))
                        .then(Commands.literal("override")
                                .then(Commands.argument("allow", BoolArgumentType.bool())
                                        .executes(ServerRadioEvents::cmdOverride)))
                        .then(Commands.literal("add")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .then(Commands.argument("url", StringArgumentType.string())
                                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                                        .executes(ServerRadioEvents::cmdAdd)))))
                        .then(Commands.literal("addlogo")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(stationIds(), builder))
                                        .then(Commands.argument("logoUrl", StringArgumentType.greedyString())
                                                .executes(ServerRadioEvents::cmdAddLogo))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(stationIds(), builder))
                                        .executes(ServerRadioEvents::cmdRemove)))
                        .then(Commands.literal("list").executes(ServerRadioEvents::cmdList))
        );
    }

    private static int cmdStatus(CommandContext<CommandSourceStack> ctx) {
        ServerRadioSyncPayload payload = ServerRadioConfig.toPayload();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] enabled=" + payload.enabled()
                        + ", name=\"" + payload.serverName() + "\""
                        + ", ui=" + payload.uiLayout() + "/" + payload.uiStyle()
                        + ", allowPlayerOverride=" + payload.allowPlayerOverride()
                        + ", stations=" + payload.stations().size()
                        + ", config=" + ServerRadioConfig.getConfigPath()
        ), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdSetEnabled(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        ServerRadioConfig.setEnabled(enabled);
        broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] Server mode " + (enabled ? "ENABLED" : "DISABLED") + " and synced."
        ), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdReload(CommandContext<CommandSourceStack> ctx) {
        ServerRadioConfig.load();
        broadcast(ctx.getSource().getServer());
        ServerRadioSyncPayload payload = ServerRadioConfig.toPayload();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] Reloaded (" + payload.stations().size() + " stations, enabled=" + payload.enabled() + ") and synced."
        ), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdSync(CommandContext<CommandSourceStack> ctx) {
        broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] Synced configuration to all connected players."
        ), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdName(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "serverName").trim();
        if (name.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("[GTA Radio Server] Server name cannot be empty."));
            return 0;
        }
        ServerRadioConfig.setServerName(name);
        broadcast(ctx.getSource().getServer());
        String saved = ServerRadioConfig.toPayload().serverName();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] Server name set to \"" + saved + "\" and synced."
        ), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdUi(CommandContext<CommandSourceStack> ctx, boolean hasStyle) {
        String rawLayout = StringArgumentType.getString(ctx, "layout");
        String layout = ServerRadioConfig.parseLayout(rawLayout);
        if (layout == null) {
            ctx.getSource().sendFailure(Component.literal(
                    "[GTA Radio Server] Invalid layout '" + rawLayout + "'. Valid: gtav_wheel, gtavi_carousel"
            ));
            return 0;
        }

        String style = null;
        if (hasStyle) {
            String rawStyle = StringArgumentType.getString(ctx, "style");
            style = ServerRadioConfig.parseStyle(rawStyle);
            if (style == null) {
                ctx.getSource().sendFailure(Component.literal(
                        "[GTA Radio Server] Invalid style '" + rawStyle + "'. Valid: gta, minecraft"
                ));
                return 0;
            }
        }

        ServerRadioConfig.setUi(layout, style);
        broadcast(ctx.getSource().getServer());
        ServerRadioSyncPayload payload = ServerRadioConfig.toPayload();
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] UI set to " + payload.uiLayout() + " / " + payload.uiStyle() + " and synced."
        ), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdOverride(CommandContext<CommandSourceStack> ctx) {
        boolean allow = BoolArgumentType.getBool(ctx, "allow");
        ServerRadioConfig.setAllowPlayerOverride(allow);
        broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] allowPlayerOverride set to " + allow + " and synced."
        ), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdAdd(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id").trim();
        String url = StringArgumentType.getString(ctx, "url").trim();
        String name = StringArgumentType.getString(ctx, "name").trim();

        String lowerId = id.toLowerCase(Locale.ROOT);
        if (id.isEmpty() || "off".equals(lowerId) || "self_radio".equals(lowerId)) {
            ctx.getSource().sendFailure(Component.literal(
                    "[GTA Radio Server] Invalid or reserved station id '" + id + "'."
            ));
            return 0;
        }
        if (!ServerRadioConfig.isValidHttpUrl(url)) {
            ctx.getSource().sendFailure(Component.literal(
                    "[GTA Radio Server] Invalid URL. Must start with http:// or https://."
            ));
            return 0;
        }
        if (name.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("[GTA Radio Server] Station name cannot be empty."));
            return 0;
        }

        if (!ServerRadioConfig.upsertStation(id, url, name)) {
            ctx.getSource().sendFailure(Component.literal(
                    "[GTA Radio Server] Station limit reached (" + ServerRadioSyncPayload.MAX_STATIONS + ")."
            ));
            return 0;
        }
        broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] Saved station '" + id + "' (" + name + ") and synced."
        ), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdAddLogo(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id").trim();
        String logoUrl = StringArgumentType.getString(ctx, "logoUrl").trim();

        if (!ServerRadioConfig.isValidHttpUrl(logoUrl)) {
            ctx.getSource().sendFailure(Component.literal(
                    "[GTA Radio Server] Invalid logo URL. Must start with http:// or https://."
            ));
            return 0;
        }
        if (!ServerRadioConfig.setStationLogo(id, logoUrl)) {
            ctx.getSource().sendFailure(Component.literal(
                    "[GTA Radio Server] Station '" + id + "' not found."
            ));
            return 0;
        }
        broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] Updated logo for station '" + id + "' and synced."
        ), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdRemove(CommandContext<CommandSourceStack> ctx) {
        String id = StringArgumentType.getString(ctx, "id").trim();
        if (!ServerRadioConfig.removeStation(id)) {
            ctx.getSource().sendFailure(Component.literal(
                    "[GTA Radio Server] Station '" + id + "' not found."
            ));
            return 0;
        }
        broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "[GTA Radio Server] Removed station '" + id + "' and synced."
        ), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int cmdList(CommandContext<CommandSourceStack> ctx) {
        List<ServerRadioConfig.ServerStationDef> stations = ServerRadioConfig.snapshotStations();
        if (stations.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "[GTA Radio Server] No stations configured."
            ), false);
            return Command.SINGLE_SUCCESS;
        }
        StringBuilder sb = new StringBuilder("[GTA Radio Server] Stations (")
                .append(stations.size())
                .append("):");
        for (int i = 0; i < stations.size(); i++) {
            ServerRadioConfig.ServerStationDef st = stations.get(i);
            sb.append("\n ").append(i + 1).append(". ")
                    .append(st.id).append(" - ").append(st.name)
                    .append(" [").append(st.streamUrl).append("]")
                    .append(st.logoUrl.isEmpty() ? "" : " (logo)");
        }
        ctx.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
        return Command.SINGLE_SUCCESS;
    }

    private static List<String> stationIds() {
        return ServerRadioConfig.snapshotStations().stream()
                .map(st -> st.id)
                .toList();
    }

    private static void broadcast(MinecraftServer server) {
        GtaRadioNetwork.sendToAllPlayers(server, ServerRadioConfig.toPayload());
    }
}
