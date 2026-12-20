package justfatlard.blocked_oases.gametest;

import static justfatlard.blocked_oases.gametest.Stage.check;

import java.util.concurrent.atomic.AtomicReference;
import justfatlard.blocked_oases.mirage.Mirage;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A mirage is seen by its player's client and nowhere else: the water it shows is not in the world,
 * and walking up to it, the player's client is given the sand back.
 */
public final class Mirages implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Stage.MOD_ID, session -> {
			AtomicReference<BlockPos> middle = new AtomicReference<>();
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				ServerPlayer player = session.player();
				player.setGameMode(GameType.SURVIVAL);
				player.getFoodData().setFoodLevel(4);
				BlockPos floor = player.blockPosition().offset(0, 30, 0);
				Stage.fill(level, floor.getX() - 8, floor.getY() - 1, floor.getZ() - 8, floor.getX() + 60, floor.getY() - 1, floor.getZ() + 8, Blocks.SANDSTONE.defaultBlockState());
				Stage.fill(level, floor.getX() - 8, floor.getY(), floor.getZ() - 8, floor.getX() + 60, floor.getY(), floor.getZ() + 8, Blocks.SAND.defaultBlockState());
				Stage.fill(level, floor.getX() - 8, floor.getY() + 1, floor.getZ() - 8, floor.getX() + 60, floor.getY() + 12, floor.getZ() + 8, Blocks.AIR.defaultBlockState());
				player.teleportTo(level, floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, java.util.Set.of(), -90, 0, true);
				middle.set(floor.offset(44, 0, 0));
			});
			// The ground laid above goes to the client at the end of its tick, and would cover the mirage.
			session.waitTicks(5);
			session.onServer(server -> {
				Mirage mirage = justfatlard.blocked_oases.mirage.Mirages.showAt(session.player(), middle.get());
				check(mirage != null, "no mirage was shown");
			});
			session.waitTicks(5);
			BlockPos pond = middle.get();
			BlockState seen = context.computeOnClient(client -> client.level.getBlockState(pond));
			check(seen.is(Blocks.WATER), "the client sees " + seen + " at the mirage's middle, not water");
			session.onServer(server -> check(server.overworld().getBlockState(pond).is(Blocks.SAND),
				"the mirage's water is in the world, not only in one client"));

			session.onServer(server -> {
				ServerPlayer player = session.player();
				player.teleportTo(server.overworld(), pond.getX() - 10 + 0.5, pond.getY() + 1, pond.getZ() + 0.5, java.util.Set.of(), -90, 0, true);
			});
			session.waitTicks(40);
			BlockState after = context.computeOnClient(client -> client.level.getBlockState(pond));
			check(after.is(Blocks.SAND), "the client still sees " + after + " where the mirage was, after walking up to it");
			session.onServer(server -> check(justfatlard.blocked_oases.mirage.Mirages.showing(session.player()) == null,
				"the mirage is still held for the player after it faded"));
		});
	}
}
