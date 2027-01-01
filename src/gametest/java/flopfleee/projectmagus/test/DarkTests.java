package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.DarkEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.PropEntity;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Pact;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Shades;
import flopfleee.projectmagus.magic.Sin;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.ritual.BloodCircleEntity;
import flopfleee.projectmagus.ritual.Rite;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.phys.Vec3;

/** The dark arts: what each pact, each sin and each dark spell does for you, what it does to you, and how to be rid of them. */
public class DarkTests {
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

		Scene(GameTestHelper helper, double distance) {
			this.helper = helper;
			player = MockPlayers.survival(helper, new Vec3(5.5, 1, 10.5));
			player.setPos(player.position().subtract(0, 1, 0)); // stand-in players don't fall, so put this one on the floor
			Spellbook book = Spellbook.of(player);
			for (Spell spell : Spell.LEARNABLE) {
				book = book.learn(spell);
			}
			for (Spell spell : Spell.ALL) {
				book = book.corrupt(spell);
			}
			Spellbook.set(player, book);
			foe = DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(5.5 + distance, 1, 10.5)), 90, "bone_warden", Component.literal("Morwen"));
			foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
			foe.setHealth(200);
			for (LivingEntity[] pair : new LivingEntity[][] {{player, foe}, {foe, player}}) {
				CasterState state = SpellEngine.state(pair[0]);
				state.forcedTarget = pair[1];
				state.onlyHarms = pair[1];
				state.mana = 100;
			}
		}

		CasterState mine() {
			return SpellEngine.state(player);
		}

		void swear(Pact pact) {
			Damnation.set(player, Damnation.of(player).swear(pact));
		}

		void commit(Sin... sins) {
			for (Sin sin : sins) {
				Damnation.set(player, Damnation.of(player).commit(sin));
			}
		}

		boolean cast(Spell spell) {
			mine().clearCooldowns();
			mine().mana = 100;
			return SpellEngine.tryCast(player, spell, Vec3.ZERO);
		}

		boolean foeCasts(Spell spell) {
			SpellEngine.state(foe).clearCooldowns();
			SpellEngine.state(foe).mana = 100;
			return SpellEngine.tryCast(foe, spell, Vec3.ZERO);
		}

		float hit(LivingEntity by, LivingEntity who, String type, float damage) {
			who.setInvulnerableTime(0);
			SpellEngine.state(who).comboHits = 0;
			float before = who.getHealth();
			SpellEngine.strike(by, who, by, type, damage, Vec3.ZERO);
			return before - who.getHealth();
		}

		void at(int tick, Runnable action) {
			helper.runAtTickTime(tick, action);
		}

		void end(int tick, Runnable checks) {
			helper.runAtTickTime(tick, () -> {
				try {
					checks.run();
				} finally {
					for (Mannequin body : helper.getLevel().getEntitiesOfClass(Mannequin.class, player.getBoundingBox().inflate(24), Shades::isOne)) {
						Shades.vanish(body);
					}
					helper.getLevel().getServer().getPlayerList().remove(player);
					foe.discard();
				}
				helper.succeed();
			});
		}
	}

	// ---------------------------------------------------------------- the ritual

	private static BloodCircleEntity circle(Scene s) {
		BlockPos middle = s.player.blockPosition();
		for (int[] at : BloodCircleEntity.POINTS) {
			s.helper.getLevel().setBlockAndUpdate(middle.offset(at[0], 0, at[1]), Blocks.DYED_CANDLE.pick(DyeColor.BLACK).defaultBlockState().setValue(CandleBlock.LIT, true));
		}
		BloodCircleEntity circle = new BloodCircleEntity(s.helper.getLevel(), s.player, middle);
		s.helper.getLevel().addFreshEntity(circle);
		return circle;
	}

	@GameTest(maxTicks = 360, structure = ARENA, skyAccess = true)
	public void theRitualTakesItsPriceAndKeepsItsWord(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		BloodCircleEntity[] circle = {null};
		s.at(2, () -> {
			circle[0] = circle(s);
			s.player.setExperienceLevels(9);
			check(helper, "price".equals(circle[0].begin(s.player, Rite.BLOOD)), "nine levels shouldn't be enough");
			check(helper, "closed".equals(circle[0].begin(s.player, Rite.CLEANSING)), "there is nothing to cleanse yet");
			s.player.setExperienceLevels(12);
			check(helper, circle[0].begin(s.player, Rite.BLOOD) == null, "it should begin");
			check(helper, s.player.experienceLevel == 2, "it should take ten levels");
		});
		s.at(200, () -> check(helper, s.player.getHealth() < 18 && s.player.isAlive(), "it should be bleeding them: " + s.player.getHealth()));
		s.end(2 + BloodCircleEntity.LENGTH + 30, () -> {
			Damnation now = Damnation.of(s.player);
			check(helper, now.swore(Pact.BLOOD) && now.corruption() == 12, "the pact should be made, with corruption " + now.corruption());
			check(helper, s.player.getMaxHealth() == 14, "it should cost three hearts, leaving " + s.player.getMaxHealth());
			check(helper, Spellbook.of(s.player).knows(Spell.BLOOD_PUPPET), "the first pact comes with a spell");
			check(helper, s.helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, s.player.getBoundingBox().inflate(6)).stream().anyMatch(i -> i.getItem().is(MagusItems.HELL_SHARD)) || s.player.getInventory().countItem(MagusItems.HELL_SHARD) > 0, "and with shards");
		});
	}

	@GameTest(maxTicks = 100, structure = ARENA, skyAccess = true)
	public void oneCandleStopsIt(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		BloodCircleEntity[] circle = {null};
		s.at(2, () -> {
			circle[0] = circle(s);
			s.player.setExperienceLevels(30);
			check(helper, circle[0].begin(s.player, Rite.OPEN_EYE) != null, "it wants an eye as well as levels");
			check(helper, circle[0].begin(s.player, Rite.TITHE) == null, "it should begin");
		});
		s.at(40, () -> {
			check(helper, circle[0].stage() == BloodCircleEntity.RUNNING, "it should be going");
			int[] at = BloodCircleEntity.POINTS[3];
			helper.getLevel().setBlockAndUpdate(circle[0].blockPosition().offset(at[0], 0, at[1]), Blocks.AIR.defaultBlockState());
		});
		s.end(50, () -> {
			check(helper, circle[0].stage() == BloodCircleEntity.BROKEN, "one missing candle should end it");
			check(helper, s.player.experienceLevel == 22 && !Damnation.of(s.player).touched(), "and it should keep what it was given");
		});
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void threePactsAndNoMore(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		s.end(3, () -> {
			for (Pact pact : Pact.ALL) {
				s.swear(pact);
			}
			check(helper, Damnation.of(s.player).pacts().size() == 3, "there should only be room for three");
			check(helper, !Rite.OPEN_EYE.open(s.player), "the circle shouldn't offer a fourth");
			s.commit(Sin.LONG_BURN, Sin.LONG_ARM);
			check(helper, !Damnation.of(s.player).owns(Sin.LONG_ARM), "a branch has to be climbed in order");
			Damnation.cleanse(s.player);
			check(helper, !Damnation.of(s.player).touched() && !Spellbook.of(s.player).knows(Spell.FLAY) && Spellbook.of(s.player).knows(Spell.BLINK), "cleansing should take the dark arts and nothing else");
		});
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void shardsBuyThingsOnce(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		s.end(3, () -> {
			s.player.getInventory().add(new ItemStack(MagusItems.HELL_SHARD, 4));
			check(helper, !Damnation.spend(s.player, Sin.SPITE), "there is no page to buy from before the first ritual");
			Damnation.set(s.player, Damnation.NONE.stained(4));
			check(helper, Damnation.spend(s.player, Sin.SPITE) && Damnation.spend(s.player, Sin.FURY), "four shards should buy the first two");
			check(helper, s.player.getInventory().countItem(MagusItems.HELL_SHARD) == 1, "for three shards");
			check(helper, !Damnation.spend(s.player, Sin.NOTHING_LEFT) && !Damnation.spend(s.player, Sin.FURY), "and one more shouldn't buy the third, or the second again");
			check(helper, Damnation.of(s.player).stain() == 4 + 3 * Sin.STAIN, "every shard should leave a mark");
		});
	}

	// ---------------------------------------------------------------- pacts

	@GameTest(maxTicks = 60, structure = ARENA, skyAccess = true)
	public void bloodPaysAndBloodHits(GameTestHelper helper) {
		Scene s = new Scene(helper, 6);
		s.swear(Pact.BLOOD);
		s.at(25, () -> {
			check(helper, s.player.getMaxHealth() == 14, "three hearts should be gone");
			s.player.setHealth(14);
			float full = s.hit(s.player, s.foe, "sunspear", 5);
			s.player.setHealth(4);
			float low = s.hit(s.player, s.foe, "sunspear", 5);
			check(helper, low > full * 1.2F, "less blood should mean harder hits: " + full + " then " + low);
			s.player.setHealth(14);
			s.mine().clearCooldowns();
			s.mine().mana = 0;
			check(helper, SpellEngine.tryCast(s.player, Spell.EMBER_LASH, Vec3.ZERO) && s.player.getHealth() < 14, "with no mana, it should come out of them");
		});
		s.end(30, () -> {
		});
	}

	@GameTest(maxTicks = 80, structure = ARENA, skyAccess = true)
	public void aHollowHeartRefusesOnce(GameTestHelper helper) {
		Scene s = new Scene(helper, 6);
		s.swear(Pact.HOLLOW_HEART);
		s.at(3, () -> {
			s.player.setHealth(10);
			s.player.heal(4);
			check(helper, s.player.getHealth() == 12, "healing should be halved, not " + s.player.getHealth());
			s.player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 100);
			check(helper, s.player.isAlive() && s.player.getHealth() == 5, "it should have refused");
		});
		s.end(40, () -> {
			s.player.setInvulnerableTime(0);
			s.player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 100);
			check(helper, !s.player.isAlive(), "but not twice");
		});
	}

	@GameTest(maxTicks = 100, structure = ARENA, skyAccess = true)
	public void theShadowCastsItToo(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		Mannequin[] body = {null};
		s.at(3, () -> {
			body[0] = Shades.copy(s.mine(), Spell.SUNSPEAR, false);
			check(helper, body[0] != null && SpellEngine.state(body[0]).casting == Spell.SUNSPEAR, "it should be casting");
			check(helper, !SpellEngine.canHarm(s.player, body[0]), "it is on their side");
		});
		s.at(40, () -> {
			check(helper, s.foe.getHealth() < 200, "its spear should have landed");
			Mannequin turned = Shades.copy(s.mine(), Spell.SUNSPEAR, true);
			check(helper, SpellEngine.canHarm(turned, s.player) && !SpellEngine.canHarm(turned, s.foe), "unless it isn't");
			turned.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1);
			check(helper, turned.isRemoved(), "one hit should be enough for it");
		});
		s.end(60, () -> check(helper, body[0].isRemoved(), "it shouldn't hang about"));
	}

	@GameTest(maxTicks = 60, structure = ARENA, skyAccess = true)
	public void aBorrowedNameTakesASpellAndGivesYoursAway(GameTestHelper helper) {
		Scene s = new Scene(helper, 6);
		s.at(2, () -> {
			s.swear(Pact.BORROWED_NAME);
			Spellbook.set(s.player, Spellbook.of(s.player).forget(Spell.VOID_STAR));
			check(helper, s.foeCasts(Spell.VOID_STAR), "they should have something to steal");
		});
		s.at(8, () -> {
			SpellEngine.interrupt(SpellEngine.state(s.foe), 2);
			s.foeCasts(Spell.TRUE_NAME);
		});
		s.at(34, () -> check(helper, s.mine().hush > 26, "any tag should have their name on it: " + s.mine().hush));
		s.end(40, () -> {
			SpellEngine.state(s.foe).lastCast = Spell.VOID_STAR;
			s.foe.setHealth(1);
			s.hit(s.player, s.foe, "sunspear", 20);
			check(helper, !s.foe.isAlive() && Spellbook.of(s.player).knows(Spell.VOID_STAR), "it should be theirs now");
		});
	}

	@GameTest(maxTicks = 40, structure = ARENA, skyAccess = true)
	public void anOpenEyeIsSeenByEveryone(GameTestHelper helper) {
		Scene s = new Scene(helper, 6);
		s.swear(Pact.OPEN_EYE);
		s.end(25, () -> check(helper, s.player.hasEffect(MobEffects.GLOWING), "they should be glowing"));
	}

	// ---------------------------------------------------------------- shards

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void gluttonyMakesTheBeamLongerAndHotter(GameTestHelper helper) {
		Scene s = new Scene(helper, 12);
		s.player.setYRot(-90);
		s.player.setXRot(4);
		s.commit(Sin.LONG_BURN, Sin.FAR_BURN);
		int start = 3;
		s.at(start, () -> {
			s.player.igniteForSeconds(5);
			s.player.setHealth(20);
			check(helper, s.cast(Spell.FIRE_EATER), "it should start");
		});
		int usual = start + Spell.FIRE_EATER.windup + Spell.FIRE_EATER.active;
		s.at(usual + 20, () -> {
			PropEntity beam = helper.getLevel().getEntitiesOfClass(PropEntity.class, s.player.getBoundingBox().inflate(4)).stream().filter(e -> e.spell() == Spell.FIRE_EATER && e.getOwner() == s.player).findFirst().orElse(null);
			check(helper, beam != null && beam.isLive(), "it should still be going, long after it used to stop");
			check(helper, beam.end().distanceTo(beam.position()) > 60 || beam.end().y < helper.absoluteVec(Vec3.ZERO).y, "and reach further: " + beam.end().distanceTo(beam.position()));
			check(helper, s.player.getHealth() < 19, "and burn the person it comes out of: " + s.player.getHealth());
		});
		s.end(usual + Spell.FIRE_EATER.active + 12, () -> check(helper, s.mine().inRecovery() || s.mine().casting == null, "but it should stop in the end"));
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void aLongArmReachesTheFire(GameTestHelper helper) {
		Scene s = new Scene(helper, 9);
		s.end(3, () -> {
			helper.getLevel().setBlockAndUpdate(s.player.blockPosition().offset(6, 0, 0), Blocks.CAMPFIRE.defaultBlockState());
			check(helper, !s.cast(Spell.FIRE_EATER), "that is too far for most people");
			s.commit(Sin.LONG_BURN, Sin.FAR_BURN, Sin.LONG_ARM);
			check(helper, s.cast(Spell.FIRE_EATER), "but not for them");
		});
	}

	@GameTest(maxTicks = 40, structure = ARENA, skyAccess = true)
	public void wrathShortensTheWard(GameTestHelper helper) {
		Scene s = new Scene(helper, 4);
		s.player.setYRot(-90);
		int late = Spell.MIRROR_WARD.active - 2;
		s.at(2, () -> s.cast(Spell.MIRROR_WARD));
		s.at(2 + late, () -> {
			check(helper, flopfleee.projectmagus.magic.Wards.isParrying(s.player, s.foe.getEyePosition()), "an ordinary ward should still be up");
			s.commit(Sin.SPITE, Sin.FURY, Sin.NOTHING_LEFT);
			check(helper, !flopfleee.projectmagus.magic.Wards.isParrying(s.player, s.foe.getEyePosition()), "an angry one shouldn't");
		});
		s.end(20, () -> {
			s.player.setHealth(6);
			s.cast(Spell.UNMAKING);
			s.hit(s.foe, s.player, "ember_lash", 3.2F);
			check(helper, s.mine().casting == Spell.UNMAKING, "with nothing left to lose, nothing should stop them");
		});
	}

	@GameTest(maxTicks = 20, structure = ARENA, skyAccess = true)
	public void greedTakesAndPrideCharges(GameTestHelper helper) {
		Scene s = new Scene(helper, 4);
		s.end(3, () -> {
			s.commit(Sin.HARVEST, Sin.MORE, Sin.LEECH);
			SpellEngine.state(s.foe).mana = 50;
			s.mine().mana = 10;
			s.hit(s.player, s.foe, "sunspear", 3);
			check(helper, SpellEngine.state(s.foe).mana == 46 && s.mine().mana >= 14, "a hit should move mana across");
			School.set(s.player, School.TIME, true);
			s.mine().fervour = 0;
			float plain = s.hit(s.player, s.foe, "soul_swarm", 4);
			float before = s.mine().fervour / plain;
			s.commit(Sin.VANITY);
			s.mine().fervour = 0;
			float proud = s.hit(s.player, s.foe, "soul_swarm", 4);
			check(helper, s.mine().fervour / proud > before * 1.2F, "pride should fill it faster");
			s.mine().cooldowns[Spell.BLINK.ordinal()] = 300;
			s.mine().mana = 5;
			s.foe.setHealth(1);
			s.hit(s.player, s.foe, "sunspear", 20);
			check(helper, s.mine().cooldowns[Spell.BLINK.ordinal()] == 0 && s.mine().mana >= 45, "a kill should pay");
		});
	}

	// ---------------------------------------------------------------- the spells

	@GameTest(maxTicks = 160, structure = ARENA, skyAccess = true)
	public void hittingTheSoulHurtsTheBody(GameTestHelper helper) {
		Scene s = new Scene(helper, 4);
		Mannequin[] soul = {null};
		s.at(2, () -> check(helper, s.cast(Spell.FLAY), "it should start"));
		s.at(2 + Spell.FLAY.windup + 4, () -> {
			soul[0] = helper.getLevel().getEntitiesOfClass(Mannequin.class, s.foe.getBoundingBox().inflate(6), Shades::isOne).stream().findFirst().orElse(null);
			check(helper, soul[0] != null, "there should be a soul standing there");
			s.foe.setInvulnerableTime(0);
			float before = s.foe.getHealth();
			SpellEngine.strike(s.player, soul[0], s.player, "sunspear", 5, Vec3.ZERO);
			check(helper, s.foe.getHealth() < before - 3, "hitting it should hurt them: " + before + " to " + s.foe.getHealth());
		});
		s.at(45, () -> s.foe.setPos(soul[0].position()));
		s.end(52, () -> check(helper, soul[0].isRemoved(), "walking back into it should end it"));
	}

	@GameTest(maxTicks = 80, structure = ARENA, skyAccess = true)
	public void aMirrorTurnsFlayRound(GameTestHelper helper) {
		Scene s = new Scene(helper, 4);
		s.at(2, () -> s.cast(Spell.FLAY));
		s.at(2 + Spell.FLAY.windup - 4, () -> s.foeCasts(Spell.MIRROR_WARD));
		s.end(40, () -> check(helper, s.foe.getHealth() == 200 && s.player.getHealth() < 20, "it should have gone back: " + s.player.getHealth()));
	}

	@GameTest(maxTicks = 80, structure = ARENA, skyAccess = true)
	public void aPuppetUsesItsOwnSpell(GameTestHelper helper) {
		Scene s = new Scene(helper, 6);
		s.at(2, () -> {
			SpellEngine.state(s.foe).lastCast = Spell.SUNSPEAR;
			check(helper, s.cast(Spell.BLOOD_PUPPET), "it should start");
		});
		s.end(2 + Spell.BLOOD_PUPPET.windup + DarkEntity.STRINGS + 8, () -> {
			check(helper, s.foe.getHealth() < 194, "it should have hurt: " + s.foe.getHealth());
			check(helper, SpellEngine.state(s.foe).cooldowns[Spell.SUNSPEAR.ordinal()] > 60, "and used up their spell");
		});
	}

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void theDeadGetUpAndFight(GameTestHelper helper) {
		Scene s = new Scene(helper, 6);
		s.at(2, () -> check(helper, s.cast(Spell.BLACK_MASS), "it should start"));
		float[] before = {0};
		s.at(40, () -> {
			var pig = EntityTypes.PIG.spawn(helper.getLevel(), s.foe.blockPosition().offset(-1, 0, 1), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			pig.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 100);
			check(helper, helper.getLevel().getEntitiesOfClass(Mannequin.class, s.foe.getBoundingBox().inflate(6), Shades::isOne).size() == 1, "something should have got up");
			helper.getLevel().getEntitiesOfClass(DarkEntity.class, s.foe.getBoundingBox().inflate(8)).forEach(DarkEntity::purge); // so that only the dead are hitting them
			before[0] = s.foe.getHealth();
		});
		s.end(150, () -> check(helper, s.foe.getHealth() < before[0] - 4, "and gone for the other mage: " + before[0] + " to " + s.foe.getHealth()));
	}

	@GameTest(maxTicks = 120, structure = ARENA, skyAccess = true)
	public void whatIsEatenComesBackUp(GameTestHelper helper) {
		Scene s = new Scene(helper, 8);
		s.player.setYRot(-90);
		s.at(2, () -> s.foeCasts(Spell.SUNSPEAR));
		s.at(2 + Spell.SUNSPEAR.windup - 2, () -> {
			s.player.setHealth(10);
			check(helper, s.cast(Spell.DEVOUR), "it should open");
		});
		s.at(26, () -> check(helper, s.mine().devoured == Spell.SUNSPEAR && s.player.getHealth() == 14, "it should have gone down, and done them good: " + s.mine().devoured + " " + s.player.getHealth()));
		s.at(50, () -> check(helper, s.cast(Spell.DEVOUR) && s.mine().casting == Spell.SUNSPEAR && s.mine().devoured == null, "and it should come back up"));
		s.end(80, () -> check(helper, s.foe.getHealth() < 200, "and land"));
	}

	@GameTest(maxTicks = 80, structure = ARENA, skyAccess = true)
	public void lastRitesTakeHalfOfBoth(GameTestHelper helper) {
		Scene s = new Scene(helper, 6);
		s.foe.setHealth(40);
		s.at(2, () -> {
			s.player.setHealth(16);
			check(helper, s.cast(Spell.LAST_RITES), "it should start");
		});
		s.end(2 + Spell.LAST_RITES.windup + 4, () -> {
			check(helper, Math.abs(s.foe.getHealth() - 20) < 0.5F, "half of forty is twenty, not " + s.foe.getHealth());
			check(helper, Math.abs(s.player.getHealth() - 8) < 0.7F, "and half of sixteen is eight, not " + s.player.getHealth());
		});
	}

	/** A parry ends the spell halfway through the crowd it was thrown at, which used to take the whole server with it. */
	@GameTest(maxTicks = 60, structure = ARENA, skyAccess = true)
	public void inkThrownAtACrowdSurvivesAParry(GameTestHelper helper) {
		Scene s = new Scene(helper, 4);
		java.util.List<Mannequin> crowd = new java.util.ArrayList<>();
		for (int i = -2; i <= 2; i++) {
			crowd.add(DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(9.3, 1, 10.5 + i * 0.3)), 90, "bone_warden", Component.literal("One of many")));
		}
		s.mine().onlyHarms = null;
		s.player.getInventory().add(new ItemStack(net.minecraft.world.item.Items.INK_SAC, 4));
		s.at(6, () -> check(helper, s.foeCasts(Spell.MIRROR_WARD), "one of them should put up a ward"));
		s.at(7, () -> check(helper, s.cast(Spell.SPILT_INK), "and then the ink"));
		s.end(7 + Spell.SPILT_INK.windup + 10, () -> crowd.forEach(Mannequin::discard));
	}

	@GameTest(maxTicks = 40, structure = ARENA, skyAccess = true)
	public void corruptionBitesBack(GameTestHelper helper) {
		Scene s = new Scene(helper, 5);
		s.end(5, () -> {
			float clean = s.hit(s.foe, s.player, "dawnflare", 1);
			Damnation.set(s.player, Damnation.NONE.stained(80));
			s.player.setHealth(20);
			float dirty = s.hit(s.foe, s.player, "dawnflare", 1);
			check(helper, dirty > clean * 2.5F, "light should hurt them more: " + clean + " and " + dirty);
			s.player.setHealth(20);
			for (int i = 0; i < 4; i++) {
				if (s.mine().casting != null) {
					SpellEngine.interrupt(s.mine(), 0);
				}
				s.mine().stagger = 0;
				s.cast(Spell.DEVOUR);
			}
			check(helper, flopfleee.projectmagus.hell.Hell.of(s.player) != null, "going over the edge should bring something up after them, at " + Damnation.of(s.player).corruption());
			flopfleee.projectmagus.hell.Hell.release(s.player);
			s.mine().inArena = true;
			SpellEngine.interrupt(s.mine(), 0);
			s.mine().stagger = 0;
			check(helper, !s.cast(Spell.DEVOUR), "none of it belongs in a 2D match");
			s.mine().inArena = false;
		});
	}

	@GameTest(maxTicks = 40, structure = ARENA, skyAccess = true)
	public void everythingComesToAHundredAndNotBefore(GameTestHelper helper) {
		Scene s = new Scene(helper, 5);
		s.end(5, () -> {
			s.player.getInventory().add(new ItemStack(MagusItems.HELL_SHARD, 40));
			Damnation.promise(s.player, Pact.BLOOD);
			Damnation.promise(s.player, Pact.SECOND_SHADOW);
			Damnation.promise(s.player, Pact.BORROWED_NAME);
			s.player.setHealth(14);
			for (Sin sin : Sin.ALL) {
				check(helper, flopfleee.projectmagus.hell.Hell.of(s.player) == null, "nothing should come before the last of it");
				check(helper, Damnation.spend(s.player, sin), "forty shards should buy all of it, " + sin + " included");
			}
			check(helper, Damnation.of(s.player).corruption() == 100, "all of it should come to a hundred, not " + Damnation.of(s.player).corruption());
			check(helper, flopfleee.projectmagus.hell.Hell.release(s.player), "and something should have come for them");
		});
	}
}
