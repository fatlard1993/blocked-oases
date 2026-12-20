# Blocked Oases

Oases in the desert. A pond of clear water ringed with grass and sugar cane, palms leaning out over the sand with cocoa hanging under their crowns, and suspicious sand in the ground round it for whoever brought a brush.

Some oases keep a vault. Look for a worn sandstone stump standing on a chiseled stone out past the palms: under it, a sandstone room holds a chest of gold, emeralds, diamonds and golden apples. The room does not want to be opened.

And whoever crosses the desert hungry may now and then see an oasis that is not there.

## Oases

![An oasis in the desert: a small pond with lily pads, ringed by grass, sugar cane and three leaning palms, with a worn sandstone pillar in the sand in front](screenshots/oasis.jpg)

Oases form on level desert ground, well away from villages. Each has:

- a pond, two deep in the middle, with a bed of sand, clay and gravel and lily pads on top
- a shore of grass, ferns and sugar cane, and a ring of levelled sand beyond it
- two to four palms, each with a few cocoa pods under its crown
- two to four suspicious sand in the sand ring, holding sherds, gold nuggets, an emerald, cocoa beans, or something somebody dropped by the water

## Vaults

![A vault opened from above: a chest in the middle of a floor of birch pressure plates, inside sandstone walls, with a ring of lava waiting behind them and obsidian beyond](screenshots/vault.jpg)

About two oases in five have a vault buried beside them, under the stump. Dig straight down from the stump and you come to its roof.

The floor is birch pressure plates, every tile of it but the chest's and the corners'. Under the floor, redstone runs out under the walls to TNT, the walls hide more of it, and behind them stands a belt of lava. Weight on any plate (yours, a mob's, an item's, an arrow's) sets off the TNT, the walls come down, and the lava pours in.

The four corners of the floor are daylight detectors, wired to the same TNT. While the room is sealed it is dark. Let the sky into it by day, from anywhere, and the walls go. Dig in by night and it stays quiet, until the sun comes up on the hole you left.

Coming in from the side is worse: the vault is cased in obsidian, and the lava belt is between that and the walls.

With Loot Ender installed, every player finds their own chest in the vault, and the blast cannot break it. The suspicious sand is first come, first served.

## Mirages

![A mirage on level sand at the foot of the badlands: palms, cane and a glint of water that are not there](screenshots/mirage.jpg)

Cross the desert by day under a clear sky, with three drumsticks or fewer, and now and then an oasis shows on the sand ahead of you. Only you see it: nothing in the world changes, and nobody beside you sees a thing.

It waits there, well off. Walk up to it and it fades from the near side as you come; eat something and it fades; leave it long enough and it fades anyway. After one, it is a while before you see another.

## Notes

- Oases go in the `minecraft:desert` biome, set by the tag `blocked-oases-justfatlard:has_structure/oasis`. Mirages are seen in the biomes of the tag `blocked-oases-justfatlard:mirages_seen_in`, the desert too.
- How often a vault comes with an oasis is `vault_chance` in `data/blocked-oases-justfatlard/worldgen/structure/oasis.json`; how far apart oases are is the structure set `oases.json` beside it. Both can be changed by a datapack.
- A vault goes off only where TNT explodes: a server that turns TNT off with its game rule has vaults that flood nothing.
- Server side only. Players need Pandorical and nothing else, and the mirage is ordinary blocks sent to one player, so it shows on any client.

Targets the versions in this mod's `gradle.properties`.
