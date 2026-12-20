package justfatlard.blocked_oases.mirage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import justfatlard.blocked_oases.oasis.OasisLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An oasis one player sees and nobody else: its blocks are sent to that player's client alone and
 * never set in the world, and it fades by sending them the world's own blocks back, nearest first.
 */
public final class Mirage {

	/** How many ticks it takes to fade. */
	static final int FADE_TICKS = 24;

	final ResourceKey<Level> dimension;
	public final BlockPos center;
	/** What the player is shown in place of what is there. */
	final Map<BlockPos, BlockState> shown;
	final long since;
	private List<BlockPos> fading;
	private int faded;

	private Mirage(ResourceKey<Level> dimension, BlockPos center, Map<BlockPos, BlockState> shown, long since) {
		this.dimension = dimension;
		this.center = center;
		this.shown = shown;
		this.since = since;
	}

	/**
	 * The oasis laid out at {@code center}, kept only where it would change what is there. Its ground
	 * takes the place of sand and plants and nothing else, so where the dunes dip it does not float;
	 * what grows on it may stand in air as well. Never over somebody's wall.
	 */
	static Mirage of(ServerLevel level, BlockPos center, long seed) {
		OasisLayout layout = new OasisLayout(center, seed, OasisLayout.NO_VAULT);
		Map<BlockPos, BlockState> shown = new LinkedHashMap<>();
		int s = center.getY();
		for (int x = center.getX() - OasisLayout.REACH; x <= center.getX() + OasisLayout.REACH; x++) {
			for (int z = center.getZ() - OasisLayout.REACH; z <= center.getZ() + OasisLayout.REACH; z++) {
				if (layout.ground(x, z) == OasisLayout.Ground.NONE) continue;
				for (int y = s - 1; y <= s + 2; y++) {
					BlockPos pos = new BlockPos(x, y, z);
					BlockState want = layout.ground(x, y, z);
					BlockState there = level.getBlockState(pos);
					if (want != null && !there.equals(want) && (there.is(BlockTags.SAND) || there.canBeReplaced() && !there.isAir())) {
						shown.put(pos, want);
					}
				}
			}
		}
		layout.features().forEach((pos, state) -> {
			BlockState there = level.getBlockState(pos);
			if (there.isAir() || there.canBeReplaced() || there.is(BlockTags.SAND)) {
				shown.put(pos, state.is(Blocks.SUSPICIOUS_SAND) ? Blocks.SAND.defaultBlockState() : state);
			}
		});
		shown.entrySet().removeIf(e -> level.getBlockState(e.getKey()).equals(e.getValue()));
		return new Mirage(level.dimension(), center.immutable(), shown, level.getGameTime());
	}

	void show(ServerPlayer player) {
		List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>(shown.size());
		shown.forEach((pos, state) -> packets.add(new ClientboundBlockUpdatePacket(pos, state)));
		player.connection.send(new ClientboundBundlePacket(packets));
	}

	boolean fading() {
		return fading != null;
	}

	/** Starts it fading from the side nearest {@code player}, as if they had come too close to it. */
	void fade(ServerPlayer player) {
		if (fading != null) return;
		fading = new ArrayList<>(shown.keySet());
		fading.sort(Comparator.comparingDouble(pos -> pos.distToCenterSqr(player.position())));
	}

	/** One tick of fading. True once it is gone. */
	boolean fadeStep(ServerPlayer player) {
		int step = Math.max(1, (fading.size() + FADE_TICKS - 1) / FADE_TICKS);
		int until = Math.min(fading.size(), faded + step);
		restore(player, fading.subList(faded, until));
		faded = until;
		return faded >= fading.size();
	}

	/** Puts back what is really there, now, for every block still shown. */
	void vanish(ServerPlayer player) {
		List<BlockPos> left = fading == null ? new ArrayList<>(shown.keySet()) : fading.subList(faded, fading.size());
		restore(player, left);
		fading = List.of();
		faded = 0;
	}

	private void restore(ServerPlayer player, List<BlockPos> positions) {
		ServerLevel level = player.level();
		if (level.dimension() != dimension || positions.isEmpty()) return;
		List<Packet<? super ClientGamePacketListener>> packets = new ArrayList<>(positions.size());
		for (BlockPos pos : positions) {
			// An unloaded block is one the client has dropped too, and it will be sent afresh.
			if (level.hasChunkAt(pos)) packets.add(new ClientboundBlockUpdatePacket(level, pos));
		}
		if (!packets.isEmpty()) player.connection.send(new ClientboundBundlePacket(packets));
	}
}
