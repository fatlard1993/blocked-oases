package justfatlard.blocked_oases.gametest;

import justfatlard.blocked_oases.mirage.Mirages;
import justfatlard.blocked_oases.oasis.OasisLayout;
import justfatlard.blocked_oases.oasis.Vault;
import justfatlard.pandorical.gametest.Pictures;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * The pictures for the readme: an oasis where the overworld's own generator sites one, its vault
 * opened from above by night to show the plates, the chest, the detectors and the lava waiting
 * behind the walls, and a mirage on open sand.
 */
public final class Showcase implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		if (!Pictures.wanted()) return;
		try (TestSingleplayerContext world = Pictures.world(context, 20261220L)) {
			TestServerContext server = world.getServer();
			TestServerConnection connection = world.getConnection();
			connection.waitForChunksRender();
			Pictures.stage(context, server, Pictures.AFTERNOON);

			// Two places the generator would site an oasis: one built, and one left as open sand for the
			// mirage, which wants level ground as an oasis does.
			OasisLayout[] sites = server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				BlockPos desert = Pictures.near(level, BlockPos.ZERO, "minecraft:desert");
				if (desert == null) throw new AssertionError("no desert in the picture world");
				java.util.List<net.minecraft.world.level.levelgen.structure.StructureStart> starts = Desert.sited(level, desert);
				var built = starts.stream().filter(start -> {
					OasisLayout layout = Desert.layout(start);
					return layout.vault != null && layout.palms.size() >= 3;
				}).findFirst().orElseThrow(() -> new AssertionError("no oasis with a vault and three palms near " + desert.toShortString()));
				OasisLayout open = starts.stream().map(Desert::layout)
					.filter(layout -> layout.origin.distSqr(Desert.layout(built).origin) > 64 * 64).findFirst()
					.orElseThrow(() -> new AssertionError("no second oasis site for the mirage near " + desert.toShortString()));
				return new OasisLayout[] {Desert.place(level, built), open};
			});
			OasisLayout oasis = sites[0];
			Vec3 pond = Vec3.atBottomCenterOf(oasis.origin).add(0, 1, 0);
			Vec3 from = server.computeOnServer(s -> Pictures.vantage(s.overworld(), pond, 20, 9, 30));
			if (from == null) throw new AssertionError("nowhere to see the oasis at " + oasis.origin.toShortString() + " from");
			Pictures.look(server, from, pond);
			Pictures.settle(context, connection);
			Pictures.shoot(context, connection, "oasis");

			// The vault, its roof taken off by night so the detectors stay quiet, seen with night vision.
			Vault vault = oasis.vault;
			server.runCommand("time set midnight");
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				int surface = oasis.vaultSurface + 3;
				for (BlockPos pos : BlockPos.betweenClosed(vault.center.offset(-Vault.SHELL, Vault.CEILING, -Vault.SHELL),
						new BlockPos(vault.center.getX() + Vault.SHELL, surface, vault.center.getZ() + Vault.SHELL))) {
					int r = Math.max(Math.abs(pos.getX() - vault.center.getX()), Math.abs(pos.getZ() - vault.center.getZ()));
					// The room's ceiling, and the cap over the walls and the belt; the shell's top stays as a rim.
					if (pos.getY() == vault.center.getY() + Vault.CEILING && r >= Vault.WALL) continue;
					level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16);
				}
				connection.getServerPlayer().addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 60 * 5, 0, false, false));
			});
			Vec3 room = Vec3.atBottomCenterOf(vault.chest());
			Pictures.look(server, room.add(-6, 13, 9), room);
			Pictures.settle(context, connection);
			Pictures.shoot(context, connection, "vault");

			// A mirage over open sand, seen by the camera's own player.
			server.runCommand("time set " + Pictures.AFTERNOON);
			BlockPos spot = sites[1].origin;
			Vec3 eye = server.computeOnServer(s -> {
				ServerLevel level = s.overworld();
				level.getChunk(spot);
				Vec3 at = Vec3.atBottomCenterOf(Pictures.ground(level, spot.getX(), spot.getZ())).add(0, 1, 0);
				Vec3 view = Pictures.vantage(level, at, 42, 3, 0);
				if (view == null) throw new AssertionError("nowhere to see the mirage at " + spot.toShortString() + " from");
				return view;
			});
			Pictures.look(server, eye, Vec3.atBottomCenterOf(spot).add(0, 1, 0));
			Pictures.settle(context, connection);
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				// Hungry, or it fades as soon as it is seen.
				connection.getServerPlayer().getFoodData().setFoodLevel(Mirages.HUNGRY);
				Mirages.showAt(connection.getServerPlayer(), Pictures.ground(level, spot.getX(), spot.getZ()).below());
			});
			context.waitTicks(10);
			Pictures.shoot(context, connection, "mirage");
		}
	}
}
