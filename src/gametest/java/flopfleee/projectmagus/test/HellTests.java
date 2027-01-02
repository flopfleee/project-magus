package flopfleee.projectmagus.test;

import flopfleee.projectmagus.entity.ArchDukeEntity;
import flopfleee.projectmagus.entity.ArchDukeEntity.Act;
import flopfleee.projectmagus.entity.SoulTotemEntity;
import flopfleee.projectmagus.entity.SoulTotemEntity.Kind;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.hell.HellArena;
import flopfleee.projectmagus.hell.PrivateLevel;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Pact;
import flopfleee.projectmagus.magic.Sin;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** What happens at a hundred: the way down, the Duke, both ways back, and nothing being left behind afterwards. */
public class HellTests {
	private static final String ARENA = "projectmagus-test:arena";

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/** Somebody three pacts deep, and a list of things to do to them, each as soon as the one before it has come true. */
	private static final class Descent {
		final GameTestHelper helper;
		final ServerPlayer player;
		final Vec3 from;
		final List<Runnable> steps = new ArrayList<>();
		final List<BooleanSupplier> waits = new ArrayList<>();
		final List<String> names = new ArrayList<>();
		int waited;
		int next;
		int since;

		Descent(GameTestHelper helper, Pact... pacts) {
			this.helper = helper;
			player = MockPlayers.survival(helper, new Vec3(10.5, 1, 10.5));
			player.setPos(player.position().subtract(0, 1, 0));
			from = player.position();
			Damnation damned = Damnation.NONE;
			for (Pact pact : pacts) {
				damned = damned.swear(pact);
			}
			Damnation.set(player, damned);
			Spellbook.set(player, Spellbook.of(player).learn(Spell.FROST_FANGS).corrupt(Spell.DEVOUR));
			player.getInventory().add(new ItemStack(MagusItems.HELL_SHARD, 7));
			player.getInventory().add(new ItemStack(Items.DIAMOND, 3));
		}

		void then(String name, BooleanSupplier when, Runnable action) {
			names.add(name);
			waits.add(when);
			steps.add(action);
		}

		void fall() {
			Damnation before = Damnation.of(player);
			Damnation.set(player, before.stained(100));
			Damnation.tip(player, before);
			check(helper, Hell.of(player) != null, "at a hundred something should come");
		}

		Hell hell() {
			return Hell.of(player);
		}

		ArchDukeEntity duke() {
			return hell().duke();
		}

		void run(int patience) {
			helper.onEachTick(() -> {
				if (next >= steps.size()) {
					return;
				}
				if (player.isChangingDimension()) {
					player.hasChangedDimension(); // what a real player's own game would say
				}
				if (!player.connection.hasClientLoaded()) {
					player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
				}
				since++;
				if (waits.get(next).getAsBoolean()) {
					steps.get(next).run();
					next++;
					since = 0;
					if (next == steps.size()) {
						helper.getLevel().getServer().getPlayerList().remove(player);
						helper.succeed();
					}
				} else if (since > patience) {
					String stuck = names.get(next);
					next = steps.size();
					Hell.release(player);
					helper.getLevel().getServer().getPlayerList().remove(player);
					check(helper, false, "waited too long for " + stuck);
				}
			});
		}

		/** A hit from them, as the engine would do it. */
		void hit(net.minecraft.world.entity.LivingEntity what, float damage) {
			what.setInvulnerableTime(0);
			SpellEngine.state(player).invulnerable = 0;
			SpellEngine.strike(player, what, player, "frost_fangs", damage, Vec3.ZERO);
		}

		SoulTotemEntity totem(Kind kind) {
			return duke().totems().get(kind.ordinal());
		}

		void look(Vec3 way) {
			player.setYRot((float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90);
			player.setYHeadRot(player.getYRot());
			player.setXRot(0);
		}

		void breakAll() {
			for (Kind kind : Kind.ALL) {
				totem(kind).hurtServer(hell().level(), hell().level().damageSources().genericKill(), 1);
			}
		}

		boolean back() {
			return Hell.of(player) == null && player.level() == helper.getLevel() && player.position().distanceTo(from) < 1.5;
		}
	}

