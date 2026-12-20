package justfatlard.blocked_oases.gametest;

import static justfatlard.blocked_oases.gametest.Stage.check;

import java.util.concurrent.atomic.AtomicReference;
import justfatlard.blocked_oases.oasis.OasisLayout;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;

/**
 * Oases as worldgen lays them: water that stays in its pond, palms that keep their leaves, cane that
 * stands, and two to four suspicious sand round them, each with something in it.
 */
public final class OasisGround implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Stage.MOD_ID, session -> {
			AtomicReference<OasisLayout[]> laid = new AtomicReference<>();
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos here = session.player().blockPosition().offset(0, 50, 0);
				OasisLayout[] layouts = new OasisLayout[3];
				for (int i = 0; i < layouts.length; i++) layouts[i] = Stage.oasis(level, here.offset((i - 1) * 30, 0, 0), 7700L + i * 131L);
				laid.set(layouts);
			});
			// Long enough for water to run and leaves and cane to have been asked whether they stay.
			session.waitTicks(100);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				for (OasisLayout layout : laid.get()) look(level, layout);
			});
			session.onServer(server -> {
				for (OasisLayout layout : laid.get()) Stage.clear(server.overworld(), layout.box().inflatedBy(4));
			});
		});
	}

	private static void look(ServerLevel level, OasisLayout layout) {
		String what = "the oasis at " + layout.origin.toShortString();
		int s = layout.origin.getY();
		int water = 0;
		for (int x = layout.origin.getX() - OasisLayout.REACH - 3; x <= layout.origin.getX() + OasisLayout.REACH + 3; x++) {
			for (int z = layout.origin.getZ() - OasisLayout.REACH - 3; z <= layout.origin.getZ() + OasisLayout.REACH + 3; z++) {
				boolean wet = layout.ground(x, z).wet();
				for (int y = s - 1; y <= s + 1; y++) {
					boolean isWater = level.getFluidState(new BlockPos(x, y, z)).is(net.minecraft.tags.FluidTags.WATER);
					if (isWater && wet) water++;
					check(!isWater || (wet && y <= s), what + " has water out of its pond at " + x + " " + y + " " + z);
				}
			}
		}
		check(water > 20, what + " has only " + water + " water in its pond");
		check(layout.suspicious.size() >= 2 && layout.suspicious.size() <= 4, what + " has " + layout.suspicious.size() + " suspicious sand");
		for (BlockPos at : layout.suspicious) {
			check(level.getBlockState(at).is(Blocks.SUSPICIOUS_SAND), what + " lost its suspicious sand at " + at.toShortString());
			check(level.getBlockEntity(at) instanceof BrushableBlockEntity sand
				&& sand.saveWithoutMetadata(level.registryAccess()).contains("LootTable"),
				what + "'s suspicious sand at " + at.toShortString() + " has nothing in it");
		}
		check(layout.palms.size() >= 1, what + " has no palms");
		int leaves = 0;
		int cane = 0;
		for (BlockPos pos : BlockPos.betweenClosed(layout.box().minX(), s, layout.box().minZ(), layout.box().maxX(), layout.box().maxY(), layout.box().maxZ())) {
			var state = level.getBlockState(pos);
			if (state.is(Blocks.JUNGLE_LEAVES)) {
				leaves++;
				check(state.getValue(LeavesBlock.PERSISTENT), what + " has leaves that will fall at " + pos.toShortString());
			}
			if (state.is(Blocks.SUGAR_CANE)) cane++;
		}
		check(leaves >= 20 * layout.palms.size(), what + " has " + leaves + " leaves on " + layout.palms.size() + " palms");
		long planted = layout.features().values().stream().filter(st -> st.is(Blocks.SUGAR_CANE)).count();
		check(cane == planted, what + " planted " + planted + " cane and " + cane + " still stand");
	}
}
