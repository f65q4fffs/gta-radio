package com.gtaradio;

import com.gtaradio.network.GtaRadioNetwork;
import com.gtaradio.server.ServerRadioEvents;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Common mod entrypoint. Kept strictly free of client-only imports so dedicated servers
 * can safely load the JAR without triggering RuntimeDistCleaner crashes.
 */
@Mod(GtaRadioMod.MOD_ID)
public class GtaRadioMod {
    public static final String MOD_ID = "gtaradio";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GtaRadioMod(IEventBus modEventBus) {
        // Client initialization lives in com.gtaradio.client.GtaRadioClient (@Mod dist = Dist.CLIENT).
        modEventBus.addListener(GtaRadioNetwork::onRegisterPayloads);
        NeoForge.EVENT_BUS.addListener(ServerRadioEvents::onServerStarting);
        NeoForge.EVENT_BUS.addListener(ServerRadioEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(ServerRadioEvents::onRegisterCommands);
    }
}
