package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.magic.Spell;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

public final class MagusItems {
	public static final Item GRIMOIRE = register("grimoire", GrimoireItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	public static final Item TRAINING_DUMMY = register("training_dummy", DummyItem::new, new Item.Properties().stacksTo(16));
	public static final Item BLACK_EFFIGY = register("black_effigy", EffigyItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	public static final Item BOTTLED_SPELL = register("bottled_spell", BottledSpellItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
	public static final Item DAWN_CHALK = register("dawn_chalk", DawnChalkItem::new, new Item.Properties().durability(24).rarity(Rarity.RARE));
	public static final Item RITUAL_KNIFE = register("ritual_knife", RitualKnifeItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
	public static final Item HELL_SHARD = register("hell_shard", Item::new, new Item.Properties().rarity(Rarity.RARE).fireResistant());
	public static final Item RAW_KILNSTEEL = register("raw_kilnsteel", Item::new, new Item.Properties().fireResistant());
	public static final Item EVEREMBER = register("everember", EveremberItem::new, new Item.Properties().fireResistant());
	public static final Item CASTING_SAND = register("casting_sand", Item::new, new Item.Properties());
	public static final Item TONGS = register("tongs", flopfleee.projectmagus.kiln.TongsItem::new, new Item.Properties().stacksTo(1).fireResistant());
	public static final Item SCORCHED_MAP = register("scorched_map", flopfleee.projectmagus.kiln.ScorchedMapItem::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item SMITHS_HAMMER = register("smiths_hammer", Item::new, new Item.Properties().stacksTo(1).fireResistant());
	public static final Map<flopfleee.projectmagus.gear.Piece, Item> KILNSTEEL = kilnsteel();
	/** What she used for a heart, which was the only part of him that she got right the first time. */
	public static final Item FIRST_HEART = register("first_heart", LoreItem::new, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant());
	/** One seventh of a way in. */
	public static final Item KILN_SEAL = register("kiln_seal", LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	/** The second of the seven. */
	public static final Item GLOAM_SEAL = register("gloam_seal", LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	/** What everything in the Gloaming is sewn together with. */
	public static final Item MOONFLAX = register("moonflax", p -> new net.minecraft.world.item.BlockItem(flopfleee.projectmagus.ritual.MagusBlocks.MOONFLAX, p), new Item.Properties().useBlockDescriptionPrefix());
	public static final Item HIDE_MAP = register("hide_map", flopfleee.projectmagus.gloam.HideMapItem::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item PRESSED_PAGE = register("pressed_page", p -> new PageItem(flopfleee.projectmagus.lore.Pages.From.GLOAM, p), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	/** One for each thing that there is to catch. */
	public static final Map<flopfleee.projectmagus.gear.Essence, Item> ESSENCES = essences();
	/** A ring, and then an amulet, out of each of them. */
	public static final Map<flopfleee.projectmagus.gear.Essence, Item[]> CHARMS = charms();
	public static final Item TORN_PAGE = register("torn_page", p -> new PageItem(flopfleee.projectmagus.lore.Pages.From.WORLD, p), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item SOOTY_PAGE = register("sooty_page", p -> new PageItem(flopfleee.projectmagus.lore.Pages.From.KILN, p), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant());
	public static final Item ROAD_PAGE = register("road_page", p -> new PageItem(flopfleee.projectmagus.lore.Pages.From.ROAD, p), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	/** What everybody in the Crossing takes, whatever else they say. */
	public static final Item PENNY = register("crossing_penny", LoreItem::new, new Item.Properties());
	public static final Item SALT = register("pinch_of_salt", LoreItem::new, new Item.Properties());
	public static final Item PARCEL = register("parcel", LoreItem::new, new Item.Properties().stacksTo(1));
	public static final Item POCKET_DOOR = register("pocket_door", PocketDoorItem::new, new Item.Properties().stacksTo(16));
	/** What people leave on Wren's counter. */
	public static final Item LUCKY_PENNY = register("lucky_penny", LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
	public static final Item BLANK_CARD = register("blank_card", LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
	public static final Item FIRST_STAMP = register("first_stamp", LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
	/** The third of the seven. */
	public static final Item CROSSING_SEAL = register("crossing_seal", LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	public static final Item WRENS_COIN = register("wrens_coin", WrensCoinItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	public static final Item STILL_PAGE = register("still_page", p -> new PageItem(flopfleee.projectmagus.lore.Pages.From.STILL, p), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	/** What starts it, and what stops it. */
	public static final Item STOPPED_WATCH = register("stopped_watch", flopfleee.projectmagus.hour.WatchItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
	/** People used to lose them down the backs of chairs. */
	public static final Item SPARE_SECOND = register("spare_second", LoreItem::new, new Item.Properties());
	/** The three that the great clock hasn't got. */
	public static final Item BRASS_COG = register("brass_cog", LoreItem::new, new Item.Properties().stacksTo(4).rarity(Rarity.RARE).fireResistant());
	public static final Item SILVER_COG = register("silver_cog", LoreItem::new, new Item.Properties().stacksTo(4).rarity(Rarity.RARE).fireResistant());
	public static final Item GREAT_COG = register("great_cog", LoreItem::new, new Item.Properties().stacksTo(4).rarity(Rarity.RARE).fireResistant());
	/** The fourth of the seven. */
	public static final Item HOUR_SEAL = register("hour_seal", LoreItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	public static final Item STILL_HOURGLASS = register("still_hourglass", flopfleee.projectmagus.hour.HourglassItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	/** There was always one more than anybody counted. */
	public static final Item LAST_LIGHT = register("last_light", flopfleee.projectmagus.stair.LastLightItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	public static final Map<Arm, Item> ARMS = arms();
	public static final Item FIRST_HAND = register("first_hand", p -> new flopfleee.projectmagus.gear.GearItem(flopfleee.projectmagus.gear.Piece.GAUNTLET, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()
			.component(flopfleee.projectmagus.gear.Made.TYPE, new flopfleee.projectmagus.gear.Made(flopfleee.projectmagus.gear.Piece.GAUNTLET, 5, 100)).equippable(net.minecraft.world.entity.EquipmentSlot.OFFHAND));
	/** Everything that can be found to wear, and taken off whoever had it. */
	public static final Map<flopfleee.projectmagus.gear.Wear, Item> WEAR = wear();
	public static final Map<Meal, Item> MEALS = meals();
	public static final Item RAW_VENISON = register("raw_venison", Item::new, new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).build()));
	public static final Item RAW_STARMEAT = register("raw_starmeat", Item::new, new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(0.3F).build()));
	public static final Item MANA_FLASK = register("mana_flask", p -> new FlaskItem(40, 0, p), new Item.Properties());
	public static final Item MOONLIT_FLASK = register("moonlit_flask", p -> new FlaskItem(90, 0, p), new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item MENDING_FLASK = register("mending_flask", p -> new FlaskItem(0, 6, p), new Item.Properties());
	public static final Item DEEP_MENDING_FLASK = register("deep_mending_flask", p -> new FlaskItem(0, 12, p), new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item SMOKE_BOMB = register("smoke_bomb", p -> new TrickItem(TrickItem.Trick.SMOKE, p), new Item.Properties().stacksTo(16));
	public static final Item EMBER_OIL = register("ember_oil", p -> new TrickItem(TrickItem.Trick.OIL, p), new Item.Properties().stacksTo(16));
	public static final Item STAR_FLARE = register("star_flare", p -> new TrickItem(TrickItem.Trick.FLARE, p), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item STAR_AMBERGRIS = register("star_ambergris", AmbergrisItem::new, new Item.Properties().rarity(Rarity.RARE));
	/** One for everything that is alive in here, and a couple of things that arguably aren't. */
	public static final java.util.List<Item> EGGS = java.util.List.of(
			egg("slag_hound", flopfleee.projectmagus.entity.MagusEntities.SLAG_HOUND), egg("unfinished", flopfleee.projectmagus.entity.MagusEntities.UNFINISHED),
			egg("kilnback", flopfleee.projectmagus.entity.MagusEntities.KILNBACK), egg("ashling", flopfleee.projectmagus.entity.MagusEntities.ASHLING),
			egg("cinder_acolyte", flopfleee.projectmagus.entity.MagusEntities.CINDER_ACOLYTE), egg("cinder_warden", flopfleee.projectmagus.entity.MagusEntities.CINDER_WARDEN), egg("cinderwright", flopfleee.projectmagus.entity.MagusEntities.CINDERWRIGHT),
			egg("dusk_hound", flopfleee.projectmagus.entity.MagusEntities.DUSK_HOUND), egg("huntsman", flopfleee.projectmagus.entity.MagusEntities.HUNTSMAN), egg("nightmare", flopfleee.projectmagus.entity.MagusEntities.NIGHTMARE),
			egg("dusk_hart", flopfleee.projectmagus.entity.MagusEntities.DUSK_HART), egg("moon_moth", flopfleee.projectmagus.entity.MagusEntities.MOON_MOTH),
			egg("shadow_whale", flopfleee.projectmagus.entity.MagusEntities.SHADOW_WHALE),
			egg("hushed_cub", flopfleee.projectmagus.entity.MagusEntities.HUSHED_CUB), egg("hushed_stalker", flopfleee.projectmagus.entity.MagusEntities.HUSHED_STALKER), egg("hushed_seer", flopfleee.projectmagus.entity.MagusEntities.HUSHED_SEER),
			egg("footpad", flopfleee.projectmagus.entity.MagusEntities.FOOTPAD), egg("bailiff", flopfleee.projectmagus.entity.MagusEntities.BAILIFF), egg("toll_troll", flopfleee.projectmagus.entity.MagusEntities.TOLL_TROLL),
			egg("pack_snail", flopfleee.projectmagus.entity.MagusEntities.PACK_SNAIL), egg("stallkeeper", flopfleee.projectmagus.entity.MagusEntities.STALLKEEPER),
			register("collector_spawn_egg", p -> new BossEggItem((player, on) -> flopfleee.projectmagus.crossing.Crossing.visit(player), p), new Item.Properties().rarity(Rarity.EPIC)),
			egg("hourguard", flopfleee.projectmagus.entity.MagusEntities.HOURGUARD), egg("hour_archer", flopfleee.projectmagus.entity.MagusEntities.HOUR_ARCHER), egg("tock", flopfleee.projectmagus.entity.MagusEntities.TOCK),
			egg("hour_echo", flopfleee.projectmagus.entity.MagusEntities.ECHO), egg("palace_colossus", flopfleee.projectmagus.entity.MagusEntities.PALACE_COLOSSUS),
			egg("courtier", flopfleee.projectmagus.entity.MagusEntities.COURTIER), egg("mayfly", flopfleee.projectmagus.entity.MagusEntities.MAYFLY),
			register("still_king_spawn_egg", p -> new BossEggItem((player, on) -> flopfleee.projectmagus.hour.Hour.visit(player), p), new Item.Properties().rarity(Rarity.EPIC)),
			register("kind_vayle_spawn_egg", p -> new BossEggItem((player, on) -> flopfleee.projectmagus.gloam.Gloam.visit(player), p), new Item.Properties().rarity(Rarity.EPIC)),
			register("noctharoth_spawn_egg", p -> new BossEggItem((player, on) -> {
				flopfleee.projectmagus.duel.GodBout.summon(player.level(), net.minecraft.world.phys.Vec3.atBottomCenterOf(on.getClickedPos().above()), player.getYRot() + 180, flopfleee.projectmagus.duel.Difficulty.MEDIUM);
				return true;
			}, p), new Item.Properties().rarity(Rarity.EPIC)),
			register("noctharoth_risen_spawn_egg", p -> new BossEggItem((player, on) -> flopfleee.projectmagus.stair.Stair.visit(player), p), new Item.Properties().rarity(Rarity.EPIC)),
			register("arch_duke_spawn_egg", p -> new BossEggItem((player, on) -> flopfleee.projectmagus.hell.Hell.claim(player), p), new Item.Properties().rarity(Rarity.EPIC)),
			register("michael_spawn_egg", p -> new BossEggItem((player, on) -> flopfleee.projectmagus.heaven.Heaven.ascend(player), p), new Item.Properties().rarity(Rarity.EPIC)),
			register("first_try_spawn_egg", p -> new BossEggItem((player, on) -> flopfleee.projectmagus.kiln.Kiln.visit(player), p), new Item.Properties().rarity(Rarity.EPIC)));
	public static final Map<Spell, Item> SCROLLS = new EnumMap<>(Spell.class);

	/** What holds each Mythic spell, before and after the ritual. */
	public static final Map<Spell, Item> VESSELS = new EnumMap<>(Spell.class);
	public static final Map<Spell, Item> RELICS = new EnumMap<>(Spell.class);

	private static final Set<ResourceKey<LootTable>> SCROLL_CHESTS = Set.of(
			BuiltInLootTables.SIMPLE_DUNGEON, BuiltInLootTables.ABANDONED_MINESHAFT, BuiltInLootTables.STRONGHOLD_LIBRARY,
			BuiltInLootTables.DESERT_PYRAMID, BuiltInLootTables.WOODLAND_MANSION, BuiltInLootTables.ANCIENT_CITY,
			BuiltInLootTables.NETHER_BRIDGE, BuiltInLootTables.BASTION_TREASURE, BuiltInLootTables.END_CITY_TREASURE);

	static {
		for (Spell spell : Spell.ALL) {
			if (spell.isUltimate() || spell.isGiven()) {
				continue; // comes with the school, or doesn't come from a book at all
			}
			if (spell.needsRelic()) {
				VESSELS.put(spell, register("vessel_" + spell.id(), p -> new VesselItem(spell, p), new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
				RELICS.put(spell, register("relic_" + spell.id(), p -> new RelicItem(spell, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
				continue;
			}
			SCROLLS.put(spell, register("scroll_" + spell.id(), p -> new SpellScrollItem(spell, p), new Item.Properties().stacksTo(16).rarity(switch (spell.tier) {
				case COMMON -> Rarity.UNCOMMON;
				case RARE -> Rarity.RARE;
				default -> Rarity.EPIC;
			})));
		}
	}

	private MagusItems() {
	}

	private static Map<flopfleee.projectmagus.gear.Piece, Item> kilnsteel() {
		var defence = new EnumMap<net.minecraft.world.item.equipment.ArmorType, Integer>(net.minecraft.world.item.equipment.ArmorType.class);
		defence.put(net.minecraft.world.item.equipment.ArmorType.HELMET, 2);
		defence.put(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, 5);
		defence.put(net.minecraft.world.item.equipment.ArmorType.LEGGINGS, 4);
		defence.put(net.minecraft.world.item.equipment.ArmorType.BOOTS, 2);
		var repair = net.minecraft.tags.TagKey.create(Registries.ITEM, ProjectMagus.id("repairs_kilnsteel"));
		var asset = ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, ProjectMagus.id("kilnsteel"));
		var material = new net.minecraft.world.item.equipment.ArmorMaterial(30, defence, 12, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE, 0, 0, repair, asset);
		Map<flopfleee.projectmagus.gear.Piece, Item> all = new EnumMap<>(flopfleee.projectmagus.gear.Piece.class);
		for (var piece : flopfleee.projectmagus.gear.Piece.ALL) {
			Item.Properties properties = new Item.Properties().fireResistant().rarity(Rarity.RARE).component(flopfleee.projectmagus.gear.Made.TYPE, new flopfleee.projectmagus.gear.Made(piece, 0, 60));
			properties = switch (piece) {
				case HELMET -> properties.humanoidArmor(material, net.minecraft.world.item.equipment.ArmorType.HELMET);
				case CHESTPLATE -> properties.humanoidArmor(material, net.minecraft.world.item.equipment.ArmorType.CHESTPLATE);
				case LEGGINGS -> properties.humanoidArmor(material, net.minecraft.world.item.equipment.ArmorType.LEGGINGS);
				case BOOTS -> properties.humanoidArmor(material, net.minecraft.world.item.equipment.ArmorType.BOOTS);
				case GAUNTLET -> properties.stacksTo(1).equippable(net.minecraft.world.entity.EquipmentSlot.OFFHAND);
			};
			all.put(piece, register("kilnsteel_" + piece.id(), p -> new flopfleee.projectmagus.gear.GearItem(piece, p), properties));
		}
		return all;
	}

	private static Map<flopfleee.projectmagus.gear.Wear, Item> wear() {
		Map<flopfleee.projectmagus.gear.Wear, Item> all = new EnumMap<>(flopfleee.projectmagus.gear.Wear.class);
		var repair = net.minecraft.tags.TagKey.create(Registries.ITEM, ProjectMagus.id("repairs_wear"));
		for (var wear : flopfleee.projectmagus.gear.Wear.ALL) {
			var type = switch (wear.piece) {
				case HELMET -> net.minecraft.world.item.equipment.ArmorType.HELMET;
				case CHESTPLATE -> net.minecraft.world.item.equipment.ArmorType.CHESTPLATE;
				case LEGGINGS -> net.minecraft.world.item.equipment.ArmorType.LEGGINGS;
				case BOOTS -> net.minecraft.world.item.equipment.ArmorType.BOOTS;
				case GAUNTLET -> null;
			};
			Item.Properties properties = new Item.Properties().fireResistant().rarity(wear.rarity())
					.component(flopfleee.projectmagus.gear.Made.TYPE, new flopfleee.projectmagus.gear.Made(wear.piece, 0, flopfleee.projectmagus.gear.WearItem.UNSEEN));
			if (type == null) {
				properties.stacksTo(1).equippable(net.minecraft.world.entity.EquipmentSlot.OFFHAND);
			} else {
				var defence = new EnumMap<net.minecraft.world.item.equipment.ArmorType, Integer>(net.minecraft.world.item.equipment.ArmorType.class);
				defence.put(type, wear.armour);
				var asset = ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, ProjectMagus.id(wear.look()));
				boolean plate = wear.armour >= 5 && wear.suit != flopfleee.projectmagus.gear.Suit.HUSHED && wear.suit != flopfleee.projectmagus.gear.Suit.WAYFARER;
				properties.humanoidArmor(new net.minecraft.world.item.equipment.ArmorMaterial(34, defence, 14, plate ? net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE : net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, plate ? 1 : 0, 0, repair, asset), type);
			}
			all.put(wear, register(wear.id(), p -> new flopfleee.projectmagus.gear.WearItem(wear, p), properties));
		}
		return all;
	}

	private static Map<Arm, Item> arms() {
		Map<Arm, Item> all = new EnumMap<>(Arm.class);
		for (Arm arm : Arm.ALL) {
			all.put(arm, register(arm.id(), p -> new ArmItem(arm, p), new Item.Properties().sword(net.minecraft.world.item.ToolMaterial.DIAMOND, arm.damage - 3, arm.speed).durability(1800).rarity(arm.rarity).fireResistant()));
		}
		return all;
	}

	private static Map<Meal, Item> meals() {
		Map<Meal, Item> all = new EnumMap<>(Meal.class);
		for (Meal meal : Meal.ALL) {
			Item.Properties properties = new Item.Properties();
			if (meal == Meal.TEA || meal == Meal.CIDER) {
				properties.food(meal.properties(), net.minecraft.world.item.component.Consumables.defaultDrink().build()).usingConvertsTo(net.minecraft.world.item.Items.BOWL).stacksTo(16);
			} else if (meal == Meal.SOUP || meal == Meal.BROTH) {
				properties.food(meal.properties()).usingConvertsTo(net.minecraft.world.item.Items.BOWL).stacksTo(16);
			} else {
				properties.food(meal.properties());
			}
			all.put(meal, register("meal_" + meal.id(), p -> new Meal.Dish(meal, p), properties));
		}
		return all;
	}

	private static Map<flopfleee.projectmagus.gear.Essence, Item> essences() {
		Map<flopfleee.projectmagus.gear.Essence, Item> all = new EnumMap<>(flopfleee.projectmagus.gear.Essence.class);
		for (var essence : flopfleee.projectmagus.gear.Essence.values()) {
			all.put(essence, register(essence.item, LoreItem::new, new Item.Properties().rarity(essence == flopfleee.projectmagus.gear.Essence.KIND ? Rarity.EPIC : Rarity.UNCOMMON)));
		}
		return all;
	}

	private static Map<flopfleee.projectmagus.gear.Essence, Item[]> charms() {
		Map<flopfleee.projectmagus.gear.Essence, Item[]> all = new EnumMap<>(flopfleee.projectmagus.gear.Essence.class);
		for (var essence : flopfleee.projectmagus.gear.Essence.values()) {
			boolean kind = essence == flopfleee.projectmagus.gear.Essence.KIND;
			Item[] two = new Item[2];
			for (int i = kind ? 1 : 0; i < 2; i++) {
				two[i] = register(essence.id() + (i == 0 ? "_ring" : "_amulet"), CharmItem::new, new Item.Properties().stacksTo(1).fireResistant().rarity(kind ? Rarity.EPIC : Rarity.RARE)
						.component(flopfleee.projectmagus.gear.Charm.TYPE, new flopfleee.projectmagus.gear.Charm(essence, i == 1, kind ? 5 : 0, kind ? 100 : 60, true)));
			}
			all.put(essence, two);
		}
		return all;
	}

	private static Item egg(String name, net.minecraft.world.entity.EntityType<?> type) {
		return register(name + "_spawn_egg", net.minecraft.world.item.SpawnEggItem::new, new Item.Properties().spawnEgg(type));
	}

	private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ProjectMagus.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	public static void init() {
		CreativeModeTab tab = FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.projectmagus"))
				.icon(() -> new ItemStack(GRIMOIRE))
				.displayItems((parameters, output) -> {
					output.accept(GRIMOIRE);
					output.accept(TRAINING_DUMMY);
					output.accept(BLACK_EFFIGY);
					output.accept(RITUAL_KNIFE);
					output.accept(DAWN_CHALK);
					output.accept(HELL_SHARD);
					EGGS.forEach(output::accept);
					KILNSTEEL.values().forEach(output::accept);
					output.accept(FIRST_HAND);
					WEAR.values().forEach(output::accept);
					output.accept(STAR_AMBERGRIS);
					MEALS.values().forEach(output::accept);
					java.util.List.of(RAW_VENISON, RAW_STARMEAT, MANA_FLASK, MOONLIT_FLASK, MENDING_FLASK, DEEP_MENDING_FLASK, SMOKE_BOMB, EMBER_OIL, STAR_FLARE).forEach(output::accept);
					output.accept(FIRST_HEART);
					output.accept(KILN_SEAL);
					output.accept(RAW_KILNSTEEL);
					output.accept(EVEREMBER);
					output.accept(CASTING_SAND);
					output.accept(TONGS);
					output.accept(SMITHS_HAMMER);
					output.accept(SCORCHED_MAP);
					output.accept(GLOAM_SEAL);
					ESSENCES.values().forEach(output::accept);
					output.accept(MOONFLAX);
					CHARMS.values().forEach(two -> {
						for (Item each : two) {
							if (each != null) {
								output.accept(each);
							}
						}
					});
					output.accept(HIDE_MAP);
					output.accept(PRESSED_PAGE);
					flopfleee.projectmagus.ritual.MagusBlocks.GLOAM_PLANTS.forEach(output::accept);
					java.util.List.of(PENNY, SALT, PARCEL, POCKET_DOOR, LUCKY_PENNY, BLANK_CARD, FIRST_STAMP, CROSSING_SEAL, WRENS_COIN, ROAD_PAGE).forEach(output::accept);
					java.util.List.of(STOPPED_WATCH, SPARE_SECOND, BRASS_COG, SILVER_COG, GREAT_COG, HOUR_SEAL, STILL_HOURGLASS, STILL_PAGE, LAST_LIGHT).forEach(output::accept);
					ARMS.values().forEach(output::accept);
					flopfleee.projectmagus.ritual.MagusBlocks.HOUR_ITEMS.forEach(output::accept);
					flopfleee.projectmagus.ritual.MagusBlocks.CROSSING_ITEMS.forEach(output::accept);
					output.accept(TORN_PAGE);
					output.accept(SOOTY_PAGE);
					flopfleee.projectmagus.ritual.MagusBlocks.PLANTS.forEach(output::accept);
					output.accept(flopfleee.projectmagus.ritual.MagusBlocks.KILNSTEEL_ORE_ITEM);
					output.accept(flopfleee.projectmagus.ritual.MagusBlocks.ALTAR_ITEM);
					output.accept(flopfleee.projectmagus.ritual.MagusBlocks.BOARD_ITEM);
					output.accept(flopfleee.projectmagus.ritual.MagusBlocks.PEDESTAL_ITEM);
					RELICS.values().forEach(output::accept);
					VESSELS.values().forEach(output::accept);
					Spell.BY_TIER.stream().filter(SCROLLS::containsKey).forEach(spell -> output.accept(SCROLLS.get(spell)));
				}).build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, ProjectMagus.id("main"), tab);

		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (source.isBuiltin() && MagusConfig.get().scrollsInLoot && SCROLL_CHESTS.contains(key)) {
				LootPool.Builder pool = LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(0.3F));
				SCROLLS.values().forEach(scroll -> pool.add(LootItem.lootTableItem(scroll).setWeight(((SpellScrollItem) scroll).spell.tier.lootWeight)));
				table.withPool(pool);
			}
			if (source.isBuiltin() && SCROLL_CHESTS.contains(key)) {
				table.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(0.4F)).add(LootItem.lootTableItem(TORN_PAGE)));
			}
		});
	}
}
