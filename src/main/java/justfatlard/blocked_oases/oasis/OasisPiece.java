package justfatlard.blocked_oases.oasis;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * One whole oasis, vault and all, as a single structure piece: its {@link OasisLayout} is rebuilt
 * from where it is, its seed and the height of the ground over its vault, which is all the piece saves.
 */
public class OasisPiece extends StructurePiece {

	private static final String TAG_X = "X";
	private static final String TAG_Y = "Y";
	private static final String TAG_Z = "Z";
	private static final String TAG_SEED = "Seed";
	private static final String TAG_VAULT = "VaultSurface";

	private final OasisLayout layout;

	public OasisPiece(OasisLayout layout) {
		super(Oases.OASIS_PIECE, 0, layout.box());
		this.layout = layout;
	}

	public OasisPiece(CompoundTag tag) {
		super(Oases.OASIS_PIECE, tag);
		this.layout = new OasisLayout(new BlockPos(tag.getIntOr(TAG_X, 0), tag.getIntOr(TAG_Y, 64), tag.getIntOr(TAG_Z, 0)),
			tag.getLongOr(TAG_SEED, 0L), tag.getIntOr(TAG_VAULT, OasisLayout.NO_VAULT));
	}

	public OasisLayout layout() {
		return layout;
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
		tag.putInt(TAG_X, layout.origin.getX());
		tag.putInt(TAG_Y, layout.origin.getY());
		tag.putInt(TAG_Z, layout.origin.getZ());
		tag.putLong(TAG_SEED, layout.seed);
		tag.putInt(TAG_VAULT, layout.vaultSurface);
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
			RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos referencePos) {
		BoundingBox box = layout.box();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int s = layout.origin.getY();
		for (int x = Math.max(box.minX(), chunkBB.minX()); x <= Math.min(box.maxX(), chunkBB.maxX()); x++) {
			for (int z = Math.max(box.minZ(), chunkBB.minZ()); z <= Math.min(box.maxZ(), chunkBB.maxZ()); z++) {
				if (layout.ground(x, z) != OasisLayout.Ground.NONE) {
					// From the bottom up, so each block of fill has the one under it to stand on.
					for (int y = s - OasisLayout.FILL; y <= s + OasisLayout.CLEAR; y++) {
						pos.set(x, y, z);
						BlockState want = layout.ground(x, y, z);
						if (want == null) {
							BlockState there = level.getBlockState(pos);
							if (y < s && (there.isAir() || !there.getFluidState().isEmpty())) {
								want = level.getBlockState(pos.below()).isAir() ? Blocks.SANDSTONE.defaultBlockState() : Blocks.SAND.defaultBlockState();
							} else continue;
						}
						level.setBlock(pos, want, 2);
					}
				}
				if (layout.vault != null) vault(level, layout.vault, x, z, pos);
			}
		}
		for (Map.Entry<BlockPos, BlockState> feature : layout.features().entrySet()) {
			BlockPos at = feature.getKey();
			if (!chunkBB.isInside(at)) continue;
			level.setBlock(at, feature.getValue(), 2);
			if (feature.getValue().is(Blocks.SUSPICIOUS_SAND) && level.getBlockEntity(at) instanceof BrushableBlockEntity sand) {
				sand.setLootTable(Oases.SAND_LOOT, (long) (layout.roll(at.getX(), at.getY(), at.getZ(), 30) * Long.MAX_VALUE));
			}
		}
		if (layout.vault != null && chunkBB.isInside(layout.vault.chest())
				&& level.getBlockEntity(layout.vault.chest()) instanceof RandomizableContainerBlockEntity chest) {
			BlockPos at = layout.vault.chest();
			chest.setLootTable(Oases.VAULT_LOOT, (long) (layout.roll(at.getX(), at.getY(), at.getZ(), 31) * Long.MAX_VALUE));
		}
	}

	private static void vault(WorldGenLevel level, Vault vault, int x, int z, BlockPos.MutableBlockPos pos) {
		int dx = x - vault.center.getX();
		int dz = z - vault.center.getZ();
		if (Math.max(Math.abs(dx), Math.abs(dz)) > Vault.SHELL) return;
		for (int dy = Vault.BOTTOM; dy <= Vault.TOP; dy++) {
			BlockState want = vault.at(dx, dy, dz);
			if (want != null) level.setBlock(pos.set(x, vault.center.getY() + dy, z), want, 2);
		}
	}
}
