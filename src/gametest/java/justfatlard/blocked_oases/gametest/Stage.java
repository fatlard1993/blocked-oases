package justfatlard.blocked_oases.gametest;

import justfatlard.blocked_oases.oasis.OasisLayout;
import justfatlard.blocked_oases.oasis.OasisPiece;
import justfatlard.blocked_oases.oasis.Vault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** What the tests share: laying oases and vaults as worldgen lays them, and looking them over. */
final class Stage {

	private Stage() {}

	static final String MOD_ID = "blocked-oases-justfatlard";

	/** A command as the console would run it. */
	static void run(net.minecraft.server.MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
	}

	static void check(boolean ok, String message) {
		if (!ok) throw new AssertionError(message);
	}

	/** An oasis on a slab of sand, sandstone under it, with clear air over it, laid through its piece. */
	static OasisLayout oasis(ServerLevel level, BlockPos origin, long seed) {
		OasisLayout layout = new OasisLayout(origin, seed, OasisLayout.NO_VAULT);
		BoundingBox box = layout.box();
		clear(level, box.inflatedBy(4));
		fill(level, box.minX() - 2, origin.getY() - 6, box.minZ() - 2, box.maxX() + 2, origin.getY() - 2, box.maxZ() + 2, Blocks.SANDSTONE.defaultBlockState());
		fill(level, box.minX() - 2, origin.getY() - 1, box.minZ() - 2, box.maxX() + 2, origin.getY(), box.maxZ() + 2, Blocks.SAND.defaultBlockState());
		new OasisPiece(layout).postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(),
			RandomSource.create(seed), box, ChunkPos.containing(origin), origin);
		return layout;
	}

	/**
	 * A vault whose middle is under {@code over}, buried in sandstone up to that height, laid block
	 * for block as the piece lays it, and nothing of the oasis over it.
	 */
	static Vault vault(ServerLevel level, BlockPos over, long seed) {
		BlockPos offset = OasisLayout.vaultCenter(BlockPos.ZERO, seed);
		OasisLayout layout = new OasisLayout(over.subtract(offset).atY(over.getY()), seed, over.getY());
		Vault vault = layout.vault;
		BoundingBox box = vault.box();
		clear(level, box.inflatedBy(14));
		// Thicker than any charge in the vault can blow through, so the lava stays in the test's own ground.
		fill(level, box.minX() - 5, box.minY() - 12, box.minZ() - 5, box.maxX() + 5, over.getY(), box.maxZ() + 5, Blocks.SANDSTONE.defaultBlockState());
		new OasisPiece(layout).postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(),
			RandomSource.create(seed), box, ChunkPos.containing(vault.center), vault.center);
		return vault;
	}

	/** A way down from the sky into the middle of the room, the shaft anyone digging from the pillar makes. */
	static void shaft(ServerLevel level, Vault vault, int top) {
		for (int y = vault.center.getY() + Vault.CEILING; y <= top; y++) {
			level.setBlock(vault.center.atY(y), Blocks.AIR.defaultBlockState(), 3);
		}
	}

	static int primed(ServerLevel level, Vault vault) {
		return level.getEntitiesOfClass(PrimedTnt.class, AABB.of(vault.box()).inflate(2)).size();
	}

	static int count(ServerLevel level, BoundingBox box, java.util.function.Predicate<BlockState> what) {
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			if (what.test(level.getBlockState(pos))) n++;
		}
		return n;
	}

	static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
		for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) level.setBlock(pos, state, 2 | 16);
	}

	static void clear(ServerLevel level, BoundingBox box) {
		// Quietly: a vault's chest that outlived its blast would spill its loot onto the next one's plates.
		int quietly = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_SKIP_ALL_SIDEEFFECTS;
		for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
			if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), quietly);
		}
		// Anywhere in the world: a chain of charges throws primed TNT and its drops far further than any
		// box round it, and what falls back down a vault's shaft lands on its plates.
		for (Entity e : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Entity.class),
				e -> e instanceof PrimedTnt || e instanceof ItemEntity)) {
			e.discard();
		}
	}
}
