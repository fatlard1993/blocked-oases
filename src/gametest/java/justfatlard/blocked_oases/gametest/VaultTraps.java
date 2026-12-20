package justfatlard.blocked_oases.gametest;

import static justfatlard.blocked_oases.gametest.Stage.check;

import java.util.concurrent.atomic.AtomicReference;
import justfatlard.blocked_oases.oasis.Vault;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * A vault as the readme tells it: sealed, it sits quiet in full daylight; weight on one plate sets
 * off the charges under its walls and the belt of lava comes into the room; a shaft dug into it by
 * day sets it off the same way; the same shaft dug by night does nothing until the sun is up.
 */
public final class VaultTraps implements FabricClientGameTest {

	private static final long SEED = 20261220L;
	private static final String NOON = "time set noon";
	private static final String MIDNIGHT = "time set midnight";

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Stage.MOD_ID, session -> {
			AtomicReference<Vault> vault = new AtomicReference<>();
			AtomicReference<BlockPos> over = new AtomicReference<>();
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				session.player().addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 10, 4, false, false));
				Stage.run(server, "weather clear 12000");
				Stage.run(server, NOON);
				over.set(session.player().blockPosition().offset(24, 40, 0));
				Vault v = Stage.vault(level, over.get(), SEED);
				vault.set(v);
				built(level, v);
			});
			// Sealed, at noon: the detectors see nothing, and nothing moves.
			session.waitTicks(60);
			session.onServer(server -> check(Stage.primed(server.overworld(), vault.get()) == 0,
				"a sealed vault went off at noon with nobody in it"));

			// An item thrown onto a plate, as a careful player tests a floor.
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				BlockPos plate = vault.get().center.offset(2, Vault.FLOOR + 1, 0);
				check(level.getBlockState(plate).is(Blocks.BIRCH_PRESSURE_PLATE), "no plate at " + plate);
				ItemEntity stick = new ItemEntity(level, plate.getX() + 0.5, plate.getY() + 0.2, plate.getZ() + 0.5, new ItemStack(Items.STICK));
				stick.setDeltaMovement(0, 0, 0);
				level.addFreshEntity(stick);
			});
			session.waitTicks(10);
			session.onServer(server -> {
				int primed = Stage.primed(server.overworld(), vault.get());
				check(primed >= 8, "weight on a plate primed " + primed + " TNT, not the eight charges");
			});
			// The charges at 80 ticks, the columns over them within 30 more each, then the lava's own pace.
			session.waitTicks(320);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				Vault v = vault.get();
				// The blast takes the floor too, so the lava pools where the floor was as much as on it.
				BoundingBox under = new BoundingBox(v.center.getX() - Vault.ROOM, v.center.getY() - 1, v.center.getZ() - Vault.ROOM,
					v.center.getX() + Vault.ROOM, v.center.getY() + Vault.CEILING - 1, v.center.getZ() + Vault.ROOM);
				int lava = Stage.count(level, under, s -> s.is(Blocks.LAVA));
				check(lava > 20, "the room has " + lava + " lava in it after its walls went, not a flood: "
					+ Stage.count(level, v.box(), s -> s.is(Blocks.TNT)) + " TNT blocks and "
					+ Stage.primed(level, v) + " primed left, "
					+ Stage.count(level, v.box(), s -> s.is(Blocks.LAVA)) + " lava in the vault, "
					+ Stage.count(level, v.box(), BlockState::isAir) + " air in the vault, "
					+ Stage.count(level, v.box(), s -> s.is(Blocks.REDSTONE_WIRE)) + " wire; by ring, lava/air: " + rings(level, v));
			});

			// The shaft by day: the corners go.
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				Stage.run(server, NOON);
				Vault v = Stage.vault(level, over.get(), SEED);
				vault.set(v);
				Stage.shaft(level, v, over.get().getY());
			});
			session.waitTicks(60);
			session.onServer(server -> {
				int primed = Stage.primed(server.overworld(), vault.get());
				check(primed >= 8, "daylight into the room primed " + primed + " TNT, not the eight charges");
			});
			session.waitTicks(120);

			// The shaft by night: quiet, until morning.
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				Stage.run(server, MIDNIGHT);
				Vault v = Stage.vault(level, over.get(), SEED);
				vault.set(v);
				Stage.shaft(level, v, over.get().getY());
			});
			session.waitTicks(60);
			session.onServer(server -> {
				ServerLevel level = server.overworld();
				Vault v = vault.get();
				StringBuilder seen = new StringBuilder();
				for (int[] c : new int[][] {{4, 4}, {-4, 4}, {4, -4}, {-4, -4}}) {
					BlockPos at = v.center.offset(c[0], Vault.FLOOR, c[1]);
					seen.append(' ').append(level.getBlockState(at).getValueOrElse(net.minecraft.world.level.block.DaylightDetectorBlock.POWER, -1))
						.append('/').append(level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at));
				}
				check(Stage.primed(level, v) == 0, "a vault opened at midnight went off in the dark: dark outside "
					+ level.isDarkOutside() + ", sky darkened by " + level.getSkyDarken() + ", detectors power/sky light" + seen
					+ ", pressed plates " + Stage.count(level, v.room(), st -> st.getValueOrElse(net.minecraft.world.level.block.PressurePlateBlock.POWERED, false))
					+ ", in the vault " + level.getEntities((net.minecraft.world.entity.Entity) null, net.minecraft.world.phys.AABB.of(v.box()).inflate(3), e -> true)
						.stream().map(e -> (e instanceof ItemEntity item ? item.getItem().toString() : e.getType().toShortString())
							+ "@" + e.blockPosition().subtract(v.center).toShortString() + " age " + e.tickCount).toList());
			});
			session.onServer(server -> Stage.run(server, NOON));
			session.waitTicks(60);
			session.onServer(server -> {
				int primed = Stage.primed(server.overworld(), vault.get());
				check(primed >= 8, "the sun coming up on an open vault primed " + primed + " TNT, not the eight charges");
			});
			session.waitTicks(120);
			session.onServer(server -> Stage.clear(server.overworld(), vault.get().box().inflatedBy(12)));
		});
	}

	/** Lava and air counted ring by ring out from the chest, for a failure to say where they went. */
	private static String rings(ServerLevel level, Vault v) {
		StringBuilder out = new StringBuilder();
		for (int r = 0; r <= Vault.SHELL + 2; r++) {
			int lava = 0, air = 0;
			for (int dx = -r; dx <= r; dx++) {
				for (int dz = -r; dz <= r; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					for (int dy = Vault.BOTTOM - 3; dy <= Vault.TOP + 3; dy++) {
						BlockState st = level.getBlockState(v.center.offset(dx, dy, dz));
						if (st.is(Blocks.LAVA)) lava++;
						else if (st.isAir()) air++;
					}
				}
			}
			out.append(" r").append(r).append('=').append(lava).append('/').append(air);
		}
		out.append(" slice dx 0..10 at dz 0 (top row dy 10):");
		for (int dy = Vault.TOP + 3; dy >= Vault.BOTTOM - 6; dy--) {
			out.append(" |");
			for (int dx = 0; dx <= Vault.SHELL + 2; dx++) {
				BlockState st = level.getBlockState(v.center.offset(dx, dy, 0));
				out.append(st.isAir() ? '.' : st.is(Blocks.LAVA) ? 'L' : st.is(Blocks.TERRACOTTA) ? 'T' : st.is(Blocks.TNT) ? '!' : '#');
			}
		}
		out.append(" center ").append(v.center.toShortString()).append(" chest ").append(level.getBlockState(v.chest()));
		return out.toString();
	}

	/** Everything the readme says is in a vault, where it says. */
	private static void built(ServerLevel level, Vault vault) {
		check(level.getBlockEntity(vault.chest()) instanceof ChestBlockEntity chest && chest.getLootTable() != null,
			"no chest with loot at the middle of the vault");
		// Loot Ender gives each player their own copy of a single chest carrying an unrolled table, and
		// leaves a double chest to vanilla.
		check(level.getBlockState(vault.chest()).getValue(net.minecraft.world.level.block.ChestBlock.TYPE)
			== net.minecraft.world.level.block.state.properties.ChestType.SINGLE, "the vault's chest is not a single chest");
		int plates = Stage.count(level, vault.room(), s -> s.is(Blocks.BIRCH_PRESSURE_PLATE));
		check(plates == 76, "the floor has " + plates + " plates, not every tile but the chest and the corners");
		int detectors = Stage.count(level, vault.box(), s -> s.is(Blocks.DAYLIGHT_DETECTOR));
		check(detectors == 4, detectors + " daylight detectors, not one in each corner");
		int tnt = Stage.count(level, vault.box(), s -> s.is(Blocks.TNT));
		check(tnt == 8 * 4, tnt + " TNT, not a charge and a column of three at each of eight places");
		int wire = Stage.count(level, vault.box(), s -> s.is(Blocks.REDSTONE_WIRE));
		check(wire == 13 * 13, wire + " redstone under the floor, not a sheet out under the wall's back");
		int lava = Stage.count(level, vault.box(), (BlockState s) -> s.is(Blocks.LAVA));
		check(lava == 6 * 56, lava + " lava in the belt, not a ring six deep");
		check(Stage.count(level, vault.room(), s -> s.is(Blocks.LAVA)) == 0, "lava inside a sealed room");
	}
}
