package justfatlard.blocked_oases.oasis;

import justfatlard.blocked_oases.BlockedOases;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The oasis structure as the game knows it. Where oases may go and how far apart is datapack, under
 * {@code data/blocked-oases-justfatlard/worldgen/}; only the codecs it is read through are code.
 */
public final class Oases {

	private Oases() {}

	public static final ResourceKey<LootTable> VAULT_LOOT = ResourceKey.create(Registries.LOOT_TABLE, BlockedOases.id("chests/oasis_vault"));
	public static final ResourceKey<LootTable> SAND_LOOT = ResourceKey.create(Registries.LOOT_TABLE, BlockedOases.id("archaeology/oasis"));

	public static StructureType<OasisStructure> OASIS;
	public static StructurePieceType OASIS_PIECE;

	public static void register() {
		OASIS_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, BlockedOases.id("oasis"),
			(context, tag) -> new OasisPiece(tag));
		OASIS = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, BlockedOases.id("oasis"), () -> OasisStructure.CODEC);
		// Built from vanilla blocks, so a client never needs to know either exists.
		RegistryAttributeHolder.get(BuiltInRegistries.STRUCTURE_TYPE).addAttribute(RegistryAttribute.OPTIONAL);
		RegistryAttributeHolder.get(BuiltInRegistries.STRUCTURE_PIECE).addAttribute(RegistryAttribute.OPTIONAL);
	}
}
