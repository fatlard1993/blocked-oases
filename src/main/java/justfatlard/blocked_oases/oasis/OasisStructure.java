package justfatlard.blocked_oases.oasis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * An oasis, on desert ground level enough to hold a pond: no column round the pond more than
 * {@link #ROUGH} above or below its middle, and no water on it already. A share of them, {@code
 * vault_chance}, have a vault buried off to one side, where the ground over it is near enough the
 * pond's height that the vault sits as deep under it as it should.
 */
public class OasisStructure extends Structure {

	public static final MapCodec<OasisStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
			Structure.settingsCodec(instance),
			Codec.floatRange(0, 1).fieldOf("vault_chance").forGetter(s -> s.vaultChance)
	).apply(instance, OasisStructure::new));

	/** How far the ground round the pond may rise or fall from its middle. */
	static final int ROUGH = 2;
	/** How far the ground over the vault may differ from the pond's. */
	static final int VAULT_ROUGH = 4;

	private final float vaultChance;

	public OasisStructure(StructureSettings settings, float vaultChance) {
		super(settings);
		this.vaultChance = vaultChance;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
		int x = context.chunkPos().getMiddleBlockX();
		int z = context.chunkPos().getMiddleBlockZ();
		if (!context.couldValidBiomeExistInTerrainColumn(x, z)) return Optional.empty();
		int s = top(context, x, z);
		if (s < context.chunkGenerator().getSeaLevel() || wet(context, x, z, s)) return Optional.empty();
		for (int i = 0; i < 12; i++) {
			double angle = i * Math.PI / 6;
			for (int d : new int[] {4, 9}) {
				int sx = x + (int) Math.round(Math.cos(angle) * d);
				int sz = z + (int) Math.round(Math.sin(angle) * d);
				int at = top(context, sx, sz);
				if (Math.abs(at - s) > ROUGH || wet(context, sx, sz, at)) return Optional.empty();
			}
		}
		BlockPos origin = new BlockPos(x, s, z);
		long seed = context.random().nextLong();
		int vaultSurface = OasisLayout.NO_VAULT;
		if (context.random().nextFloat() < vaultChance) {
			BlockPos at = OasisLayout.vaultCenter(origin, seed);
			int over = top(context, at.getX(), at.getZ());
			boolean deepEnough = over - OasisLayout.VAULT_DEPTH + Vault.BOTTOM > context.heightAccessor().getMinY() + 4;
			if (Math.abs(over - s) <= VAULT_ROUGH && deepEnough) vaultSurface = over;
		}
		OasisLayout layout = new OasisLayout(origin, seed, vaultSurface);
		return Optional.of(new GenerationStub(origin, builder -> builder.addPiece(new OasisPiece(layout))));
	}

	/** Whether the top of the column is water: a river or a lake already there. */
	private static boolean wet(GenerationContext context, int x, int z, int surface) {
		int floor = context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
			context.heightAccessor(), context.randomState());
		return floor < surface;
	}

	private static int top(GenerationContext context, int x, int z) {
		return context.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
			context.heightAccessor(), context.randomState());
	}

	@Override
	public StructureType<?> type() {
		return Oases.OASIS;
	}
}