	@GameTest(maxTicks = 2200, structure = ARENA, skyAccess = true)
	public void downAndBackHavingWon(GameTestHelper helper) {
		Descent d = new Descent(helper, Pact.BLOOD, Pact.HOLLOW_HEART);
		d.then("the start", () -> true, d::fall);
		d.then("the way down", () -> d.hell() != null && d.hell().stage() == Hell.Stage.FIGHTING, () -> {
			check(helper, PrivateLevel.is(d.player.level()) && d.player.level() == d.hell().level(), "they should be in their own hell");
			check(helper, d.duke().phase() == 1 && d.duke().totems().size() == 4, "with him on his throne and four totems");
			check(helper, d.player.level().getBlockState(d.player.blockPosition().below()).isSolid(), "on something solid");
			d.duke().obedient = true;
			d.hit(d.duke(), 50);
			check(helper, d.duke().getHealth() == d.duke().getMaxHealth(), "nothing should touch him yet");
			d.breakAll();
			check(helper, d.duke().phase() == 2 && d.duke().act() == Act.RISE, "he should get up once they are gone");
		});
		d.then("him to come down", () -> d.duke().act() == Act.NONE, () -> {
			check(helper, d.duke().getY() < HellArena.FLOOR + 0.5, "he should be on the floor by now");
			check(helper, d.duke().turned().contains(Pact.BLOOD), "and know what was promised");
			d.hit(d.duke(), 5000);
			check(helper, d.duke().phase() == 3 && Math.abs(d.duke().getHealth() - d.duke().getMaxHealth() * 0.4F) < 1, "no hit should skip a part of him: " + d.duke().getHealth());
		});
		d.then("the floor", () -> d.duke().act() == Act.NONE, () -> {
			int gone = 0;
			for (double[] island : HellArena.ISLANDS) {
				check(helper, !d.hell().level().getBlockState(net.minecraft.core.BlockPos.containing(island[0], HellArena.FLOOR - 1, island[1])).isAir(), "the islands should be left");
			}
			for (int x = -26; x <= 26; x++) {
				gone += d.hell().level().getBlockState(new net.minecraft.core.BlockPos(x, HellArena.FLOOR - 1, 13)).isAir() ? 1 : 0;
			}
			check(helper, gone > 12, "and the rest should be gone: " + gone);
			d.hit(d.duke(), 5000);
			check(helper, d.duke().act() != Act.HELD && d.duke().getHealth() > 20, "a heart was promised, so he gets to use it");
			d.hit(d.duke(), 5000);
			check(helper, d.duke().act() == Act.HELD, "but only once");
			d.hit(d.duke(), 5000);
			check(helper, d.duke().isAlive(), "and nothing but hands will finish it");
			d.duke().obedient = false;
			Vec3 by = d.duke().position().add(2, 0, 0);
			d.player.teleportTo(by.x, by.y, by.z);
		});
		d.then("it to be taken out of him", () -> d.hell() != null && d.hell().stage() == Hell.Stage.WON, () -> {
		});
		d.then("the way back", d::back, () -> {
			Damnation now = Damnation.of(d.player);
			check(helper, now.master() && now.swore(Pact.BLOOD) && now.corruption() == 100, "they should have kept it all, and be its master");
			check(helper, d.player.getMaxHealth() == 20 - 3 + 4, "with two more hearts, and half the price: " + d.player.getMaxHealth());
			check(helper, d.player.getInventory().countItem(MagusItems.HELL_SHARD) == 7 && Spellbook.of(d.player).knows(Spell.DEVOUR), "and everything they had");
			Damnation.set(d.player, now.stained(99));
			Damnation.set(d.player, now.stained(100));
			Damnation.tip(d.player, now.stained(99));
			check(helper, Hell.of(d.player) == null, "and nothing should come again");
			SpellEngine.state(d.player).mana = 100;
			check(helper, SpellEngine.tryCast(d.player, Spell.DEVOUR, Vec3.ZERO) && Damnation.of(d.player).heat() == 0, "and the dark shouldn't cost them any more of themselves");
		});
		d.run(600);
	}

