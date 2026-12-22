package justfatlard.blocked_oases.gametest;

import static justfatlard.blocked_oases.gametest.Stage.check;

import java.util.HashMap;
import java.util.Map;
import justfatlard.blocked_oases.oasis.Oases;
import justfatlard.pandorical.gametest.Smoke;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * The loot tables rolled as the game rolls them: the vault's gold and gems come in stacks, its potion
 * is of fire resistance and its book is enchanted, and the sand's nuggets come more than one at a time.
 */
public final class OasisLoot implements FabricClientGameTest {

	private static final int ROLLS = 600;

	@Override
	public void runTest(ClientGameTestContext context) {
		Smoke.run(context, Stage.MOD_ID, session -> session.onServer(server -> {
			ServerLevel level = server.overworld();
			vault(level, session.player());
			sand(level, session.player());
		}));
	}

	private static void vault(ServerLevel level, ServerPlayer player) {
		LootTable table = level.getServer().reloadableRegistries().getLootTable(Oases.VAULT_LOOT);
		Map<Item, Integer> largest = new HashMap<>();
		int books = 0;
		int potions = 0;
		for (int i = 0; i < ROLLS; i++) {
			LootParams params = new LootParams.Builder(level)
				.withParameter(LootContextParams.ORIGIN, player.position())
				.create(LootContextParamSets.CHEST);
			for (ItemStack stack : table.getRandomItems(params, i + 1L)) {
				largest.merge(stack.getItem(), stack.getCount(), Math::max);
				check(!stack.is(Items.BOOK), "the vault gave a plain book");
				if (stack.is(Items.ENCHANTED_BOOK)) {
					books++;
					check(!stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).isEmpty(),
						"the vault gave an enchanted book with nothing in it");
				}
				if (stack.is(Items.POTION)) {
					potions++;
					check(stack.get(DataComponents.POTION_CONTENTS) != null && stack.get(DataComponents.POTION_CONTENTS).is(Potions.FIRE_RESISTANCE),
						"the vault gave a potion that is not fire resistance: " + stack.get(DataComponents.POTION_CONTENTS));
				}
			}
		}
		check(books > 0 && potions > 0, ROLLS + " vaults held " + books + " books and " + potions + " potions");
		most(largest, Items.GOLD_INGOT, 7);
		most(largest, Items.EMERALD, 4);
		most(largest, Items.DIAMOND, 3);
		most(largest, Items.BREAD, 5);
		most(largest, Items.COCOA_BEANS, 6);
	}

	private static void sand(ServerLevel level, ServerPlayer player) {
		LootTable table = level.getServer().reloadableRegistries().getLootTable(Oases.SAND_LOOT);
		Map<Item, Integer> largest = new HashMap<>();
		for (int i = 0; i < ROLLS; i++) {
			LootParams params = new LootParams.Builder(level)
				.withParameter(LootContextParams.ORIGIN, player.position())
				.withParameter(LootContextParams.THIS_ENTITY, player)
				.withParameter(LootContextParams.TOOL, new ItemStack(Items.BRUSH))
				.create(LootContextParamSets.ARCHAEOLOGY);
			for (ItemStack stack : table.getRandomItems(params, i + 1L)) largest.merge(stack.getItem(), stack.getCount(), Math::max);
		}
		most(largest, Items.GOLD_NUGGET, 4);
	}

	private static void most(Map<Item, Integer> largest, Item item, int most) {
		check(largest.getOrDefault(item, 0) == most, "the most " + item + " in one stack over " + ROLLS + " rolls was "
			+ largest.getOrDefault(item, 0) + ", not " + most);
	}
}
