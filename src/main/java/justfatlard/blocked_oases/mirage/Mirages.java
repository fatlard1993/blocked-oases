package justfatlard.blocked_oases.mirage;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import justfatlard.blocked_oases.BlockedOases;
import justfatlard.blocked_oases.oasis.OasisLayout;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Now and then, somebody crossing the desert by day on an empty stomach sees an oasis ahead of them
 * that is not there. It waits out on the sand, well off, and fades as they come near it, or eat, or
 * after a while of not being reached.
 *
 * <p>Only the player it appears to sees it, and nothing in the world changes: see {@link Mirage}.
 */
public final class Mirages {

	private Mirages() {}

	/** Where mirages are seen. */
	public static final TagKey<Biome> SEEN_IN = TagKey.create(Registries.BIOME, BlockedOases.id("mirages_seen_in"));

	/** Hungry enough to see one: three drumsticks or fewer, where sprinting stops. */
	public static final int HUNGRY = 6;
	/** How often each player is looked at, and the chance each time they qualify: about three minutes' walk. */
	static final int EVERY = 40;
	static final float CHANCE = 1 / 90f;
	/** How long after one fades before that player can see another. */
	static final int REST = 20 * 60 * 8;
	/** How long one waits to be reached before it goes anyway. */
	static final int LASTS = 20 * 45;
	/** How far ahead one appears. */
	static final int NEAREST = 36;
	static final int FURTHEST = 52;
	/** Come within this far of its middle, across the ground, and it fades. */
	public static final double FADES_WITHIN = 18;

	private static final Map<UUID, Mirage> SHOWING = new HashMap<>();
	private static final Map<UUID, Long> RESTING_UNTIL = new HashMap<>();
	private static final RandomSource RANDOM = RandomSource.create();

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Mirages::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			SHOWING.remove(handler.player.getUUID());
			RESTING_UNTIL.remove(handler.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			SHOWING.clear();
			RESTING_UNTIL.clear();
		});
	}

	public static Mirage showing(ServerPlayer player) {
		return SHOWING.get(player.getUUID());
	}

	private static void tick(MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Mirage mirage = SHOWING.get(player.getUUID());
			if (mirage != null) {
				if (tick(player, mirage)) {
					SHOWING.remove(player.getUUID());
					RESTING_UNTIL.put(player.getUUID(), player.level().getGameTime() + REST);
				}
			} else if ((server.getTickCount() + player.getId()) % EVERY == 0 && rested(player) && wandering(player)
					&& RANDOM.nextFloat() < CHANCE) {
				show(player);
			}
		}
	}

	/** True once the mirage is gone. */
	private static boolean tick(ServerPlayer player, Mirage mirage) {
		if (player.level().dimension() != mirage.dimension || !player.isAlive()) {
			mirage.vanish(player);
			return true;
		}
		if (!mirage.fading()) {
			double dx = player.getX() - (mirage.center.getX() + 0.5);
			double dz = player.getZ() - (mirage.center.getZ() + 0.5);
			boolean reached = dx * dx + dz * dz < FADES_WITHIN * FADES_WITHIN;
			boolean fed = player.getFoodData().getFoodLevel() > HUNGRY + 2;
			boolean waited = player.level().getGameTime() - mirage.since > LASTS;
			if (reached || fed || waited) mirage.fade(player);
			else return false;
		}
		return mirage.fadeStep(player);
	}

	private static boolean rested(ServerPlayer player) {
		Long until = RESTING_UNTIL.get(player.getUUID());
		return until == null || player.level().getGameTime() >= until;
	}

	/** Out in the desert under a clear sky by day, on foot and hungry. */
	public static boolean wandering(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos at = player.blockPosition();
		return !player.isSpectator() && !player.isCreative() && player.isAlive()
			&& player.getFoodData().getFoodLevel() <= HUNGRY
			&& level.isBrightOutside() && !level.isRaining()
			&& level.hasChunkAt(at) && level.canSeeSky(at.above())
			&& level.getBiome(at).is(SEEN_IN);
	}

	/**
	 * Shows {@code player} a mirage somewhere ahead of them, if there is level sand there to show it
	 * on: a few tries along where they are looking, and none if all of them fail.
	 */
	public static Mirage show(ServerPlayer player) {
		ServerLevel level = player.level();
		for (int attempt = 0; attempt < 5; attempt++) {
			float yaw = player.getYRot() + (RANDOM.nextFloat() - 0.5f) * 50;
			int distance = Mth.nextInt(RANDOM, NEAREST, FURTHEST);
			int x = Mth.floor(player.getX() - Mth.sin(yaw * Mth.DEG_TO_RAD) * distance);
			int z = Mth.floor(player.getZ() + Mth.cos(yaw * Mth.DEG_TO_RAD) * distance);
			BlockPos center = site(level, x, z);
			if (center != null) return showAt(player, center);
		}
		return null;
	}

	/** Shows {@code player} a mirage centred on the ground at {@code center}, whatever the conditions. */
	public static Mirage showAt(ServerPlayer player, BlockPos center) {
		Mirage old = SHOWING.remove(player.getUUID());
		if (old != null) old.vanish(player);
		Mirage mirage = Mirage.of(player.level(), center, RANDOM.nextLong());
		mirage.show(player);
		SHOWING.put(player.getUUID(), mirage);
		return mirage;
	}

	/** The top of level, loaded sand in the desert at {@code (x, z)}, or null. */
	private static BlockPos site(ServerLevel level, int x, int z) {
		int reach = OasisLayout.REACH;
		for (int cx = (x - reach) >> 4; cx <= (x + reach) >> 4; cx++) {
			for (int cz = (z - reach) >> 4; cz <= (z + reach) >> 4; cz++) {
				if (!level.hasChunkAt(cx << 4, cz << 4)) return null;
			}
		}
		int s = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
		BlockPos center = new BlockPos(x, s, z);
		if (!level.getBlockState(center).is(BlockTags.SAND) || !level.getBiome(center).is(SEEN_IN)) return null;
		for (int i = 0; i < 8; i++) {
			double angle = i * Math.PI / 4;
			int sx = x + (int) Math.round(Math.cos(angle) * 6);
			int sz = z + (int) Math.round(Math.sin(angle) * 6);
			if (Math.abs(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz) - 1 - s) > 2) return null;
		}
		return center;
	}
}
