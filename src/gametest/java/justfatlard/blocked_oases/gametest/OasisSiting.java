package justfatlard.blocked_oases.gametest;

import static justfatlard.blocked_oases.gametest.Stage.check;

import java.util.concurrent.atomic.AtomicInteger;
import justfatlard.pandorical.gametest.Pictures;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * Oases take to real desert: of the desert chunks round a generated world's desert, a fair share
 * would hold an oasis if the structure set picked them, and some of those, not all, keep a vault. A siting rule too strict for dunes passes every other test and leaves
 * a world with no oases in it.
 */
public final class OasisSiting implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Smoke.full()) return;
		try (TestSingleplayerContext world = Pictures.world(context, 20261220L)) {
			world.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos desert = Pictures.near(level, BlockPos.ZERO, "minecraft:desert");
				check(desert != null, "no desert in the test world to site oases in");
				AtomicInteger oases = new AtomicInteger();
				AtomicInteger vaults = new AtomicInteger();
				int chunks = Desert.scan(level, new ChunkPos(SectionPos.blockToSectionCoord(desert.getX()) - 16,
					SectionPos.blockToSectionCoord(desert.getZ()) - 16), 32, start -> {
					oases.incrementAndGet();
					if (Desert.layout(start).vault != null) vaults.incrementAndGet();
				});
				String seen = oases + " oases in " + chunks + " desert chunks, " + vaults + " with vaults";
				check(chunks >= 50, "too little desert to judge: " + seen);
				check(oases.get() * 5 >= chunks, "the desert takes an oasis in fewer than one chunk in five: " + seen);
				// A few dozen oases is too few to hold the share to the structure file's: only that it is a share.
				check(vaults.get() > 0 && vaults.get() < oases.get(), "every oasis or none keeps a vault: " + seen);
				justfatlard.blocked_oases.BlockedOases.LOGGER.info("Siting: {}", seen);
			});
		}
		context.waitTicks(10);
	}
}