	@GameTest(maxTicks = 1700, structure = ARENA, skyAccess = true)
	public void downAndBackHavingLost(GameTestHelper helper) {
		Descent d = new Descent(helper, Pact.SECOND_SHADOW);
		d.then("the start", () -> true, d::fall);
		d.then("the way down", () -> d.hell() != null && d.hell().stage() == Hell.Stage.FIGHTING, () -> {
			Damnation.set(d.player, Damnation.of(d.player).commit(Sin.SPITE));
			SpellEngine.state(d.player).invulnerable = 0;
			d.player.setInvulnerableTime(0);
			d.player.hurtServer(d.hell().level(), d.hell().level().damageSources().genericKill(), 1000);
			check(helper, d.player.isAlive() && d.hell().stage() == Hell.Stage.LOST, "dying down there isn't dying");
		});
		d.then("the way back", d::back, () -> {
			Damnation now = Damnation.of(d.player);
			check(helper, now.pacts().isEmpty() && now.sins().isEmpty() && now.corruption() == 0 && !now.master(), "all of it should be gone");
			check(helper, !Spellbook.of(d.player).knows(Spell.DEVOUR) && Spellbook.of(d.player).knows(Spell.FROST_FANGS), "the dark spells too, and only those");
			check(helper, d.player.getInventory().countItem(MagusItems.HELL_SHARD) == 0 && d.player.getInventory().countItem(Items.DIAMOND) == 3, "the shards too, and nothing else");
			check(helper, d.player.getMaxHealth() == 18, "and a heart: " + d.player.getMaxHealth());
			Damnation.promise(d.player, Pact.OPEN_EYE);
			check(helper, !Damnation.of(d.player).scarred(), "until they promise something again");
		});
		d.run(600);
	}

	/** Fighting them buys time, and only time. And every chain down there has something on both ends of it. */
	@GameTest(maxTicks = 1300, structure = ARENA, skyAccess = true)
	public void kickingHoldsThemOffForAWhile(GameTestHelper helper) {
		Descent d = new Descent(helper, Pact.SECOND_SHADOW);
		int[] kicks = new int[1];
		d.then("the start", () -> true, d::fall);
		d.then("longer than it would have taken", () -> {
			kicks[0] += d.hell() != null && d.hell().kick(d.player) ? 1 : 0;
			return d.since > Hell.DRAG + 20;
		}, () -> {
			check(helper, kicks[0] > 10 && d.hell().stage() == Hell.Stage.DRAGGED, "kicking should have held them off: " + kicks[0]);
			check(helper, !d.hell().kick(d.player) || kicks[0] < 40, "but nobody can do it for ever");
		});
		d.then("them to win anyway", () -> {
			d.hell().kick(d.player);
			return d.hell().stage() == Hell.Stage.FIGHTING;
		}, () -> {
			for (int i = 0; i < HellArena.CHAINS; i++) {
				check(helper, !d.hell().level().getBlockState(HellArena.foot(i)).isAir(), "chain " + i + " should be fixed to a pillar");
				check(helper, !d.hell().level().getBlockState(net.minecraft.core.BlockPos.containing(HellArena.anchor(i))).isAir(), "and to the sky");
			}
			Hell.release(d.player);
		});
		d.run(600);
	}

	@GameTest(maxTicks = 200, structure = ARENA, skyAccess = true)
	public void beingKilledOnTheWayDownIsJustDying(GameTestHelper helper) {
		Descent d = new Descent(helper, Pact.SECOND_SHADOW);
		d.then("the start", () -> true, d::fall);
		d.then("a moment", () -> d.since > 20, () -> {
			d.player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().genericKill(), 1000);
			check(helper, !d.player.isAlive(), "they can still be killed");
		});
		d.then("it to let go", () -> Hell.of(d.player) == null, () -> check(helper, Damnation.of(d.player).swore(Pact.SECOND_SHADOW), "without losing anything by it"));
		d.run(60);
	}

