package justfatlard.blocked_oases.gametest;

import java.util.function.Consumer;
import java.util.function.Predicate;
import justfatlard.blocked_oases.BlockedOases;
import justfatlard.blocked_oases.oasis.OasisLayout;
import justfatlard.blocked_oases.oasis.OasisPiece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Oases where the overworld's own generator would site them, in a generated world's desert. */
final class Desert {

	private Desert() {}

	/**
	 * Asks the oasis structure to site itself at every chunk of a {@code size} square from {@code corner},
	 * as worldgen asks each chunk the structure set picks, and hands each start it makes to {@code found}.
	 * The structure set's spacing is not asked: this is how much of the desert an oasis will take, not
	 * how many there are.
	 */
	static int scan(ServerLevel level, ChunkPos corner, int size, Consumer<StructureStart> found) {
		Holder<Structure> oasis = level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
			.getOrThrow(ResourceKey.create(Registries.STRUCTURE, BlockedOases.id("oasis")));
		ChunkGenerator generator = level.getChunkSource().getGenerator();
		RandomState random = level.getChunkSource().randomState();
		var climate = random.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
		var biomes = generator.getBiomeSource().createCachingResolver(random);
		int desert = 0;
		for (int i = 0; i < size * size; i++) {
			ChunkPos chunk = new ChunkPos(corner.x() + i % size, corner.z() + i / size);
			// From the biome source, so asking builds no chunks.
			if (!biomes.getNoiseBiome(net.minecraft.core.QuartPos.fromBlock(chunk.getMiddleBlockX()),
					net.minecraft.core.QuartPos.fromBlock(generator.getSeaLevel()), net.minecraft.core.QuartPos.fromBlock(chunk.getMiddleBlockZ())).is(net.minecraft.world.level.biome.Biomes.DESERT)) continue;
			desert++;
			StructureStart start = oasis.value().generate(oasis, level.dimension(), level.registryAccess(), generator,
				generator.getBiomeSource(), climate, random,
				level.getStructureTemplateManager(), level.getSeed(), chunk, level, biome -> oasis.value().biomes().contains(biome));
			if (start != null && !start.getPieces().isEmpty()) found.accept(start);
		}
		return desert;
	}

	/** Every oasis sited in the 24 chunks square round {@code near}, unbuilt. */
	static java.util.List<StructureStart> sited(ServerLevel level, BlockPos near) {
		java.util.List<StructureStart> found = new java.util.ArrayList<>();
		scan(level, new ChunkPos(SectionPos.blockToSectionCoord(near.getX()) - 12, SectionPos.blockToSectionCoord(near.getZ()) - 12), 24, found::add);
		return found;
	}

	/** {@code start} built chunk by chunk, as worldgen builds it. */
	static OasisLayout place(ServerLevel level, StructureStart start) {
		BoundingBox box = start.getBoundingBox();
		ChunkGenerator generator = level.getChunkSource().getGenerator();
		ChunkPos.rangeClosed(new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ())),
			new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()))).forEach(at -> {
			level.getChunk(at.x(), at.z());
			start.placeInChunk(level, level.structureManager(), generator, level.getRandom(),
				new BoundingBox(at.getMinBlockX(), level.getMinY(), at.getMinBlockZ(), at.getMaxBlockX(), level.getMaxY(), at.getMaxBlockZ()), at);
		});
		return layout(start);
	}

	static OasisLayout layout(StructureStart start) {
		return ((OasisPiece) start.getPieces().getFirst()).layout();
	}
}
