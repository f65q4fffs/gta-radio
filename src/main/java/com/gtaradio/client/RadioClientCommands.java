package com.gtaradio.client;

import com.gtaradio.audio.RadioAudioEngine;
import com.gtaradio.client.ui.RadioHudOverlay;
import com.gtaradio.core.RadioManager;
import com.gtaradio.model.RadioPack;
import com.gtaradio.model.RadioStation;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Client-side commands: /radio and /gtaradio.
 */
public final class RadioClientCommands {
    private RadioClientCommands() {
    }

    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(buildRoot("radio"));
        dispatcher.register(buildRoot("gtaradio"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildRoot(String literal) {
        return Commands.literal(literal)
                .executes(ctx -> {
                    GtaRadioClient.scheduleOpenConfig();
                    return 1;
                })
                .then(Commands.literal("config").executes(ctx -> {
                    GtaRadioClient.scheduleOpenConfig();
                    return 1;
                }))
                .then(Commands.literal("off").executes(ctx -> {
                    RadioManager.get().turnOff();
                    ctx.getSource().sendSuccess(() -> Component.translatable("gtaradio.cmd.turned_off"), false);
                    return 1;
                }))
                .then(Commands.literal("next").executes(ctx -> {
                    RadioManager.get().cycleStation(1);
                    sendStatus(ctx.getSource());
                    return 1;
                }))
                .then(Commands.literal("prev").executes(ctx -> {
                    RadioManager.get().cycleStation(-1);
                    sendStatus(ctx.getSource());
                    return 1;
                }))
                .then(Commands.literal("mute").executes(ctx -> {
                    RadioManager.get().toggleMute();
                    boolean muted = RadioManager.get().getAudioEngine().isMuted();
                    ctx.getSource().sendSuccess(
                            () -> Component.translatable(muted ? "gtaradio.cmd.muted" : "gtaradio.cmd.unmuted"),
                            false
                    );
                    return 1;
                }))
                .then(Commands.literal("volume")
                        .then(Commands.argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(ctx -> {
                                    int pct = IntegerArgumentType.getInteger(ctx, "percent");
                                    RadioManager.get().setVolume(pct / 100.0f);
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("gtaradio.cmd.volume_set", pct),
                                            false
                                    );
                                    return 1;
                                })))
                .then(Commands.literal("game")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> {
                                    for (RadioPack p : RadioManager.get().getPacks()) {
                                        builder.suggest(p.displayName());
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "name");
                                    if (RadioManager.get().switchPack(name)) {
                                        ctx.getSource().sendSuccess(
                                                () -> Component.translatable("gtaradio.cmd.game_set", RadioManager.get().getActivePack().displayName()),
                                                false
                                        );
                                        return 1;
                                    }
                                    ctx.getSource().sendFailure(Component.translatable("gtaradio.cmd.game_not_found", name));
                                    return 0;
                                })))
                .then(Commands.literal("style")
                        .then(Commands.literal("gta").executes(ctx -> setStyle(ctx.getSource(), RadioConfig.UI_STYLE_GTA)))
                        .then(Commands.literal("minecraft").executes(ctx -> setStyle(ctx.getSource(), RadioConfig.UI_STYLE_MINECRAFT))))
                .then(Commands.literal("hud")
                        .then(Commands.literal("toast").executes(ctx -> setHud(ctx.getSource(), RadioConfig.HUD_MODE_TOAST)))
                        .then(Commands.literal("always").executes(ctx -> setHud(ctx.getSource(), RadioConfig.HUD_MODE_ALWAYS)))
                        .then(Commands.literal("off").executes(ctx -> setHud(ctx.getSource(), RadioConfig.HUD_MODE_OFF))))
                .then(Commands.literal("reload").executes(ctx -> {
                    int count = RadioManager.get().fullReload(true);
                    ctx.getSource().sendSuccess(() -> Component.translatable("gtaradio.hud.reloaded", count), false);
                    return 1;
                }))
                .then(Commands.literal("status").executes(ctx -> {
                    sendStatus(ctx.getSource());
                    return 1;
                }))
                .then(Commands.literal("nowplaying").executes(ctx -> {
                    sendStatus(ctx.getSource());
                    return 1;
                }));
    }

    private static int setStyle(CommandSourceStack source, String style) {
        RadioConfig.getSettings().uiStyle = style;
        RadioConfig.saveSettings();
        source.sendSuccess(
                () -> Component.translatable("gtaradio.cmd.style_set", Component.translatable("gtaradio.config.ui_style." + style)),
                false
        );
        return 1;
    }

    private static int setHud(CommandSourceStack source, String mode) {
        RadioConfig.getSettings().hudMode = mode;
        RadioConfig.saveSettings();
        RadioManager.get().triggerBanner();
        source.sendSuccess(
                () -> Component.translatable("gtaradio.cmd.hud_set", Component.translatable("gtaradio.config.hud_mode." + mode)),
                false
        );
        return 1;
    }

    private static void sendStatus(CommandSourceStack source) {
        RadioManager mgr = RadioManager.get();
        RadioPack pack = mgr.getActivePack();
        RadioStation st = mgr.getActiveStation();
        RadioAudioEngine engine = mgr.getAudioEngine();
        String game = pack != null ? pack.displayName() : "-";
        String stName = st != null ? st.name() : "-";
        if (st != null && st.type() == RadioStation.StationType.OFF) {
            stName = Component.translatable("gtaradio.station.off").getString();
        } else if (st != null && st.type() == RadioStation.StationType.SELF_RADIO) {
            stName = Component.translatable("gtaradio.station.self_radio").getString();
        }
        String track = engine.getCurrentTitle().isBlank() ? engine.getStatus().name() : engine.getCurrentTitle();
        int pct = Math.round(engine.getEffectiveVolume() * 100.0f);
        final String fGame = game;
        final String fSt = stName;
        source.sendSuccess(() -> Component.translatable("gtaradio.cmd.status", fGame, fSt, track, pct), false);
    }
}
