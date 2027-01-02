package flopfleee.projectmagus.ritual;

import flopfleee.projectmagus.ProjectMagus;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class MagusBlocks {
	public static final PlinthBlock ALTAR = register("imbuing_altar", true);
	public static final PlinthBlock PEDESTAL = register("offering_pedestal", false);
	public static final Item ALTAR_ITEM = item("imbuing_altar", ALTAR, Rarity.RARE);
	public static final Item PEDESTAL_ITEM = item("offering_pedestal", PEDESTAL, Rarity.UNCOMMON);
	public static final BlockEntityType<PlinthBlockEntity> PLINTH = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectMagus.id("plinth"),
			new BlockEntityType<>(PlinthBlockEntity::new, Set.of(ALTAR, PEDESTAL)));

	public static final flopfleee.projectmagus.duel.BoardBlock BOARD = board();
	public static final Item BOARD_ITEM = item("duelling_board", BOARD, Rarity.UNCOMMON);
	public static final BlockEntityType<flopfleee.projectmagus.duel.BoardBlockEntity> BOARD_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectMagus.id("duelling_board"),
			new BlockEntityType<>(flopfleee.projectmagus.duel.BoardBlockEntity::new, Set.of(BOARD)));

	/** The places to work in Solenne's Forge. Nobody gets to take one home. */
	public static final java.util.Map<flopfleee.projectmagus.kiln.StationBlock.Kind, flopfleee.projectmagus.kiln.StationBlock> STATIONS = stations();
	public static final BlockEntityType<flopfleee.projectmagus.kiln.StationBlockEntity> STATION_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectMagus.id("station"),
			new BlockEntityType<>(flopfleee.projectmagus.kiln.StationBlockEntity::new, Set.copyOf(STATIONS.values())));
	public static final Block KILNSTEEL_ORE = plain("kilnsteel_ore", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3.5F, 8).requiresCorrectToolForDrops().sound(SoundType.BASALT).lightLevel(state -> 6));
	public static final Block SAND_BED = plain("casting_sand_bed", BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(0.6F).sound(SoundType.SAND));
	public static final Item KILNSTEEL_ORE_ITEM = item("kilnsteel_ore", KILNSTEEL_ORE, Rarity.COMMON);

	public static final Block CINDER_GRASS = plant("cinder_grass", 2, 13, 10);
	public static final Block EMBER_BLOOM = plant("ember_bloom", 9, 7, 16);
	public static final Block GLASS_REED = plant("glass_reed", 5, 10, 16);
	public static final java.util.List<Item> PLANTS = java.util.List.of(item("cinder_grass", CINDER_GRASS, Rarity.COMMON), item("ember_bloom", EMBER_BLOOM, Rarity.COMMON), item("glass_reed", GLASS_REED, Rarity.COMMON));

	/** Tall enough to sit down in, and nothing ever rustles. */
	public static final Block HUSHFERN = plant("hushfern", 0, 13, 15);
	public static final Block MOONPETAL = plant("moonpetal", 6, 7, 15);
	public static final Block MOONFLAX = plant("moonflax", 3, 11, 16);
	public static final Block DUSKCAP = plant("duskcap", 7, 10, 12);
	public static final java.util.List<Item> GLOAM_PLANTS = java.util.List.of(item("hushfern", HUSHFERN, Rarity.COMMON), item("moonpetal", MOONPETAL, Rarity.COMMON), item("duskcap", DUSKCAP, Rarity.COMMON));
	public static final Block MOON_LANTERN = special("moon_lantern", flopfleee.projectmagus.gloam.GloamBlocks.Lantern::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3, 1200).sound(SoundType.LANTERN).noOcclusion()
			.lightLevel(state -> state.getValue(flopfleee.projectmagus.gloam.GloamBlocks.Lantern.LIT) ? 15 : 0));
	public static final Block DUSK_ARCH = special("dusk_arch", flopfleee.projectmagus.gloam.GloamBlocks.Arch::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1, 3600000).noLootTable().sound(SoundType.AMETHYST).noCollision().dynamicShape().lightLevel(state -> 11));
	public static final Block LOOM = special("vayles_loom", p -> new flopfleee.projectmagus.gloam.GloamStation(true, p), BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(-1, 3600000).noLootTable().sound(SoundType.WOOD).noOcclusion().dynamicShape().lightLevel(state -> 6));
	public static final Block BASIN = special("moon_basin", p -> new flopfleee.projectmagus.gloam.GloamStation(false, p), BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(-1, 3600000).noLootTable().sound(SoundType.STONE).noOcclusion().dynamicShape().lightLevel(state -> 10));
	public static final BlockEntityType<flopfleee.projectmagus.gloam.LoomEntity> LOOM_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectMagus.id("loom"),
			new BlockEntityType<>(flopfleee.projectmagus.gloam.LoomEntity::new, Set.of(LOOM, BASIN)));

	/** What the roads are mostly made of out there. Each one was the middle of somewhere. */
	public static final Block WAYSTONE = plain("waystone", BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F, 6).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_TILES));
	public static final Block SIGNPOST = special("signpost", flopfleee.projectmagus.crossing.CrossBlocks.Signpost::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2, 4).sound(SoundType.WOOD).noOcclusion());
	public static final Block WAYWARD_DOOR = special("wayward_door", flopfleee.projectmagus.crossing.CrossBlocks.Doorway::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(-1, 3600000).noLootTable().sound(SoundType.AMETHYST).noCollision().noOcclusion().lightLevel(state -> 11));
	public static final Block WAY_OUT = special("way_out", flopfleee.projectmagus.crossing.CrossBlocks.Doorway::new, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(-1, 3600000).noLootTable().sound(SoundType.AMETHYST).noCollision().noOcclusion().lightLevel(state -> 13));
	public static final Block HOUR_GATE = special("hour_gate", flopfleee.projectmagus.crossing.CrossBlocks.Doorway::new, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(-1, 3600000).noLootTable().sound(SoundType.AMETHYST).noCollision().noOcclusion().lightLevel(state -> 13));
	public static final BlockEntityType<flopfleee.projectmagus.crossing.DoorwayEntity> DOORWAY_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectMagus.id("doorway"),
			new BlockEntityType<>(flopfleee.projectmagus.crossing.DoorwayEntity::new, Set.of(WAYWARD_DOOR, WAY_OUT, HOUR_GATE)));
	public static final java.util.List<Item> CROSSING_ITEMS = java.util.List.of(item("waystone", WAYSTONE, Rarity.COMMON), item("signpost", SIGNPOST, Rarity.COMMON));

	/** The palace is made of these, and goes on for as long as anybody has ever walked. */
	public static final Block HOUR_BRICKS = plain("hour_bricks", BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE).strength(2, 8).requiresCorrectToolForDrops().sound(SoundType.CALCITE));
	public static final Block GILDED_HOUR = plain("gilded_hour", BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(2, 8).requiresCorrectToolForDrops().sound(SoundType.COPPER));
	public static final Block CLOCK_TILE = plain("clock_tile", BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(1.5F, 6).requiresCorrectToolForDrops().sound(SoundType.CALCITE));
	public static final Block CLOCK_FACE = plain("clock_face", BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(-1, 3600000).noLootTable().sound(SoundType.CALCITE).lightLevel(state -> 9));
	/** Water, on its way down. It has been on its way down for a long time. */
	public static final Block STILL_WATER = special("still_water", net.minecraft.world.level.block.HalfTransparentBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.WATER).strength(0.3F).noLootTable().sound(SoundType.GLASS).noCollision().noOcclusion().isSuffocating((a, b, c) -> false).isViewBlocking((a, b, c, d) -> false));
	public static final Block STILL_BOOK = special("still_book", Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.3F).noLootTable().sound(SoundType.WOOL).noCollision().noOcclusion());
	public static final Block HELD_STONE = special("held_stone", flopfleee.projectmagus.hour.HourBlocks.Held::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(50, 1200).noLootTable().sound(SoundType.STONE).noOcclusion().dynamicShape().isSuffocating((a, b, c) -> false).isViewBlocking((a, b, c, d) -> false));
	public static final Block TICKING_GATE = special("ticking_gate", flopfleee.projectmagus.hour.HourBlocks.Gate::new, BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(50, 1200).noLootTable().sound(SoundType.METAL).noOcclusion().dynamicShape().isSuffocating((a, b, c) -> false).isViewBlocking((a, b, c, d) -> false));
	public static final BlockEntityType<flopfleee.projectmagus.hour.HourBlocks.HeldEntity> HELD_ENTITY = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, ProjectMagus.id("held"),
			new BlockEntityType<>(flopfleee.projectmagus.hour.HourBlocks.HeldEntity::new, Set.of(HELD_STONE, TICKING_GATE)));
	public static final Block COGWORK = touched("cogwork", flopfleee.projectmagus.hour.HourBlocks.Touched.What.COGWORK);
	public static final Block COG_STAND = touched("cog_stand", flopfleee.projectmagus.hour.HourBlocks.Touched.What.COG_STAND);
	public static final Block THRONE_GATE = touched("throne_gate", flopfleee.projectmagus.hour.HourBlocks.Touched.What.THRONE_GATE);
	public static final java.util.List<Item> HOUR_ITEMS = java.util.List.of(item("hour_bricks", HOUR_BRICKS, Rarity.COMMON), item("gilded_hour", GILDED_HOUR, Rarity.COMMON), item("clock_tile", CLOCK_TILE, Rarity.COMMON));

	private MagusBlocks() {
	}

	private static PlinthBlock register(String name, boolean altar) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ProjectMagus.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, new PlinthBlock(altar, BlockBehaviour.Properties.of().setId(key)
				.mapColor(MapColor.COLOR_BLACK).strength(4, 12).requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE_TILES).noOcclusion().lightLevel(state -> altar ? 7 : 3)));
	}

	private static flopfleee.projectmagus.duel.BoardBlock board() {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ProjectMagus.id("duelling_board"));
		return Registry.register(BuiltInRegistries.BLOCK, key, new flopfleee.projectmagus.duel.BoardBlock(BlockBehaviour.Properties.of().setId(key)
				.mapColor(MapColor.COLOR_BROWN).strength(2, 4).sound(SoundType.WOOD).noOcclusion().dynamicShape().pushReaction(net.minecraft.world.level.material.PushReaction.IMMOVEABLE).lightLevel(state -> 5)));
	}

	private static java.util.Map<flopfleee.projectmagus.kiln.StationBlock.Kind, flopfleee.projectmagus.kiln.StationBlock> stations() {
		var all = new java.util.EnumMap<flopfleee.projectmagus.kiln.StationBlock.Kind, flopfleee.projectmagus.kiln.StationBlock>(flopfleee.projectmagus.kiln.StationBlock.Kind.class);
		for (var kind : flopfleee.projectmagus.kiln.StationBlock.Kind.ALL) {
			ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ProjectMagus.id("forge_" + kind.id()));
			all.put(kind, Registry.register(BuiltInRegistries.BLOCK, key, new flopfleee.projectmagus.kiln.StationBlock(kind, BlockBehaviour.Properties.of().setId(key)
					.mapColor(MapColor.COLOR_BLACK).strength(-1, 3600000).noLootTable().sound(SoundType.METAL).noOcclusion().dynamicShape().lightLevel(state -> switch (kind) {
						case CRUCIBLE, HEARTH, DOOR -> 13;
						default -> 4;
					}))));
		}
		return all;
	}

	private static Block special(String name, java.util.function.Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ProjectMagus.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Block touched(String name, flopfleee.projectmagus.hour.HourBlocks.Touched.What what) {
		return special(name, p -> new flopfleee.projectmagus.hour.HourBlocks.Touched(what, p), BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(-1, 3600000).noLootTable().sound(SoundType.COPPER).noOcclusion().lightLevel(state -> 10));
	}

	private static Block plant(String name, int light, int wide, int tall) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ProjectMagus.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, new flopfleee.projectmagus.kiln.KilnPlant(wide, tall, BlockBehaviour.Properties.of().setId(key).mapColor(MapColor.COLOR_ORANGE)
				.noCollision().instabreak().sound(name.equals("glass_reed") ? SoundType.GLASS : SoundType.ROOTS).lightLevel(state -> light).offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
	}

	private static Block plain(String name, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, ProjectMagus.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, new Block(properties.setId(key)));
	}

	private static Item item(String name, Block block, Rarity rarity) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, ProjectMagus.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix().rarity(rarity)));
	}

	public static void init() {
	}
}
