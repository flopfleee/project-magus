package flopfleee.projectmagus.test;

import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.entity.HolyEntity;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Grace;
import flopfleee.projectmagus.magic.Pact;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Vow;
import flopfleee.projectmagus.ritual.DawnCircleEntity;
import flopfleee.projectmagus.ritual.DawnRite;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.phys.Vec3;

/** Vows: what they give, how they break, who can have them, and the spells that come with them. */
public class LightTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean ok, String message) {
		helper.assertTrue(ok, message);
	}

	private static Mannequin mage(GameTestHelper helper, double x, float yaw) {
		return DuelManager.spawnMage(helper.getLevel(), helper.absoluteVec(new Vec3(x, 1, 10.5)), yaw, "storm_caller", Component.literal("Mage"));
	}

	private static void sworn(LivingEntity mage, Vow... vows) {
		Grace.set(mage, new Grace(Arrays.stream(vows).map(Vow::id).toList(), List.of(), 40, false));
	}

	/** Two of them, facing each other, the first with some vows. */
	private static Mannequin[] pair(GameTestHelper helper, double apart, Vow... vows) {
		Mannequin a = mage(helper, 6.5, -90);
		Mannequin b = mage(helper, 6.5 + apart, 90);
		SpellEngine.state(a).forcedTarget = b;
		SpellEngine.state(b).forcedTarget = a;
		sworn(a, vows);
		return new Mannequin[] {a, b};
	}

	private static void end(GameTestHelper helper, Mannequin[] mages) {
		for (Mannequin mage : mages) {
			mage.discard();
		}
		helper.succeed();
	}

	private static ServerPlayer player(GameTestHelper helper) {
		ServerPlayer player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
		Spellbook.set(player, Spellbook.of(player).learn(Spell.EMBER_LASH));
		return player;
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
		helper.succeed();
	}

	@GameTest(maxTicks = 120, structure = ARENA)
	public void honourHitsHarderFromTheFront(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 3, Vow.HONOUR);
		helper.runAtTickTime(2, () -> {
			SpellEngine.strike(m[0], m[1], m[0], "ember_lash", 5, Vec3.ZERO);
			check(helper, Math.abs(20 - m[1].getHealth() - 6) < 0.05, "should do 6, not " + (20 - m[1].getHealth()));
			check(helper, Grace.of(m[0]).keeps(Vow.HONOUR), "nothing wrong with that");
		});
		helper.runAtTickTime(4, () -> end(helper, m));
	}

	@GameTest(maxTicks = 120, structure = ARENA)
	public void honourBreaksOnTheSecondStab(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 3, Vow.HONOUR);
		m[1].setYRot(-90);
		m[1].setYHeadRot(-90);
		helper.runAtTickTime(2, () -> {
			SpellEngine.strike(m[0], m[1], m[0], "ember_lash", 2, Vec3.ZERO);
			check(helper, Math.abs(20 - m[1].getHealth() - 2) < 0.05, "no reward for that");
			check(helper, Grace.of(m[0]).keeps(Vow.HONOUR), "the first is only a warning");
		});
		helper.runAtTickTime(40, () -> {
			SpellEngine.strike(m[0], m[1], m[0], "ember_lash", 2, Vec3.ZERO);
			check(helper, Grace.of(m[0]).broke(Vow.HONOUR), "the second breaks it");
			check(helper, Math.abs(Grace.of(m[0]).grace() - 25) < 0.5, "and costs 15, leaving 25, not " + Grace.of(m[0]).grace());
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 160, structure = ARENA)
	public void mercyIsRewarded(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 3, Vow.MERCY);
		m[0].setHealth(8);
		m[1].setHealth(6);
		helper.runAtTickTime(2, () -> {
			SpellEngine.strike(m[0], m[1], m[0], "ember_lash", 2, Vec3.ZERO);
			check(helper, SpellEngine.state(m[1]).stagger > 15, "that should bring them to their knees");
			check(helper, !helper.getEntities(MagusEntities.HOLY).isEmpty(), "where everybody can see it");
		});
		helper.runAtTickTime(60, () -> {
			check(helper, m[0].getHealth() >= 13.9, "sparing them should heal, but it is " + m[0].getHealth());
			check(helper, Grace.of(m[0]).grace() >= 44, "and be worth some Grace, not " + Grace.of(m[0]).grace());
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 160, structure = ARENA)
	public void mercyForgottenIsBroken(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 3, Vow.MERCY);
		m[1].setHealth(6);
		helper.runAtTickTime(2, () -> SpellEngine.strike(m[0], m[1], m[0], "ember_lash", 2, Vec3.ZERO));
		helper.runAtTickTime(20, () -> SpellEngine.strike(m[0], m[1], m[0], "ember_lash", 1, Vec3.ZERO));
		helper.runAtTickTime(22, () -> {
			check(helper, Grace.of(m[0]).broke(Vow.MERCY), "hitting somebody on their knees should break it");
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 160, structure = ARENA)
	public void courageStandsAndDoesntRun(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 3, Vow.COURAGE);
		helper.runAtTickTime(2, () -> {
			SpellEngine.stagger(m[0], 20);
			SpellEngine.stagger(m[1], 20);
			check(helper, SpellEngine.state(m[0]).stagger == 13 && SpellEngine.state(m[1]).stagger == 20, "should be a third less, not " + SpellEngine.state(m[0]).stagger);
			SpellEngine.strike(m[0], m[1], m[0], "ember_lash", 1, Vec3.ZERO);
		});
		helper.runAtTickTime(20, () -> {
			m[0].setPos(m[0].position().add(-30, 20, 0));
			m[0].setDeltaMovement(-0.4, 0, 0);
		});
		helper.runAtTickTime(24, () -> {
			check(helper, Grace.of(m[0]).broke(Vow.COURAGE), "thirty blocks is running");
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 160, structure = ARENA)
	public void beingLeftIsntRunning(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 3, Vow.COURAGE);
		helper.runAtTickTime(2, () -> SpellEngine.strike(m[0], m[1], m[0], "ember_lash", 1, Vec3.ZERO));
		helper.runAtTickTime(20, () -> {
			m[1].setPos(m[1].position().add(30, 20, 0));
			m[1].setDeltaMovement(0.4, 0, 0);
		});
		helper.runAtTickTime(24, () -> {
			check(helper, Grace.of(m[0]).keeps(Vow.COURAGE), "it was the other one who ran");
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 300, structure = ARENA)
	public void silenceHatesRepetition(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 9, Vow.SILENCE);
		helper.runAtTickTime(2, () -> {
			check(helper, SpellEngine.tryCast(m[0], Spell.MOON_CHAKRAM, Vec3.ZERO), "should cast");
			check(helper, SpellEngine.state(m[0]).cooldowns[Spell.MOON_CHAKRAM.ordinal()] == Math.round(Spell.MOON_CHAKRAM.cooldown * 0.8F), "ready 20% sooner");
		});
		for (int i = 1; i <= 2; i++) {
			int time = i;
			helper.runAtTickTime(2 + i * 60, () -> {
				SpellEngine.state(m[0]).clearCooldowns();
				check(helper, SpellEngine.tryCast(m[0], Spell.MOON_CHAKRAM, Vec3.ZERO), "should cast again");
				check(helper, Grace.of(m[0]).keeps(Vow.SILENCE) == (time == 1), "time " + time);
			});
		}
		helper.runAtTickTime(126, () -> end(helper, m));
	}

	@GameTest(maxTicks = 400, structure = ARENA)
	public void povertyCarriesNothing(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.runAtTickTime(2, () -> {
			SpellEngine.renew(player);
			float before = SpellEngine.state(player).maxMana;
			check(helper, Grace.swear(player, Vow.POVERTY), "should be able to");
			SpellEngine.renew(player);
			check(helper, SpellEngine.state(player).maxMana > before + 59, "60 more mana, and the spell it came with");
			check(helper, Spellbook.of(player).knows(Spell.OPEN_HANDS), "it comes with a spell");
			player.getInventory().add(new ItemStack(MagusItems.RELICS.get(Spell.COLOSSUS)));
		});
		helper.runAtTickTime(80, () -> check(helper, Grace.of(player).keeps(Vow.POVERTY), "there is time to put it down"));
		helper.runAtTickTime(260, () -> {
			check(helper, Grace.of(player).broke(Vow.POVERTY), "but not for ever");
			check(helper, !SpellEngine.tryCast(player, Spell.OPEN_HANDS, Vec3.ZERO), "and the spell goes dark with it");
			leave(helper, player);
		});
	}

	@GameTest(maxTicks = 20, structure = ARENA)
	public void nobodyServesTwoMasters(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		helper.runAtTickTime(2, () -> {
			for (Vow vow : Vow.ALL) {
				Grace.swear(player, vow);
			}
			check(helper, Grace.of(player).vows().size() == 3, "three, and no more");
			Grace.bless(player);
			Damnation.promise(player, Pact.BLOOD);
			check(helper, Grace.of(player) == Grace.NONE, "a pact takes all of it");
			check(helper, Arrays.stream(Spell.ALL).noneMatch(spell -> spell.isHoly() && Spellbook.of(player).knows(spell)), "and the spells");
			check(helper, !Grace.swear(player, Vow.HONOUR), "and there is no going back while it is there");
			Damnation.cleanse(player);
			check(helper, Grace.swear(player, Vow.HONOUR), "only after");
			leave(helper, player);
		});
	}

	@GameTest(maxTicks = 260, skyAccess = true, structure = ARENA)
	public void theCircleAsksAndListens(GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos middle = new BlockPos(10, 1, 10);
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				helper.setBlock(middle.offset(x, -1, z), Blocks.STONE);
			}
		}
		DawnCircleEntity circle = new DawnCircleEntity(helper.getLevel(), player, helper.absolutePos(middle));
		helper.getLevel().addFreshEntity(circle);
		player.setPos(circle.position());
		helper.runAtTickTime(3, () -> {
			check(helper, "unlit".equals(circle.begin(player, DawnRite.MERCY)), "not without candles");
			for (int[] at : DawnCircleEntity.POINTS) {
				helper.setBlock(middle.offset(at[0], 0, at[1]), Blocks.DYED_CANDLE.pick(DyeColor.WHITE).defaultBlockState().setValue(CandleBlock.LIT, true));
			}
		});
		helper.runAtTickTime(5, () -> {
			String problem = circle.begin(player, DawnRite.MERCY);
			check(helper, problem == null, "should begin, but: " + problem);
		});
		helper.runAtTickTime(5 + DawnCircleEntity.LENGTH + 5, () -> {
			check(helper, Grace.of(player).keeps(Vow.MERCY), "sworn");
			check(helper, Spellbook.of(player).knows(Spell.HAND_OF_GRACE), "with its spell");
			leave(helper, player);
		});
	}

	// ---------------------------------------------------------------- the spells

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void theLanceCarriesThrough(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 6);
		Vec3 from = m[1].position();
		helper.runAtTickTime(2, () -> check(helper, SpellEngine.tryCast(m[0], Spell.LANCE_OF_DAWN, Vec3.ZERO), "should cast"));
		helper.runAtTickTime(40, () -> {
			check(helper, m[1].getHealth() < 14, "it should land, but they have " + m[1].getHealth());
			check(helper, m[1].position().distanceTo(from) > 2.5, "and knock them back, not " + m[1].position().distanceTo(from));
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void theLanceCanBeParried(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 5);
		helper.runAtTickTime(2, () -> SpellEngine.tryCast(m[0], Spell.LANCE_OF_DAWN, Vec3.ZERO));
		helper.runAtTickTime(12, () -> SpellEngine.tryCast(m[1], Spell.MIRROR_WARD, Vec3.ZERO));
		helper.runAtTickTime(21, () -> {
			check(helper, m[1].getHealth() == 20, "should be unhurt");
			check(helper, SpellEngine.state(m[0]).stagger > 0, "and the other one reeling");
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void theHandBringsThemHome(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 9);
		m[1].setHealth(5);
		m[1].igniteForSeconds(5);
		helper.runAtTickTime(2, () -> SpellEngine.tryCast(m[0], Spell.HAND_OF_GRACE, Vec3.ZERO));
		helper.runAtTickTime(50, () -> {
			check(helper, m[1].getHealth() >= 9.9, "healed, but only to " + m[1].getHealth());
			check(helper, m[1].distanceTo(m[0]) < 4.5, "and here, not " + m[1].distanceTo(m[0]) + " away");
			check(helper, !m[1].isOnFire(), "and put out");
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 300, structure = ARENA)
	public void theHandReachesIntoHell(GameTestHelper helper) {
		ServerPlayer lost = player(helper);
		Mannequin saviour = mage(helper, 5.5, -90);
		sworn(saviour, Vow.MERCY);
		helper.runAtTickTime(2, () -> check(helper, Hell.claim(lost), "something should have hold of them"));
		helper.runAtTickTime(30, () -> {
			check(helper, Hell.of(lost) != null, "still going");
			SpellEngine.tryCast(saviour, Spell.HAND_OF_GRACE, Vec3.ZERO);
		});
		helper.runAtTickTime(45, () -> {
			check(helper, Hell.of(lost) == null, "it should have let go");
			check(helper, lost.level() == helper.getLevel(), "and they should still be here");
			check(helper, Grace.of(saviour).grace() >= 55, "worth 15 Grace, not " + Grace.of(saviour).grace());
			saviour.discard();
			leave(helper, lost);
		});
	}

	@GameTest(maxTicks = 300, skyAccess = true, structure = ARENA)
	public void theBannerHolds(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 3);
		helper.runAtTickTime(2, () -> SpellEngine.tryCast(m[0], Spell.STAND_FAST, Vec3.ZERO));
		helper.runAtTickTime(20, () -> {
			SpellEngine.stagger(m[0], 30);
			SpellEngine.stagger(m[1], 30);
			check(helper, SpellEngine.state(m[0]).stagger == 0, "nothing moves them");
			check(helper, SpellEngine.state(m[1]).stagger > 0, "but it isn't for anybody else");
		});
		helper.runAtTickTime(170, () -> {
			SpellEngine.stagger(m[0], 30);
			check(helper, SpellEngine.state(m[0]).stagger > 0, "and it doesn't last");
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void thePrayerEmptiesTheAir(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 11);
		helper.runAtTickTime(2, () -> SpellEngine.tryCast(m[1], Spell.SOUL_SWARM, Vec3.ZERO));
		helper.runAtTickTime(38, () -> SpellEngine.tryCast(m[0], Spell.SILENT_PRAYER, Vec3.ZERO));
		helper.runAtTickTime(110, () -> {
			check(helper, m[0].getHealth() > 15, "most of them should be feathers, but they have " + m[0].getHealth());
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 200, skyAccess = true, structure = ARENA)
	public void openHandsGiveEverything(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 8);
		CasterState state = SpellEngine.state(m[0]);
		int[] birds = {0};
		helper.runAtTickTime(2, () -> SpellEngine.tryCast(m[0], Spell.OPEN_HANDS, Vec3.ZERO));
		helper.runAtTickTime(16, () -> {
			birds[0] = (int) helper.getEntities(MagusEntities.HOLY).stream().filter(e -> e.kind() == HolyEntity.Kind.BIRD).count();
			check(helper, birds[0] >= 9, "should be a lot of them, not " + birds[0]);
			check(helper, state.mana < 20, "and nothing left, not " + state.mana);
		});
		helper.runAtTickTime(90, () -> {
			check(helper, m[1].getHealth() < 14, "most should land, but they have " + m[1].getHealth());
			end(helper, m);
		});
	}

	@GameTest(maxTicks = 120, skyAccess = true, structure = ARENA)
	public void theSwordCanBeJumped(GameTestHelper helper) {
		Mannequin[] m = pair(helper, 5);
		helper.runAtTickTime(2, () -> SpellEngine.tryCast(m[0], Spell.ARCHANGELS_SWORD, Vec3.ZERO));
		helper.runAtTickTime(15, () -> m[1].setDeltaMovement(0, 0.42, 0));
		helper.runAtTickTime(30, () -> {
			check(helper, m[1].getHealth() == 20, "an ordinary jump goes over it, but they have " + m[1].getHealth());
			SpellEngine.state(m[0]).clearCooldowns();
			SpellEngine.state(m[0]).mana = 100;
		});
		helper.runAtTickTime(45, () -> SpellEngine.tryCast(m[0], Spell.ARCHANGELS_SWORD, Vec3.ZERO));
		helper.runAtTickTime(75, () -> {
			check(helper, m[1].getHealth() < 9, "and standing there doesn't: " + m[1].getHealth());
			end(helper, m);
		});
	}
}
