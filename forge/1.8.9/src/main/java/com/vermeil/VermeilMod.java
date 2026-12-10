package com.vermeil;

import com.vermeil.client.VermeilCape;
import com.vermeil.client.VermeilSettingsHook;
import com.vermeil.client.qol.VermeilQolHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Entrypoint for the Vermeil companion mod on Minecraft 1.8.9 (Forge).
 */
@Mod(
	modid = VermeilMod.MOD_ID,
	name = "Vermeil",
	version = VermeilMod.VERSION,
	clientSideOnly = true,
	acceptableRemoteVersions = "*"
)
public class VermeilMod {
	public static final String MOD_ID = "vermeil";
	public static final String VERSION = "0.3.0";
	public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

	@Mod.EventHandler
	public void init(final FMLInitializationEvent event) {
		MinecraftForge.EVENT_BUS.register(VermeilCape.INSTANCE);
		MinecraftForge.EVENT_BUS.register(VermeilSettingsHook.INSTANCE);
		MinecraftForge.EVENT_BUS.register(VermeilQolHandler.INSTANCE);
		LOGGER.info("Vermeil companion mod v{} initialized.", VERSION);
	}
}