	@GameTest(maxTicks = 1700, structure = ARENA, skyAccess = true)
	public void noTwoTotemsBreakTheSameWay(GameTestHelper helper) {
		Descent d = new Descent(helper, Pact.OPEN_EYE);
		d.then("the start", () -> true, d::fall);
		d.then("the way down", () -> d.hell() != null && d.hell().stage() == Hell.Stage.FIGHTING, () -> {
			d.duke().obedient = true;
			SoulTotemEntity gluttony = d.totem(Kind.GLUTTONY);
			d.hit(gluttony, 20);
			check(helper, gluttony.strain() > 0 && gluttony.state() == SoulTotemEntity.State.WHOLE, "it should swallow the first");
			for (int i = 0; i < 12; i++) {
				d.hit(gluttony, 20);
			}
			check(helper, gluttony.state() == SoulTotemEntity.State.BROKEN && d.duke().freed() == 1, "and burst on too many");

			SoulTotemEntity wrath = d.totem(Kind.WRATH);
			d.hit(wrath, 500);
			check(helper, wrath.state() == SoulTotemEntity.State.WHOLE && wrath.strain() == 0, "they can't break this one");

			SoulTotemEntity greed = d.totem(Kind.GREED);
			d.player.setPos(greed.position().add(-14, 0, 0));
			d.hit(greed, 500);
			check(helper, greed.state() == SoulTotemEntity.State.WHOLE, "or this one from there");
			SpellEngine.state(d.player).mana = 60;
			d.player.setPos(greed.position().add(-5, 0, 0));
		});
		d.then("greed to take something", () -> SpellEngine.state(d.player).mana < 50, () -> {
			SoulTotemEntity greed = d.totem(Kind.GREED);
			d.hit(greed, 500);
			check(helper, greed.state() == SoulTotemEntity.State.BROKEN, "but it breaks from close by");

			SoulTotemEntity pride = d.totem(Kind.PRIDE);
			d.player.setPos(pride.position().add(-6, 0, 0));
			d.look(new Vec3(1, 0, 0));
			d.hit(pride, 500);
			check(helper, pride.state() == SoulTotemEntity.State.WHOLE, "not while they are looking at it");
			d.look(new Vec3(-1, 0, 0));
			d.hit(pride, 500);
			check(helper, pride.state() == SoulTotemEntity.State.BROKEN, "only with their back to it");

			// And then his own rocks, aimed at somebody standing next to the last one.
			d.player.setPos(d.totem(Kind.WRATH).position().add(-2.2, 0, 0));
			SpellEngine.state(d.player).invulnerable = 300;
			d.duke().begin(Act.BRIMSTONE);
		});
		d.then("him to hit it himself", () -> d.duke().phase() == 2, () -> {
			check(helper, d.duke().freed() == 4, "all four should be gone");
			Hell.release(d.player);
			check(helper, d.back(), "and being let off should put them back");
		});
		d.run(600);
	}

