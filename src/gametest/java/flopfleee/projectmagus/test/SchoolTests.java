package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.UltimateEntity;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Props;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Ultimates;
import flopfleee.projectmagus.net.MagusNetworking;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Schools: joining and leaving them, what each one gives you, and the four ultimates along with what beats them. */
public class SchoolTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static final class Scene {
		final GameTestHelper helper;
		final ServerPlayer player;
		final Mannequin foe;

		Scene(GameTestHelper helper, School school, double distance) {
			this.helper = helper;
			player = MockPlayers.survival(helper, new Vec3(5.5, 1, 10.5));
			Spellbook book = Spellbook.of(player);
			for (Spell spell : Spell.LEARNABLE) {
				book = book.learn(spell);
			}
			Spellbook.set(player, book);
			School.set(player, school, true);
			foe = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(5.5 + distance, 1, 10.5)), 90, "bone_warden", Component.literal("Morwen"));
			foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
			foe.setHealth(200);
			for (LivingEntity[] pair : new LivingEntity[][] {{player, foe}, {foe, player}}) {
				CasterState state = SpellEngine.state(pair[0]);
				state.forcedTarget = pair[1];
				state.onlyHarms = pair[1];
				state.mana = 100;
			}
			mine().fervour = School.FULL;
		}

		CasterState mine() {
			return SpellEngine.state(player);
		}

		boolean unleash() {
			return SpellEngine.tryCast(player, School.of(player).ultimate, Vec3.ZERO);
		}

		boolean foeCasts(Spell spell) {
			SpellEngine.state(foe).clearCooldowns();
			return SpellEngine.tryCast(foe, spell, Vec3.ZERO);
		}

		/** How much one hit does. */
		float hit(LivingEntity by, LivingEntity who, Spell spell, float damage) {
			who.setInvulnerableTime(0);
			float before = who.getHealth();
			SpellEngine.state(who).comboHits = 0;
			SpellEngine.strike(by, who, by, spell.id(), damage, Vec3.ZERO);
			return before - who.getHealth();
		}

		void end(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				try {
					checks.run();
				} finally {
					helper.getLevel().getServer().getPlayerList().remove(player);
					foe.discard();
				}
				helper.succeed();
			});
		}
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void theFirstSchoolIsFreeAndTheSecondIsNot(GameTestHelper helper) {
		Scene s = new Scene(helper, null, 8);
		s.end(3, () -> {
			s.player.setExperienceLevels(0);
			check(helper, MagusNetworking.enrol(s.player, School.CINDER, true) && School.of(s.player) == School.CINDER, "the first one should be free");
			check(helper, !MagusNetworking.enrol(s.player, School.TIME, true) && School.of(s.player) == School.CINDER, "changing should cost something");
			check(helper, MagusNetworking.enrol(s.player, School.CINDER, false) && !School.robed(s.player) && School.of(s.player) == School.CINDER, "robes should come off for nothing");
			s.player.setExperienceLevels(12);
			s.mine().fervour = 80;
			check(helper, MagusNetworking.enrol(s.player, School.TIME, true) && School.of(s.player) == School.TIME, "ten levels should be enough");
			check(helper, s.player.experienceLevel == 2 && s.mine().fervour == 0, "it should take ten levels and the charge");
		});
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void anUltimateNeedsTheSchoolAndTheCharge(GameTestHelper helper) {
		Scene s = new Scene(helper, School.STREET, 8);
		s.end(3, () -> {
			check(helper, !SpellEngine.tryCast(s.player, Spell.LIGHTS_OUT, Vec3.ZERO), "someone else's ultimate should be out of reach");
			s.mine().fervour = 99;
			check(helper, !s.unleash(), "it has to be full");
			s.mine().inArena = true;
			s.mine().fervour = 100;
			check(helper, !s.unleash(), "they don't belong in a 2D match");
			s.mine().inArena = false;
			check(helper, !Spellbook.of(s.player).learn(Spell.FULL_DECK).knows(Spell.FULL_DECK), "it should never get into the book");
			check(helper, s.unleash(), "it should go when it's full");
		});
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void fightingFillsIt(GameTestHelper helper) {
		Scene s = new Scene(helper, School.TIME, 5);
		s.end(3, () -> {
			s.mine().fervour = 0;
			s.hit(s.player, s.foe, Spell.SOUL_SWARM, 5);
			float dealt = s.mine().fervour;
			s.hit(s.foe, s.player, Spell.SOUL_SWARM, 5);
			float taken = s.mine().fervour - dealt;
			check(helper, dealt > taken && taken > 0, "both should fill it, and hitting more than being hit: " + dealt + " and " + taken);
			check(helper, SpellEngine.state(s.foe).fervour == 0, "nothing should fill for somebody with no school");
		});
	}

	@GameTest(maxTicks = 40, structure = ARENA, skyAccess = true)
	public void theirOwnSpellsAreCheaperAndHitHarder(GameTestHelper helper) {
		Scene s = new Scene(helper, School.TIME, 5);
		helper.runAtTickTime(2, () -> {
			s.mine().mana = 100;
			SpellEngine.tryCast(s.player, Spell.BLINK, new Vec3(0, 0, 1));
			float spent = 100 - s.mine().mana;
			// Its own spell, and one that moves you as well.
			check(helper, Math.abs(spent - Math.round(Spell.BLINK.mana * 0.48F)) <= 1.5F, "Blink should cost them about half, and cost " + spent);
		});
		s.end(30, () -> {
			float own = s.hit(s.player, s.foe, Spell.MOON_CHAKRAM, 5);
			School.set(s.player, null, true);
			float other = s.hit(s.player, s.foe, Spell.MOON_CHAKRAM, 5);
			check(helper, own > other * 1.04F, "their own spells should hit harder: " + own + " and " + other);
		});
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void cinderBurnsAndDoesNotBurn(GameTestHelper helper) {
		Scene s = new Scene(helper, School.CINDER, 5);
		s.end(3, () -> {
			float cold = s.hit(s.player, s.foe, Spell.SOUL_SWARM, 5);
			check(helper, s.foe.isOnFire(), "their spells should set people alight");
			float hot = s.hit(s.player, s.foe, Spell.SOUL_SWARM, 5);
			check(helper, hot > cold * 1.06F, "and hit harder once they are: " + cold + " then " + hot);
			float before = s.player.getHealth();
			s.player.setInvulnerableTime(0);
			s.player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().lava(), 6);
			check(helper, s.player.getHealth() == before, "lava shouldn't hurt them");
			s.hit(s.foe, s.player, Spell.WYRMFIRE, 5);
			check(helper, s.player.getHealth() < before, "but another mage's fire should");
		});
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void shadowPrefersBacks(GameTestHelper helper) {
		Scene s = new Scene(helper, School.SHADOW, 5);
		s.end(3, () -> {
			s.foe.setYRot(90); // looking at them
			float front = s.hit(s.player, s.foe, Spell.SUNSPEAR, 5);
			s.foe.setYRot(-90);
			float back = s.hit(s.player, s.foe, Spell.SUNSPEAR, 5);
			check(helper, back > front * 1.1F, "a back should hurt more than a front: " + back + " and " + front);
		});
	}

	@GameTest(maxTicks = 900, structure = ARENA, skyAccess = true)
	public void streetMagesFindAnotherOne(GameTestHelper helper) {
		Scene s = new Scene(helper, School.STREET, 8);
		s.player.getInventory().add(new ItemStack(Items.SUGAR, 64));
		int[] casts = {0};
		int had = Props.left(s.player, Spell.SALT_CIRCLE);
		int each = Spell.SALT_CIRCLE.totalTicks() + 3;
		for (int i = 0; i < 16; i++) {
			helper.runAtTickTime(2 + i * each, () -> {
				s.mine().clearCooldowns();
				s.mine().mana = 100;
				if (SpellEngine.tryCast(s.player, Spell.SALT_CIRCLE, Vec3.ZERO)) {
					casts[0]++;
				}
			});
		}
		s.end(4 + 16 * each, () -> {
			int used = had - Props.left(s.player, Spell.SALT_CIRCLE);
			check(helper, casts[0] == 16 && used > 1 && used < 16, casts[0] + " circles used enough for " + used);
		});
	}

	@GameTest(maxTicks = 260, structure = ARENA, skyAccess = true)
	public void aLivingFlameGetsBackUp(GameTestHelper helper) {
		Scene s = new Scene(helper, School.CINDER, 1.2);
		helper.runAtTickTime(2, () -> check(helper, s.unleash(), "it should start"));
		float[] foe = {0};
		helper.runAtTickTime(40, () -> {
			check(helper, Ultimates.of(s.player) != null && s.foe.isOnFire() && s.foe.getHealth() < 200, "standing next to them should burn");
			foe[0] = s.foe.getHealth();
			s.player.setInvulnerableTime(0);
			SpellEngine.state(s.player).invulnerable = 0;
			s.player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 500);
			check(helper, s.player.isAlive() && s.player.getHealth() >= 7, "they should have got up again");
			check(helper, s.foe.getHealth() < foe[0] - 3, "and blown up in the process");
		});
		s.end(60, () -> {
			check(helper, Ultimates.of(s.player) == null, "that should have been the end of it");
			SpellEngine.state(s.player).invulnerable = 0;
			s.player.setInvulnerableTime(0);
			s.player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 500);
			check(helper, !s.player.isAlive(), "and it should only work once");
		});
	}

	@GameTest(maxTicks = 120, structure = ARENA, skyAccess = true)
	public void aWavePutsOutALivingFlame(GameTestHelper helper) {
		Scene s = new Scene(helper, School.CINDER, 7);
		s.player.setPos(s.player.position().subtract(0, 1, 0)); // stand-in players hang in the air, and a wave goes under them
		helper.runAtTickTime(2, () -> check(helper, s.unleash(), "it should start"));
		helper.runAtTickTime(28, () -> {
			check(helper, Ultimates.of(s.player) != null, "it should be going");
			check(helper, s.foeCasts(Spell.TIDEBREAKER), "the wave should start");
		});
		s.end(80, () -> check(helper, Ultimates.of(s.player) == null, "a wave over the head should put them out"));
	}

	@GameTest(maxTicks = 120, structure = ARENA, skyAccess = true)
	public void nobodySeesThemWithTheLightsOut(GameTestHelper helper) {
		Scene s = new Scene(helper, School.SHADOW, 6);
		helper.runAtTickTime(2, () -> check(helper, s.unleash(), "it should start"));
		helper.runAtTickTime(40, () -> {
			check(helper, Ultimates.hidden(s.player, s.foe), "they should be hidden");
			s.hit(s.foe, s.player, Spell.SOUL_SWARM, 4);
		});
		helper.runAtTickTime(43, () -> check(helper, !Ultimates.hidden(s.player, s.foe), "hitting them should give them away"));
		helper.runAtTickTime(80, () -> {
			check(helper, Ultimates.hidden(s.player, s.foe), "and then they should be gone again");
			check(helper, s.foeCasts(Spell.DAWNFLARE), "the light should start");
		});
		s.end(80 + Spell.DAWNFLARE.windup + 6, () -> check(helper, Ultimates.of(s.player) == null, "Dawnflare should turn the lights back on"));
	}

	@GameTest(maxTicks = 220, structure = ARENA, skyAccess = true)
	public void aStolenHourIsTakenFromSomebody(GameTestHelper helper) {
		Scene s = new Scene(helper, School.TIME, 6);
		helper.runAtTickTime(2, () -> check(helper, s.unleash(), "it should start"));
		int slot = Spell.SUNSPEAR.ordinal();
		helper.runAtTickTime(30, () -> {
			s.mine().cooldowns[slot] = 200;
			SpellEngine.state(s.foe).cooldowns[slot] = 200;
		});
		helper.runAtTickTime(70, () -> {
			int mine = s.mine().cooldowns[slot];
			int theirs = SpellEngine.state(s.foe).cooldowns[slot];
			check(helper, mine < 60, "forty ticks should have been worth a hundred and sixty, but " + mine + " are left");
			check(helper, theirs > 170, "and the other mage's should hardly have moved: " + theirs);
			check(helper, s.player.hasEffect(MobEffects.SPEED) && s.foe.hasEffect(MobEffects.SLOWNESS), "one should be quick and the other slow");
		});
		s.end(2 + 18 + UltimateEntity.lasts(Spell.STOLEN_HOUR) + 24, () -> check(helper, Ultimates.of(s.player) == null, "it should run out"));
	}

	@GameTest(maxTicks = 260, structure = ARENA, skyAccess = true)
	public void aFullDeckFindsItsOwnWay(GameTestHelper helper) {
		Scene s = new Scene(helper, School.STREET, 8);
		helper.runAtTickTime(2, () -> check(helper, s.unleash(), "it should start"));
		helper.runAtTickTime(30, () -> {
			check(helper, Ultimates.of(s.player) != null && Ultimates.of(s.player).power() > 15, "there should be cards left");
			s.player.setYRot(90); // looking away
			SpellEngine.tryCast(s.player, Spell.GALE_BURST, Vec3.ZERO);
		});
		helper.runAtTickTime(75, () -> check(helper, s.foe.getHealth() < 196, "casting anything should have thrown some, and they should have hit: " + s.foe.getHealth()));
		s.end(250, () -> check(helper, Ultimates.of(s.player) == null && s.foe.getHealth() < 180, "the whole pack should have gone: " + s.foe.getHealth()));
	}

	@GameTest(maxTicks = 120, structure = ARENA, skyAccess = true)
	public void hittingThemStopsItAndCostsHalf(GameTestHelper helper) {
		Scene s = new Scene(helper, School.TIME, 5);
		helper.runAtTickTime(2, () -> check(helper, s.unleash(), "it should start"));
		helper.runAtTickTime(8, () -> SpellEngine.interrupt(s.mine(), 10));
		s.end(40, () -> {
			check(helper, Ultimates.of(s.player) == null, "it shouldn't have happened");
			check(helper, s.mine().fervour >= 50 && s.mine().fervour < 60, "half of it should be left, not " + s.mine().fervour);
		});
	}
}
