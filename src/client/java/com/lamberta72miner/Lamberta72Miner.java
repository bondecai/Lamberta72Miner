package com.lamberta72miner;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Lamberta72Miner implements ModInitializer {
    public static final String MOD_ID = "lamberta72miner";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Lamberta72Miner - Ready to mine aesthetically!");
    }
}
