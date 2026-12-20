package justfatlard.blocked_oases.oasis;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * One oasis, worked out whole from where it is and its seed: the pond and the ground round it, the
 * palms and plants, the suspicious sand, and the vault if it has one. Nothing here touches a world, so
 * worldgen and a mirage draw the same oasis from it.
 *
 * <p>{@link #origin} is the middle of the pond at the height of the ground it is cut into: the pond's
 * water lies in that layer, the shore's grass is that layer, and everything growing stands on it.
 */
public final class OasisLayout {

	/** An oasis with no vault under it. */
	public static final int NO_VAULT = Integer.MIN_VALUE;
	/** How far past the water's edge the ground is levelled. */
	static final double LEVELLED = 4.5;
	/** How far past the water's edge the shore's grass reaches. */
	static final double SHORE = 2.2;
	/** How far in from the water's edge the pond is two deep. */
	static final double DEEP = 1.6;
	/** No part of the oasis's ground is further than this from its middle. */
	public static final int REACH = 11;
	/** From the ground over the vault down to its wiring layer. */
	public static final int VAULT_DEPTH = 13;
	/** How far from the pond's middle the vault's middle is: clear of the pond by its own reach. */
	static final int VAULT_DISTANCE = 15;
	/** Below the ground, how deep air is filled to hold the levelled ground up. */
	static final int FILL = 4;
	/** Clear of anything above the levelled ground, up to this far. */
	static final int CLEAR = 8;

	public enum Ground { DEEP, POND, SHORE, LEVEL, NONE;
		public boolean wet() {
			return this == DEEP || this == POND;
		}
	}

	public final BlockPos origin;
	public final long seed;
	public final int vaultSurface;
	/** Null for an oasis with nothing under it. */
	public final Vault vault;
	public final List<BlockPos> suspicious = new ArrayList<>();
	public final List<BlockPos> palms = new ArrayList<>();

	private final double base;
	private final double wobble2, phase2, wobble3, phase3;
	/** Everything standing on the ground, and the suspicious sand in it, in the order it is placed. */
	private final Map<BlockPos, BlockState> features = new LinkedHashMap<>();

	public OasisLayout(BlockPos origin, long seed, int vaultSurface) {
		this.origin = origin.immutable();
		this.seed = seed;
		this.vaultSurface = vaultSurface;
		RandomSource random = RandomSource.create(seed);
		base = 3.2 + random.nextDouble() * 1.4;
		wobble2 = 0.4 + random.nextDouble() * 0.5;
		phase2 = random.nextDouble() * Mth.TWO_PI;
		wobble3 = random.nextDouble() * 0.5;
		phase3 = random.nextDouble() * Mth.TWO_PI;
		this.vault = vaultSurface == NO_VAULT ? null
			: new Vault(vaultCenter(origin, seed).atY(vaultSurface - VAULT_DEPTH), Direction.Plane.HORIZONTAL.getRandomDirection(random));
		plants();
		sand(random);
		palms(random);
		if (vault != null) marker(random);
	}

	/** Where the vault of the oasis at {@code origin} with this seed would be, at the oasis's own height. */
	public static BlockPos vaultCenter(BlockPos origin, long seed) {
		double angle = RandomSource.create(seed ^ 0x0A515L).nextDouble() * Mth.TWO_PI;
		return origin.offset((int) Math.round(Math.cos(angle) * VAULT_DISTANCE), 0, (int) Math.round(Math.sin(angle) * VAULT_DISTANCE));
	}

	/** How far out the water reaches in the direction of {@code (dx, dz)}. */
	double edge(double dx, double dz) {
		double angle = Math.atan2(dz, dx);
		return base + wobble2 * Math.sin(2 * angle + phase2) + wobble3 * Math.sin(3 * angle + phase3);
	}

	public Ground ground(int x, int z) {
		int dx = x - origin.getX();
		int dz = z - origin.getZ();
		if (Math.abs(dx) > REACH || Math.abs(dz) > REACH) return Ground.NONE;
		double d = Math.sqrt(dx * dx + dz * dz);
		double edge = edge(dx, dz);
		if (d < edge - DEEP) return Ground.DEEP;
		if (d < edge) return Ground.POND;
		if (d < edge + SHORE) return Ground.SHORE;
		if (d < edge + LEVELLED) return Ground.LEVEL;
		return Ground.NONE;
	}

	/**
	 * The oasis's own block in column {@code (x, z)} at {@code y}: the water, the bed, the grass, or air
	 * cleared over the levelled ground. Null where the oasis leaves the ground as it is, which below the
	 * surface is everywhere but the pond's bed and the shore's dirt: air there is filled by the piece,
	 * which knows what is there.
	 */
	public BlockState ground(int x, int y, int z) {
		Ground g = ground(x, z);
		if (g == Ground.NONE) return null;
		int s = origin.getY();
		if (y > s + CLEAR || y < s - FILL) return null;
		if (y > s) return Blocks.AIR.defaultBlockState();
		if (y == s) return switch (g) {
			case DEEP, POND -> Blocks.WATER.defaultBlockState();
			case SHORE -> roll(x, y, z, 1) < 0.12 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
			default -> Blocks.SAND.defaultBlockState();
		};
		if (y == s - 1) return switch (g) {
			case DEEP -> Blocks.WATER.defaultBlockState();
			case POND -> bed(x, y, z);
			case SHORE -> Blocks.DIRT.defaultBlockState();
			default -> null;
		};
		if (y == s - 2 && g == Ground.DEEP) return bed(x, y, z);
		return null;
	}

	private BlockState bed(int x, int y, int z) {
		double r = roll(x, y, z, 2);
		if (r < 0.35) return Blocks.CLAY.defaultBlockState();
		if (r < 0.5) return Blocks.GRAVEL.defaultBlockState();
		return Blocks.SAND.defaultBlockState();
	}

	public Map<BlockPos, BlockState> features() {
		return Collections.unmodifiableMap(features);
	}

	/** Lily pads on the water, cane along its edge, grass on the shore and a dead bush now and then beyond. */
	private void plants() {
		int s = origin.getY();
		for (int x = origin.getX() - REACH; x <= origin.getX() + REACH; x++) {
			for (int z = origin.getZ() - REACH; z <= origin.getZ() + REACH; z++) {
				Ground g = ground(x, z);
				BlockPos above = new BlockPos(x, s + 1, z);
				switch (g) {
					case DEEP, POND -> {
						if (roll(x, s, z, 3) < 0.07) features.put(above, Blocks.LILY_PAD.defaultBlockState());
					}
					case SHORE -> {
						double r = roll(x, s, z, 4);
						if (byWater(x, z) && r < 0.4) {
							int height = 1 + (int) (roll(x, s, z, 5) * 3);
							for (int i = 0; i < height; i++) features.put(above.above(i), Blocks.SUGAR_CANE.defaultBlockState().setValue(SugarCaneBlock.AGE, 0));
						} else if (r < 0.3) {
							features.put(above, Blocks.SHORT_GRASS.defaultBlockState());
						} else if (r < 0.5 && !byWater(x, z)) {
							features.put(above, Blocks.FERN.defaultBlockState());
						}
					}
					case LEVEL -> {
						if (roll(x, s, z, 6) < 0.025) features.put(above, Blocks.DEAD_BUSH.defaultBlockState());
					}
					default -> {}
				}
			}
		}
	}

	private boolean byWater(int x, int z) {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			if (ground(x + d.getStepX(), z + d.getStepZ()).wet()) return true;
		}
		return false;
	}

	/** Two to four suspicious sand in the levelled ring, none within three of another. */
	private void sand(RandomSource random) {
		List<BlockPos> ring = new ArrayList<>();
		int s = origin.getY();
		for (int x = origin.getX() - REACH; x <= origin.getX() + REACH; x++) {
			for (int z = origin.getZ() - REACH; z <= origin.getZ() + REACH; z++) {
				if (ground(x, z) == Ground.LEVEL) ring.add(new BlockPos(x, s, z));
			}
		}
		Collections.shuffle(ring, new java.util.Random(random.nextLong()));
		int wanted = 2 + random.nextInt(3);
		for (BlockPos at : ring) {
			if (suspicious.size() >= wanted) break;
			if (suspicious.stream().anyMatch(p -> p.distManhattan(at) < 4)) continue;
			suspicious.add(at);
			features.remove(at.above());
			features.put(at, Blocks.SUSPICIOUS_SAND.defaultBlockState());
		}
	}

	/** Two to four palms on the shore, each leaning out over the sand and crowned with a few dates. */
	private void palms(RandomSource random) {
		int count = 2 + random.nextInt(3);
		double start = random.nextDouble() * Mth.TWO_PI;
		for (int i = 0; i < count; i++) {
			double angle = start + i * Mth.TWO_PI / count + (random.nextDouble() - 0.5) * 0.6;
			double cos = Math.cos(angle), sin = Math.sin(angle);
			double d = edge(cos, sin) + 1.0;
			int x = origin.getX() + (int) Math.round(cos * d);
			int z = origin.getZ() + (int) Math.round(sin * d);
			if (ground(x, z) != Ground.SHORE) continue;
			Direction lean = Math.abs(cos) > Math.abs(sin)
				? (cos > 0 ? Direction.EAST : Direction.WEST)
				: (sin > 0 ? Direction.SOUTH : Direction.NORTH);
			palm(new BlockPos(x, origin.getY(), z), 5 + random.nextInt(3), lean, random);
		}
	}

	private void palm(BlockPos foot, int height, Direction lean, RandomSource random) {
		palms.add(foot);
		BlockState log = Blocks.JUNGLE_LOG.defaultBlockState();
		BlockPos at = foot;
		BlockPos belowTop = foot;
		for (int i = 1; i <= height; i++) {
			at = at.above();
			if (i == height / 2 + 1) {
				// The lean is a step out sideways, the two logs side by side so the trunk stays whole.
				features.put(at, log);
				at = at.relative(lean);
			}
			if (i == height - 1) belowTop = at;
			features.put(at, log);
		}
		BlockPos top = at;
		BlockState leaves = Blocks.JUNGLE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1);
		features.put(top.above(), leaves);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				if (dx == 0 && dz == 0) continue;
				boolean straight = dx == 0 || dz == 0;
				features.putIfAbsent(top.offset(dx, 0, dz), leaves);
				if (straight) {
					features.putIfAbsent(top.offset(dx * 2, 0, dz * 2), leaves);
					features.putIfAbsent(top.offset(dx * 3, -1, dz * 3), leaves);
				} else {
					features.putIfAbsent(top.offset(dx * 2, -1, dz * 2), leaves);
				}
			}
		}
		List<Direction> sides = new ArrayList<>(Direction.Plane.HORIZONTAL.stream().toList());
		Collections.shuffle(sides, new java.util.Random(random.nextLong()));
		int dates = 1 + random.nextInt(2);
		for (int i = 0; i < dates; i++) {
			BlockPos pod = belowTop.relative(sides.get(i));
			if (features.containsKey(pod)) continue;
			features.put(pod, Blocks.COCOA.defaultBlockState()
				.setValue(CocoaBlock.FACING, sides.get(i).getOpposite())
				.setValue(CocoaBlock.AGE, random.nextInt(CocoaBlock.MAX_AGE + 1)));
		}
	}

	/** Over the vault, a worn stump of a pillar on a chiseled stone, and suspicious sand at its foot. */
	private void marker(RandomSource random) {
		BlockPos stone = new BlockPos(vault.center.getX(), vaultSurface, vault.center.getZ());
		features.put(stone, Blocks.CHISELED_SANDSTONE.defaultBlockState());
		features.put(stone.above(), Blocks.CUT_SANDSTONE.defaultBlockState());
		if (random.nextBoolean()) features.put(stone.above(2), Blocks.SANDSTONE_WALL.defaultBlockState());
		BlockPos foot = stone.relative(Direction.Plane.HORIZONTAL.getRandomDirection(random));
		suspicious.add(foot);
		features.put(foot, Blocks.SUSPICIOUS_SAND.defaultBlockState());
	}

	/** Everything the oasis may change. */
	public BoundingBox box() {
		int s = origin.getY();
		BoundingBox box = new BoundingBox(origin.getX() - REACH, s - FILL, origin.getZ() - REACH,
			origin.getX() + REACH, s + CLEAR + 4, origin.getZ() + REACH);
		if (vault != null) {
			box.encapsulate(vault.box());
			box.encapsulate(new BlockPos(vault.center.getX(), vaultSurface + 3, vault.center.getZ()));
		}
		return box;
	}

	/** A number in [0, 1) fixed for this oasis, this block and this use. */
	public double roll(int x, int y, int z, int salt) {
		long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L) ^ (salt * 0xD6E8FEB86659FD93L);
		h ^= h >>> 33;
		h *= 0xFF51AFD7ED558CCDL;
		h ^= h >>> 33;
		h *= 0xC4CEB9FE1A85EC53L;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}
}
