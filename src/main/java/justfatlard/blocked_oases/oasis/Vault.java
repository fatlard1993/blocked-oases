package justfatlard.blocked_oases.oasis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The room buried by an oasis, and the two ways it has of killing whoever opens it.
 *
 * <p>Seen from above it is squares round a chest: a floor of birch pressure plates ({@link #ROOM}),
 * the wall's inner face ({@link #WALL}), the wall's back ({@link #CHARGES}), a belt of lava standing
 * behind it ({@link #BELT}), and an obsidian shell round the lot ({@link #SHELL}). Under the floor a
 * sheet of redstone reaches from under every plate out under the wall's back, where at each wall's
 * middle and each corner it lies on TNT, under a column of more TNT hidden in the wall against the
 * lava. Weight on any plate powers the sheet; the charge under it goes off, takes the column with it,
 * the wall opens, and the belt pours into the room.
 *
 * <p>The column is set off by the blast under it, not by the sheet: a charge under the floor alone
 * cannot break the wall at the height of the room, and redstone does not power a block above it.
 * The shell and the floor under everything are obsidian: in anything a blast can break, thirty two
 * charges dig a shaft under the wall, and lava falling down a shaft never spreads, so the belt drained
 * away under the room instead of into it. Round the charges is terracotta, which the blasts open only
 * where the columns stand.
 *
 * <p>The floor's four corners are daylight detectors lying on the sheet. Sealed, the room is dark;
 * let the sky into it by day, from anywhere, and the detectors power the same sheet. Dug into by
 * night it stays quiet, until the sun comes up.
 *
 * <p>Heights are counted from the wiring layer at {@link #center}: obsidian at -3 and -2, the
 * charges in terracotta at -1, the floor at 1, the room from 2 to 5, its ceiling at 6, and the cap
 * over everything at 7.
 */
public final class Vault {

	/** Out to here, the floor: plates, the chest, and the detectors in its corners. */
	public static final int ROOM = 4;
	public static final int WALL = 5;
	public static final int CHARGES = 6;
	public static final int BELT = 7;
	public static final int SHELL = 8;
	public static final int BOTTOM = -3;
	public static final int FLOOR = 1;
	public static final int CEILING = 6;
	public static final int TOP = 7;
	/** How high the column of TNT in the wall goes, from the floor. */
	static final int COLUMN = 3;

	public final BlockPos center;
	public final Direction chestFacing;

	Vault(BlockPos center, Direction chestFacing) {
		this.center = center.immutable();
		this.chestFacing = chestFacing;
	}

	public BoundingBox box() {
		return new BoundingBox(center.getX() - SHELL, center.getY() + BOTTOM, center.getZ() - SHELL,
			center.getX() + SHELL, center.getY() + TOP, center.getZ() + SHELL);
	}

	public BlockPos chest() {
		return center.above(FLOOR + 1);
	}

	/** The room's inside, where the plates and the air are. */
	public BoundingBox room() {
		return new BoundingBox(center.getX() - ROOM, center.getY() + FLOOR + 1, center.getZ() - ROOM,
			center.getX() + ROOM, center.getY() + CEILING - 1, center.getZ() + ROOM);
	}

	/** At each wall's middle and each corner of the wall's back: where a charge and its column are. */
	static boolean charge(int dx, int dz) {
		return Math.max(Math.abs(dx), Math.abs(dz)) == CHARGES && (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz));
	}

	static boolean corner(int dx, int dz) {
		return Math.abs(dx) == ROOM && Math.abs(dz) == ROOM;
	}

	/** The block at {@code (dx, dy, dz)} from the center, or null outside the vault. */
	public BlockState at(int dx, int dy, int dz) {
		int r = Math.max(Math.abs(dx), Math.abs(dz));
		if (r > SHELL || dy < BOTTOM || dy > TOP) return null;
		BlockState hard = Blocks.TERRACOTTA.defaultBlockState();
		if (dy == TOP) return Blocks.SANDSTONE.defaultBlockState();
		if (dy <= -2 || r == SHELL) return Blocks.OBSIDIAN.defaultBlockState();
		if (dy == -1) return charge(dx, dz) ? Blocks.TNT.defaultBlockState() : hard;
		if (dy == 0) return r <= CHARGES ? wire(dx, dz) : hard;
		if (r == BELT) return Blocks.LAVA.defaultBlockState();
		if (r == CHARGES) return charge(dx, dz) && dy <= FLOOR + COLUMN - 1 ? Blocks.TNT.defaultBlockState() : hard;
		if (r == WALL) {
			if (dy == 4 && (dx == 0 || dz == 0)) return Blocks.CHISELED_SANDSTONE.defaultBlockState();
			return dy == CEILING ? Blocks.SMOOTH_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState();
		}
		if (dy == FLOOR) {
			if (corner(dx, dz)) return Blocks.DAYLIGHT_DETECTOR.defaultBlockState();
			return r == 0 ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		}
		if (dy == CEILING) return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
		if (dy == FLOOR + 1) {
			if (r == 0) return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, chestFacing);
			if (!corner(dx, dz)) return Blocks.BIRCH_PRESSURE_PLATE.defaultBlockState();
		}
		return Blocks.AIR.defaultBlockState();
	}

	/**
	 * Redstone joined to every redstone beside it, as the game would join it, so nothing about it
	 * changes when it first carries a signal.
	 */
	private static BlockState wire(int dx, int dz) {
		BlockState wire = Blocks.REDSTONE_WIRE.defaultBlockState();
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int nx = dx + d.getStepX(), nz = dz + d.getStepZ();
			boolean joined = Math.max(Math.abs(nx), Math.abs(nz)) <= CHARGES;
			wire = wire.setValue(RedstoneWireBlock.PROPERTY_BY_DIRECTION.get(d), joined ? RedstoneSide.SIDE : RedstoneSide.NONE);
		}
		return wire.setValue(RedstoneWireBlock.POWER, 0);
	}
}
