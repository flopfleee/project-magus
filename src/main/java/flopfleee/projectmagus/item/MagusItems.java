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
	public static final Item TORN_PAGE = register("torn_page", p -> new PageItem(flopfleee.projectmagus.lore.Pages.From.WORLD, p), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
	public static final Item SOOTY_PAGE = register("sooty_page", p -> new PageItem(flopfleee.projectmagus.lore.Pages.From.KILN, p), new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON).fireResistant());
	public static final Item FIRST_HAND = register("first_hand", p -> new flopfleee.projectmagus.gear.GearItem(flopfleee.projectmagus.gear.Piece.GAUNTLET, p), new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()
			.component(flopfleee.projectmagus.gear.Made.TYPE, new flopfleee.projectmagus.gear.Made(flopfleee.projectmagus.gear.Piece.GAUNTLET, 5, 100)).equippable(net.minecraft.world.entity.EquipmentSlot.OFFHAND));
	/** One for everything that is alive in here, and a couple of things that arguably aren't. */
	public static final java.util.List<Item> EGGS = java.util.List.of(
			egg("slag_hound", flopfleee.projectmagus.entity.MagusEntities.SLAG_HOUND), egg("unfinished", flopfleee.projectmagus.entity.MagusEntities.UNFINISHED),
			egg("kilnback", flopfleee.projectmagus.entity.MagusEntities.KILNBACK), egg("ashling", flopfleee.projectmagus.entity.MagusEntities.ASHLING),
			egg("cinder_acolyte", flopfleee.projectmagus.entity.MagusEntities.CINDER_ACOLYTE), egg("cinder_warden", flopfleee.projectmagus.entity.MagusEntities.CINDER_WARDEN), egg("cinderwright", flopfleee.projectmagus.entity.MagusEntities.CINDERWRIGHT),
			register("noctharoth_spawn_egg", p -> new BossEggItem((player, on) -> {
				flopfleee.projectmagus.duel.GodBout.summon(player.level(), net.minecraft.world.phys.Vec3.atBottomCenterOf(on.getClickedPos().above()), player.getYRot() + 180, flopfleee.projectmagus.duel.Difficulty.MEDIUM);
				return true;
			}, p), new Item.Properties().rarity(Rarity.EPIC)),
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
		defence.put(net.minecraft.world.item.equipment.ArmorType.HELMET, 3);
		defence.put(net.minecraft.world.item.equipment.ArmorType.CHESTPLATE, 7);
		defence.put(net.minecraft.world.item.equipment.ArmorType.LEGGINGS, 6);
		defence.put(net.minecraft.world.item.equipment.ArmorType.BOOTS, 2);
		var repair = net.minecraft.tags.TagKey.create(Registries.ITEM, ProjectMagus.id("repairs_kilnsteel"));
		var asset = ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID, ProjectMagus.id("kilnsteel"));
		var material = new net.minecraft.world.item.equipment.ArmorMaterial(30, defence, 12, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE, 1, 0, repair, asset);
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
					output.accept(FIRST_HEART);
					output.accept(KILN_SEAL);
					output.accept(RAW_KILNSTEEL);
					output.accept(EVEREMBER);
					output.accept(CASTING_SAND);
					output.accept(TONGS);
					output.accept(SMITHS_HAMMER);
					output.accept(SCORCHED_MAP);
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