	@GameTest(maxTicks = 1900, structure = ARENA, skyAccess = true)
	public void heFeedsUntilTheChainIsCutAndPullsSoulsOut(GameTestHelper helper) {
		Descent d = new Descent(helper, Pact.SECOND_SHADOW);
		float[] was = new float[1];
		d.then("the start", () -> true, d::fall);
		d.then("the way down", () -> d.hell() != null && d.hell().stage() == Hell.Stage.FIGHTING, () -> {
			d.duke().obedient = true;
			d.breakAll();
		});
		d.then("him to come down", () -> d.duke().act() == Act.NONE, () -> {
			d.hit(d.duke(), 60);
			SpellEngine.state(d.player).invulnerable = 600;
			was[0] = d.duke().getHealth();
			check(helper, was[0] < d.duke().getMaxHealth(), "he can be hurt now");
			d.duke().begin(Act.FEED);
		});
		d.then("him to drink", () -> d.duke().act() == Act.FEED && d.duke().getHealth() > was[0] + 15, () -> {
			SoulTotemEntity source = d.duke().totems().stream().filter(t -> t.state() == SoulTotemEntity.State.SHACKLED).findFirst().orElseThrow();
			for (int i = 0; i < 12; i++) {
				d.hit(source, 12);
			}
			check(helper, d.duke().act() == Act.KNEEL, "cutting it should bring him down");
			d.player.setPos(HellArena.CENTRE.add(3, 0, 6));
			d.duke().begin(Act.TEAR);
		});
		d.then("her soul to come out", () -> d.duke().body() != null, () -> {
			check(helper, d.player.position().distanceTo(d.duke().body().position()) > 8, "a long way from her body");
			check(helper, d.player.level().noCollision(d.player) && !d.player.level().getBlockState(d.player.blockPosition().below()).isAir(), "standing on something, and not in it");
			for (double a = 0; a < 6.3; a += 0.1) {
				for (double r = 0; r < 34; r += 1.5) {
					for (boolean broken : new boolean[] {false, true}) {
						Vec3 to = HellArena.safe(new Vec3(0.5 + Math.cos(a) * r, 30, 0.5 + Math.sin(a) * r), broken);
						var level = d.player.level();
						check(helper, !level.getBlockState(net.minecraft.core.BlockPos.containing(to).below()).isAir() && level.getBlockState(net.minecraft.core.BlockPos.containing(to)).isAir(), "anybody who falls should come back to a floor, not " + to);
					}
				}
			}
			was[0] = d.player.getHealth();
			SpellEngine.state(d.player).invulnerable = 0;
		});
		d.then("him to go for the body", () -> d.player.getHealth() < was[0], () -> {
			Vec3 body = d.duke().body().position();
			d.player.teleportTo(body.x, body.y, body.z);
		});
		d.then("her to get back in", () -> d.duke().body() == null, () -> Hell.release(d.player));
		d.run(600);
	}

	@GameTest(maxTicks = 2500, structure = ARENA, skyAccess = true)
	public void everyOneOfHisSpellsGoesOffAndCanBeLivedThrough(GameTestHelper helper) {
		Descent d = new Descent(helper, Pact.SECOND_SHADOW, Pact.BLOOD, Pact.OPEN_EYE);
		d.then("the start", () -> true, d::fall);
		d.then("the way down", () -> d.hell() != null && d.hell().stage() == Hell.Stage.FIGHTING, () -> {
			d.duke().obedient = true;
			d.breakAll();
		});
		for (Act act : ArchDukeEntity.STANDING) {
			d.then(act + " to be possible", () -> {
				d.player.setHealth(d.player.getMaxHealth()); // whatever is left of the last one doesn't count
				return d.duke().act() == Act.NONE;
			}, () -> {
				d.player.setHealth(d.player.getMaxHealth());
				SpellEngine.setRooted(d.player, 0);
				SpellEngine.renew(d.player); // stand-ins never land, so nothing else ends a combo on them
				d.duke().setPos(HellArena.CENTRE.x, HellArena.FLOOR, HellArena.CENTRE.z);
				d.player.setPos(HellArena.CENTRE.add(0, 0, act == Act.CLEAVE || act == Act.WHIRL ? 4 : 9));
				d.duke().begin(act);
			});
			d.then(act + " to hurt somebody standing still", () -> d.player.getHealth() < d.player.getMaxHealth(), () -> check(helper, d.player.getHealth() > 0 && Hell.of(d.player) != null && Hell.of(d.player).stage() == Hell.Stage.FIGHTING, "but not all at once: " + act + " " + d.player.getHealth() + " " + (d.player.getLastDamageSource() == null ? "" : d.player.getLastDamageSource().getMsgId())));
		}
		d.then("the end", () -> true, () -> Hell.release(d.player));
		d.run(600);
	}

