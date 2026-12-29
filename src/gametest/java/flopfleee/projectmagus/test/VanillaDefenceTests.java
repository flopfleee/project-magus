package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Wards against things that aren't spells: swords, claws, creepers, TNT, a warden's boom and falling anvils. */
public class VanillaDefenceTests {
	private static final String ARENA = "projectmagus-test:arena";

	/** A mage in the middle of the floor, facing east (+x), with an attack arriving a few ticks after they raise a ward. */
	private record Scene(GameTestHelper helper, Mannequin mage) {
		static Scene of(GameTestHelper helper) {
			Mannequin mage = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(10.5, 0, 10.5)), -90, "storm_caller", Component.literal("Mage"));
			SpellEngine.state(mage).freeCasting = true;
			return new Scene(helper, mage);
		}

		<T extends Mob> T mob(net.minecraft.world.entity.EntityType<T> type, double ahead) {
			T mob = helper.spawn(type, new Vec3(10.5 + ahead, 0, 10.5));
			mob.setNoAi(true);
			Vec3 floor = helper.absoluteVec(new Vec3(10.5 + ahead, 0, 10.5));
			mob.snapTo(floor.x, floor.y, floor.z, 90, 0);
			return mob;
		}

		void raise(Spell ward) {
			check(helper, SpellEngine.tryCast(mage, ward, Vec3.ZERO), ward + " did not start");
		}

		void blast(double ahead) {
			Vec3 at = helper.absoluteVec(new Vec3(10.5 + ahead, 0, 10.5));
			Creeper creeper = mob(EntityTypes.CREEPER, ahead);
			helper.getLevel().explode(creeper, at.x, at.y, at.z, 3, Level.ExplosionInteraction.NONE);
			creeper.discard();
		}

		void boom(LivingEntity warden) {
			mage.hurtServer(helper.getLevel(), helper.getLevel().damageSources().sonicBoom(warden), 10);
		}

		CasterState state() {
			return SpellEngine.state(mage);
		}

		void safe(String what) {
			check(helper, mage.getHealth() == 20, what + " should have been stopped, but health was " + mage.getHealth());
		}

		void hurt(String what) {
			check(helper, mage.getHealth() < 20, what + " should have hurt");
		}

		void end(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				checks.run();
				mage.discard();
				helper.succeed();
			});
		}
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void withoutAWardEverythingStillHurts(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		scene.blast(2.5);
		scene.end(3, () -> scene.hurt("a blast"));
	}

	// ---------------------------------------------------------------- Mirror Ward

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void mirrorWardParriesAZombie(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		var zombie = scene.mob(EntityTypes.ZOMBIE, 1.5);
		double before = zombie.getX();
		float health = zombie.getHealth();
		scene.raise(Spell.MIRROR_WARD);
		helper.runAtTickTime(4, () -> zombie.doHurtTarget(helper.getLevel(), scene.mage));
		scene.end(12, () -> {
			scene.safe("the claw");
			check(helper, zombie.getHealth() < health, "the zombie should feel its own hit");
			check(helper, SpellEngine.state(scene.mage).mana > 90, "a parry should pay for itself");
		});
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void mirrorWardDoesNotCoverYourBack(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		var zombie = scene.mob(EntityTypes.ZOMBIE, -1.5);
		scene.raise(Spell.MIRROR_WARD);
		helper.runAtTickTime(4, () -> zombie.doHurtTarget(helper.getLevel(), scene.mage));
		scene.end(10, () -> scene.hurt("a hit from behind"));
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void mirrorWardThrowsACreeperBlastBack(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		var bystander = scene.mob(EntityTypes.HUSK, 5);
		scene.raise(Spell.MIRROR_WARD);
		Vec3 stood = scene.mage.position();
		helper.runAtTickTime(4, () -> scene.blast(2));
		scene.end(14, () -> {
			scene.safe("the blast");
			check(helper, scene.mage.position().distanceTo(stood) < 0.3, "a stopped blast should not throw you either, but you moved " + scene.mage.position().subtract(stood));
			check(helper, bystander.getHealth() < 20, "whoever is in front should get it instead");
		});
	}

	@GameTest(maxTicks = 60, skyAccess = true, structure = ARENA)
	public void mirrorWardSendsAWardensBoomBack(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		var warden = scene.mob(EntityTypes.WARDEN, 7);
		float health = warden.getHealth();
		scene.raise(Spell.MIRROR_WARD);
		helper.runAtTickTime(4, () -> scene.boom(warden));
		scene.end(10, () -> {
			scene.safe("the boom");
			check(helper, warden.getHealth() < health, "the warden should hear itself");
		});
	}

	// ---------------------------------------------------------------- Ossuary Wall

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void ossuaryWallStopsBlastsAndBooms(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		var warden = scene.mob(EntityTypes.WARDEN, 9);
		scene.raise(Spell.OSSUARY_WALL);
		helper.runAtTickTime(10, () -> scene.boom(warden));
		helper.runAtTickTime(14, () -> scene.blast(4));
		scene.end(20, () -> scene.safe("everything on the far side of the wall"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void ossuaryWallDoesNotCoverYourBack(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		scene.raise(Spell.OSSUARY_WALL);
		helper.runAtTickTime(12, () -> scene.blast(-2.5));
		scene.end(20, () -> scene.hurt("a blast from behind"));
	}

	// ---------------------------------------------------------------- Zenith Aegis

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void zenithAegisDrinksTnt(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		Vec3 at = helper.absoluteVec(new Vec3(12, 0, 10.5));
		PrimedTnt tnt = new PrimedTnt(helper.getLevel(), at.x, at.y, at.z, null);
		tnt.setFuse(14);
		helper.getLevel().addFreshEntity(tnt);
		scene.raise(Spell.ZENITH_AEGIS);
		scene.end(24, () -> {
			scene.safe("the TNT");
			check(helper, scene.state().empowered, "the shield should keep the power");
		});
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void zenithAegisCatchesAnAnvil(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		scene.raise(Spell.ZENITH_AEGIS);
		helper.runAtTickTime(4, () -> {
			var anvil = net.minecraft.world.entity.item.FallingBlockEntity.fall(helper.getLevel(), helper.absolutePos(new BlockPos(10, 8, 10)), Blocks.ANVIL.defaultBlockState());
			anvil.setHurtsEntities(4, 40);
		});
		scene.end(40, () -> scene.safe("the anvil"));
	}

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void zenithAegisDoesNotStopASwordFromTheSide(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		var zombie = scene.mob(EntityTypes.ZOMBIE, 1.5);
		scene.raise(Spell.ZENITH_AEGIS);
		helper.runAtTickTime(8, () -> zombie.doHurtTarget(helper.getLevel(), scene.mage));
		scene.end(14, () -> scene.hurt("a hit from the side"));
	}

	// ---------------------------------------------------------------- Phantom Double

	@GameTest(maxTicks = 80, skyAccess = true, structure = ARENA)
	public void monstersFallForAPhantomDouble(GameTestHelper helper) {
		Scene scene = Scene.of(helper);
		var zombie = scene.mob(EntityTypes.ZOMBIE, 8);
		zombie.setTarget(scene.mage);
		scene.raise(Spell.PHANTOM_DOUBLE);
		scene.end(6, () -> check(helper, scene.state().decoy != null && zombie.getTarget() == scene.state().decoy, "it should chase the double"));
	}
}
