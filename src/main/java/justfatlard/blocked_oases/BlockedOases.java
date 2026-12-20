package justfatlard.blocked_oases;

import justfatlard.blocked_oases.mirage.Mirages;
import justfatlard.blocked_oases.oasis.Oases;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Oases in the desert: a pond under palms with something buried in the sand round it, and now and
 * then a vault under it that does not want to be opened. And for whoever crosses the desert hungry,
 * now and then one that is not there at all.
 */
public class BlockedOases implements ModInitializer {

	public static final String MOD_ID = "blocked-oases-justfatlard";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		Oases.register();
		Mirages.register();
	}
}
