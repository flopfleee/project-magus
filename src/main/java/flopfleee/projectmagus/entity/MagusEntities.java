package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.ProjectMagus;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class MagusEntities {
	public static final EntityType<SoulEntity> SOUL = register("soul", SoulEntity::new, 0.6F, 0.6F);
	public static final EntityType<SkullWallEntity> SKULL_WALL = register("skull_wall", SkullWallEntity::new, 6.0F, 3.4F);
	public static final EntityType<StormEntity> STORM = register("storm", StormEntity::new, 5.0F, 0.5F);
	public static final EntityType<AegisEntity> AEGIS = register("aegis", AegisEntity::new, 4.0F, 0.6F);
	public static final EntityType<RiftEntity> RIFT = register("rift", RiftEntity::new, 1.6F, 2.4F);
	public static final EntityType<MirrorEntity> MIRROR = register("mirror", MirrorEntity::new, 1.8F, 1.8F);
	public static final EntityType<ChainEntity> CHAIN = register("chain", ChainEntity::new, 0.5F, 0.5F);
	public static final EntityType<FrostEntity> FROST = register("frost", FrostEntity::new, 1.4F, 1.6F);
	public static final EntityType<VoidStarEntity> VOID_STAR = register("void_star", VoidStarEntity::new, 1.0F, 1.0F);

	public static final EntityType<PillarEntity> PILLAR = register("pillar", PillarEntity::new, 1.8F, 2.6F);
	public static final EntityType<BladeEntity> BLADE = register("blade", BladeEntity::new, 0.5F, 0.5F);
	public static final EntityType<FistEntity> FIST = register("fist", FistEntity::new, 1.8F, 1.8F);
	public static final EntityType<StasisEntity> STASIS = register("stasis", StasisEntity::new, 8.0F, 5.0F);
	public static final EntityType<DragonEntity> DRAGON = register("dragon", DragonEntity::new, 1.6F, 1.6F);

	public static final EntityType<CrescentEntity> CRESCENT = register("crescent", CrescentEntity::new, 0.6F, 0.4F);
	public static final EntityType<SpearEntity> SPEAR = register("spear", SpearEntity::new, 0.4F, 0.4F);
	public static final EntityType<GraveEntity> GRAVE = register("grave", GraveEntity::new, 4.4F, 1.2F);
	public static final EntityType<RavenEntity> RAVENS = register("ravens", RavenEntity::new, 1.0F, 1.0F);

	public static final EntityType<ConjuredEntity> CONJURED = register("conjured", ConjuredEntity::new, 0.9F, 0.9F);

	public static final EntityType<ClashEntity> CLASH = register("clash", ClashEntity::new, 1.0F, 1.0F);
	public static final EntityType<UltimateEntity> ULTIMATE = register("ultimate", UltimateEntity::new, 0.6F, 0.6F);
	public static final EntityType<DarkEntity> DARK = register("dark", DarkEntity::new, 0.8F, 1.8F);
	public static final EntityType<PropEntity> PROP = register("prop", PropEntity::new, 0.7F, 0.7F);

	public static final EntityType<MythicEntity> MYTHIC = register("mythic", MythicEntity::new, 1.0F, 2.0F);
	public static final EntityType<flopfleee.projectmagus.ritual.RitualEntity> RITUAL = register("ritual", flopfleee.projectmagus.ritual.RitualEntity::new, 1.0F, 2.0F);

	public static final EntityType<flopfleee.projectmagus.ritual.BloodCircleEntity> BLOOD_CIRCLE = register("blood_circle", flopfleee.projectmagus.ritual.BloodCircleEntity::new, 1.0F, 1.0F);

	public static final EntityType<HolyEntity> HOLY = register("holy", HolyEntity::new, 0.4F, 0.4F);
	public static final EntityType<flopfleee.projectmagus.ritual.DawnCircleEntity> DAWN_CIRCLE = register("dawn_circle", flopfleee.projectmagus.ritual.DawnCircleEntity::new, 1.0F, 1.0F);

	/** The one thing here that isn't a spell: a real mob, saved with the world. */
	public static final EntityType<TrainingDummy> TRAINING_DUMMY = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("training_dummy"),
			EntityType.Builder.of(TrainingDummy::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F).noLootTable().clientTrackingRange(10).updateInterval(1).build(key("training_dummy")));

	/** Never saved: if nobody is there to fight it, it isn't there either. */
	public static final EntityType<NoctharothEntity> NOCTHAROTH = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("noctharoth"),
			EntityType.Builder.of(NoctharothEntity::new, MobCategory.MONSTER).sized(4.4F, 9.0F).eyeHeight((float) flopfleee.projectmagus.magic.Titan.MOUTH).noSave().noLootTable().clientTrackingRange(12).updateInterval(1).build(key("noctharoth")));

	/** Only ever where he lives. Anywhere else there would be no totems to break, and no hurting him. */
	public static final EntityType<ArchDukeEntity> ARCH_DUKE = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("arch_duke"),
			EntityType.Builder.of(ArchDukeEntity::new, MobCategory.MONSTER).sized(2.2F, 6.2F).eyeHeight(5.2F).noSave().noSummon().noLootTable().fireImmune().clientTrackingRange(12).updateInterval(1).build(key("arch_duke")));
	public static final EntityType<SoulTotemEntity> SOUL_TOTEM = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("soul_totem"),
			EntityType.Builder.of(SoulTotemEntity::new, MobCategory.MISC).sized(2.5F, 5.2F).eyeHeight(2.8F).noSave().noSummon().noLootTable().fireImmune().clientTrackingRange(12).updateInterval(1).build(key("soul_totem")));

	/** Only ever where he lives, like the other one. */
	public static final EntityType<MichaelEntity> MICHAEL = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("michael"),
			EntityType.Builder.of(MichaelEntity::new, MobCategory.MONSTER).sized(1.3F, 3.5F).eyeHeight(3.0F).noSave().noSummon().noLootTable().fireImmune().clientTrackingRange(12).updateInterval(1).build(key("michael")));

	public static final EntityType<EmberEntity> EMBER = register("ember", EmberEntity::new, 0.45F, 0.45F);
	public static final EntityType<CinderMage> CINDER_ACOLYTE = cinderkin("cinder_acolyte", CinderMage.Rank.ACOLYTE, 0.55F, 1.35F);
	public static final EntityType<CinderMage> CINDER_WARDEN = cinderkin("cinder_warden", CinderMage.Rank.WARDEN, 0.9F, 2.3F);
	public static final EntityType<CinderMage> CINDERWRIGHT = cinderkin("cinderwright", CinderMage.Rank.WRIGHT, 0.7F, 2.2F);

	/** He doesn't get saved. He gets put back. */
	public static final EntityType<FirstTryEntity> FIRST_TRY = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("first_try"),
			EntityType.Builder.of(FirstTryEntity::new, MobCategory.MONSTER).sized(3.2F, 7.0F).eyeHeight(6.2F).noSave().noSummon().noLootTable().fireImmune().clientTrackingRange(12).updateInterval(1).build(key("first_try")));

	public static final EntityType<KilnMob> SLAG_HOUND = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("slag_hound"),
			EntityType.Builder.<KilnMob>of((type, level) -> new KilnMob(type, level, true), MobCategory.MONSTER).sized(0.9F, 1.05F).eyeHeight(0.8F).noLootTable().fireImmune().clientTrackingRange(8).build(key("slag_hound")));
	public static final EntityType<KilnMob> UNFINISHED = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("unfinished"),
			EntityType.Builder.<KilnMob>of((type, level) -> new KilnMob(type, level, false), MobCategory.MONSTER).sized(1.1F, 2.6F).eyeHeight(2.2F).noLootTable().fireImmune().clientTrackingRange(8).build(key("unfinished")));

	public static final EntityType<KilnBeast> KILNBACK = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("kilnback"),
			EntityType.Builder.<KilnBeast>of((type, level) -> new KilnBeast(type, level, true), MobCategory.CREATURE).sized(2.2F, 1.9F).eyeHeight(0.9F).noLootTable().fireImmune().clientTrackingRange(8).build(key("kilnback")));
	public static final EntityType<KilnBeast> ASHLING = Registry.register(BuiltInRegistries.ENTITY_TYPE, key("ashling"),
			EntityType.Builder.<KilnBeast>of((type, level) -> new KilnBeast(type, level, false), MobCategory.CREATURE).sized(0.45F, 0.55F).eyeHeight(0.35F).noLootTable().fireImmune().clientTrackingRange(6).build(key("ashling")));

	private MagusEntities() {
	}

	private static ResourceKey<EntityType<?>> key(String name) {
		return ResourceKey.create(Registries.ENTITY_TYPE, ProjectMagus.id(name));
	}

	private static EntityType<CinderMage> cinderkin(String name, CinderMage.Rank rank, float width, float height) {
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key(name), EntityType.Builder.<CinderMage>of((type, level) -> new CinderMage(type, level, rank), MobCategory.MONSTER)
				.sized(width, height).eyeHeight(height * 0.84F).noLootTable().fireImmune().clientTrackingRange(8).build(key(name)));
	}

	private static <T extends MagicEntity> EntityType<T> register(String name, EntityType.EntityFactory<T> factory, float width, float height) {
		ResourceKey<EntityType<?>> key = key(name);
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(factory, MobCategory.MISC)
				.sized(width, height).noSave().noSummon().noLootTable().fireImmune()
				.clientTrackingRange(8).updateInterval(1).build(key));
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(NOCTHAROTH, NoctharothEntity.attributes());
		FabricDefaultAttributeRegistry.register(ARCH_DUKE, ArchDukeEntity.attributes());
		FabricDefaultAttributeRegistry.register(CINDER_ACOLYTE, CinderMage.attributes(CinderMage.Rank.ACOLYTE));
		FabricDefaultAttributeRegistry.register(CINDER_WARDEN, CinderMage.attributes(CinderMage.Rank.WARDEN));
		FabricDefaultAttributeRegistry.register(CINDERWRIGHT, CinderMage.attributes(CinderMage.Rank.WRIGHT));
		FabricDefaultAttributeRegistry.register(FIRST_TRY, FirstTryEntity.attributes());
		FabricDefaultAttributeRegistry.register(SLAG_HOUND, KilnMob.hound());
		FabricDefaultAttributeRegistry.register(UNFINISHED, KilnMob.unfinished());
		FabricDefaultAttributeRegistry.register(KILNBACK, KilnBeast.kilnback());
		FabricDefaultAttributeRegistry.register(ASHLING, KilnBeast.ashling());
		FabricDefaultAttributeRegistry.register(MICHAEL, MichaelEntity.attributes());
		FabricDefaultAttributeRegistry.register(SOUL_TOTEM, SoulTotemEntity.attributes());
		FabricDefaultAttributeRegistry.register(TRAINING_DUMMY, TrainingDummy.attributes());
	}
}
