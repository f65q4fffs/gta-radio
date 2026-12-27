package com.gtaradio;

import com.gtaradio.client.GtaRadioClient;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(GtaRadioMod.MOD_ID)
public class GtaRadioMod {
    public static final String MOD_ID = "gtaradio";
    public static final Logger LOGGER = LogUtils.getLogger();

    public GtaRadioMod(IEventBus modEventBus) {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            GtaRadioClient.init(modEventBus);
        }
    }
}