	@GameTest(maxTicks = 1300, structure = ARENA, skyAccess = true)
	public void twoOfThemGetOneEach(GameTestHelper helper) {
		Descent a = new Descent(helper, Pact.BLOOD);
		ServerPlayer other = MockPlayers.survival(helper, new Vec3(6.5, 1, 6.5));
		a.then("the start", () -> true, () -> {
			a.fall();
			check(helper, Hell.claim(other), "the other one too");
		});
		a.then("both", () -> a.hell().stage() == Hell.Stage.FIGHTING && Hell.of(other).stage() == Hell.Stage.FIGHTING, () -> {
			check(helper, a.hell().level() != Hell.of(other).level(), "each should be somewhere of their own");
			check(helper, a.hell().level().players().size() == 1, "by themselves");
			other.hasChangedDimension();
			other.teleportTo(a.hell().level(), 0.5, HellArena.FLOOR, 5, java.util.Set.of(), 0, 0, true);
		});
		a.then("the stranger to be put out", () -> a.hell().level().players().size() == 1 && a.hell().level().players().getFirst() == a.player, () -> {
			Hell.release(other);
			Hell.release(a.player);
			helper.getLevel().getServer().getPlayerList().remove(other);
		});
		a.run(600);
	}

	/** Leaving the game in the middle of it shuts that hell behind them, once. */
	@GameTest(maxTicks = 1500, structure = ARENA, skyAccess = true)
	public void leavingTheGameShutsIt(GameTestHelper helper) {
		Descent d = new Descent(helper, Pact.BLOOD);
		var server = helper.getLevel().getServer();
		ServerLevel[] level = new ServerLevel[1];
		d.then("the start", () -> true, d::fall);
		d.then("the way down", () -> d.hell() != null && d.hell().stage() == Hell.Stage.FIGHTING, () -> {
			level[0] = d.hell().level();
			server.getPlayerList().remove(d.player);
		});
		d.then("it to close", () -> Hell.of(d.player) == null && server.getLevel(level[0].dimension()) == null, () -> {
			for (ServerLevel each : server.getAllLevels()) {
				check(helper, each != level[0], "nothing should be left of it");
			}
		});
		d.run(600);
	}

	/** One after another, each only once the last has gone. None of them may be left in memory afterwards. */
	@GameTest(maxTicks = 6000, structure = ARENA, skyAccess = true)
	public void manyHellsLeaveNothingBehind(GameTestHelper helper) {
		int rounds = Integer.getInteger("magus.hells", 8);
		Descent d = new Descent(helper, Pact.BLOOD);
		List<WeakReference<ServerLevel>> all = new ArrayList<>();
		List<java.nio.file.Path> folders = new ArrayList<>();
		for (int i = 0; i < rounds; i++) {
			d.then("descent " + i, () -> Hell.of(d.player) == null, () -> check(helper, Hell.claim(d.player), "it should come every time"));
			d.then("arrival " + i, () -> d.hell().stage() == Hell.Stage.FIGHTING && d.since > 90, () -> {
				ServerLevel level = d.hell().level();
				all.add(new WeakReference<>(level));
				folders.add(((flopfleee.projectmagus.mixin.MinecraftServerAccessor) level.getServer()).projectmagus$storage().getDimensionPath(level.dimension()));
				Hell.release(d.player);
			});
		}
		d.then("them all to close", () -> all.size() == rounds && d.since > 220, () -> {
			// The last one may still be held by something on its way out, so let go of it by opening and closing nothing else.
			for (int i = 0; i < 6 && all.stream().anyMatch(level -> level.get() != null); i++) {
				System.gc();
				try {
					Thread.sleep(150);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
			long left = all.stream().filter(level -> level.get() != null).count();
			for (ServerLevel level : helper.getLevel().getServer().getAllLevels()) {
				check(helper, all.stream().noneMatch(ref -> ref.get() == level), "the server should have forgotten " + level.dimension().identifier());
			}
			check(helper, left == 0, left + " of " + rounds + " are still in memory");
			check(helper, folders.stream().noneMatch(java.nio.file.Files::exists), "and none should have left a folder");
		});
		d.run(600);
	}
}
