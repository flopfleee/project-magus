package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.MagicEntity;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Strikes;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Runs as many computer duels as it is asked to, several at a time, and writes down everything worth knowing about each.
 * Does nothing in an ordinary test run. To use it: MAGUS_BALANCE=2000 MAGUS_BALANCE_OUT=/tmp/duels.tsv ./gradlew runGameTest
 * and then python3 tools/balance.py /tmp/duels.tsv. Set MAGUS_BALANCE_2D=1 as well for rounds on the 2D stage.
 */
public class BalanceLab {
	private static final int SITES = 20;
	private static final int APART = 176;
	private static final float HEALTH = 40;
	private static final int LIMIT = 2400;
	private static final double RING = 11;
	/** Mana comes back a little faster than for somebody who has spent nothing on it. */
	private static final float REGEN = 1.2F;

	private static final Map<LivingEntity, Side> SIDES = new HashMap<>();

	/** One of the two, and what has come of each thing they did. */
	private static final class Side {
		Mannequin mage;
		MageMind mind;
		Set<Spell> book;
		School school;
		final Map<String, double[]> done = new TreeMap<>();

		double[] of(String what) {
			return done.computeIfAbsent(what, w -> new double[3]);
		}

		String line() {
			return (school == null ? "none" : school.id()) + "\t" + book.stream().map(Spell::id).collect(Collectors.joining(",")) + "\t"
					+ done.entrySet().stream().map(e -> e.getKey() + ":" + (int) e.getValue()[0] + ":" + (int) e.getValue()[1] + ":" + Math.round(e.getValue()[2] * 10) / 10.0).collect(Collectors.joining(","));
		}
	}

	private static final class Site {
		final ServerLevel level;
		final Vec3 centre;
		final Side[] sides = new Side[2];
		int time;

		Site(ServerLevel level, Vec3 centre) {
			this.level = level;
			this.centre = centre;
		}

		void clear() {
			for (Entity entity : level.getEntitiesOfClass(Entity.class, new AABB(centre, centre).inflate(80, 120, 80), e -> !(e instanceof Player))) {
				entity.discard();
			}
			for (Side side : sides) {
				if (side != null) {
					SIDES.remove(side.mage);
				}
			}
		}

		void begin(Random random) {
			clear();
			time = 0;
			for (int i = 0; i < 2; i++) {
				Side side = sides[i] = new Side();
				Vec3 at = SpellActions.ground(level, centre.add(i == 0 ? -5.5 : 5.5, 2, 0), 12);
				side.mage = DuelManager.spawnMage(level, at, i == 0 ? -90 : 90, "storm_caller", Component.literal("Lab"));
				side.mage.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
				side.mage.setHealth(HEALTH);
				Spell relic = null;
				if (random.nextInt(4) == 0) {
					List<Spell> mythics = new ArrayList<>(MagusItems.RELICS.keySet());
					relic = mythics.get(random.nextInt(mythics.size()));
					side.mage.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.RELICS.get(relic)));
				}
				side.book = ExhibitionBout.randomBook(random, Spell.LEARNABLE, relic);
				side.school = random.nextInt(5) == 0 ? null : School.ALL[random.nextInt(School.ALL.length)];
				if (side.school != null) {
					School.set(side.mage, side.school, false);
				}
				SIDES.put(side.mage, side);
			}
			for (int i = 0; i < 2; i++) {
				sides[i].mind = new MageMind(sides[i].mage, sides[1 - i].mage, sides[i].book, Difficulty.HARD, centre, RING);
				if (sides[i].school == null) {
					School.set(sides[i].mage, null, false); // the mind picks one for anybody without
				}
				SpellEngine.state(sides[i].mage).manaRegen = REGEN;
			}
		}

		/** @return the result, once there is one */
		String tick() {
			time++;
			Mannequin a = sides[0].mage;
			Mannequin b = sides[1].mage;
			if (a.isAlive() && b.isAlive() && time < LIMIT) {
				if (time > 10) {
					sides[0].mind.tick();
					sides[1].mind.tick();
				}
				for (Mannequin mage : List.of(a, b)) {
					if (mage.position().distanceTo(centre) > 60) {
						mage.teleportTo(centre.x, centre.y + 1, centre.z); // thrown out of the ground entirely
					}
				}
				return null;
			}
			float ha = a.isAlive() ? a.getHealth() : 0;
			float hb = b.isAlive() ? b.getHealth() : 0;
			return (ha == hb ? "draw" : ha > hb ? "a" : "b") + "\t" + time + "\t" + ha + "\t" + hb + "\t" + sides[0].line() + "\t" + sides[1].line();
		}
	}

	/** The same, but best-of-three matches on the 2D stage. Each round counts as a duel. */
	private static final class Arena {
		private static final java.lang.reflect.Constructor<?> FIGHTER;
		private static final java.lang.reflect.Constructor<Match2D> MATCH;

		static {
			try {
				FIGHTER = Class.forName(Match2D.class.getName() + "$Fighter").getDeclaredConstructors()[0];
				FIGHTER.setAccessible(true);
				MATCH = Match2D.class.getDeclaredConstructor(Stage.class, FIGHTER.getDeclaringClass(), FIGHTER.getDeclaringClass(), net.minecraft.server.level.ServerPlayer.class, String.class);
				MATCH.setAccessible(true);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}

		final Side[] sides = new Side[2];
		Match2D match;
		int rounds;
		int time;

		void begin(net.minecraft.server.MinecraftServer server, Random random) throws ReflectiveOperationException {
			Stage stage = Stage.open(server, Stage.Theme.values()[random.nextInt(Stage.Theme.values().length)]);
			Object[] fighters = new Object[2];
			for (int i = 0; i < 2; i++) {
				Side side = sides[i] = new Side();
				side.mage = DuelManager.spawnMage(stage.level(), stage.centre().add(i == 0 ? -4.5 : 4.5, 0, 0), i == 0 ? -90 : 90, "storm_caller", Component.literal("Lab"));
				side.mage.addTag("projectmagus.fighter");
				side.book = ExhibitionBout.randomBook(random, Spell.LEARNABLE, null);
				side.school = School.ALL[random.nextInt(School.ALL.length)];
				School.set(side.mage, side.school, false);
				SIDES.put(side.mage, side);
				fighters[i] = FIGHTER.newInstance(side.mage, Component.literal("Lab"), Difficulty.HARD, side.book);
			}
			match = MATCH.newInstance(stage, fighters[0], fighters[1], null, null);
			java.lang.reflect.Method start = Match2D.class.getDeclaredMethod("start", Match2D.class);
			start.setAccessible(true);
			start.invoke(null, match);
			rounds = 0;
			time = 0;
		}

		/** @return the result of a round that has just ended, or null. {@link #match} is null once the whole thing is over. */
		String tick() {
			String result = null;
			Mannequin a = sides[0].mage;
			Mannequin b = sides[1].mage;
			if (match.phase() == Match2D.Phase.FIGHT) {
				time++;
				for (Side side : sides) {
					SpellEngine.state(side.mage).manaRegen = REGEN;
				}
			}
			int wins = match.wins(a) + match.wins(b);
			if (wins > rounds) {
				result = (match.wins(a) > before ? "a" : "b") + "\t" + time + "\t" + a.getHealth() + "\t" + b.getHealth() + "\t" + sides[0].line() + "\t" + sides[1].line();
			}
			if (wins > rounds || match.phase() != Match2D.Phase.FIGHT && match.phase() != Match2D.Phase.INTRO) {
				time = 0;
				sides[0].done.clear();
				sides[1].done.clear();
			}
			rounds = wins;
			before = match.wins(a);
			if (match.wins(a) >= 2 || match.wins(b) >= 2 || a.isRemoved() || b.isRemoved() || match.phase() == Match2D.Phase.OVER) {
				DuelManager.stopInvolving(a);
				SIDES.remove(a);
				SIDES.remove(b);
				match = null;
				before = 0;
			}
			return result;
		}

		private int before;
	}

	private static void listen() {
		var casts = SpellEngine.castListener;
		SpellEngine.castListener = state -> {
			casts.accept(state);
			Side side = SIDES.get(state.caster);
			if (side != null && state.casting != null) {
				side.of(state.casting.id())[0]++;
				Side other = other(state);
				if (other != null && other.mind != null) {
					other.mind.onFoeCast(state);
				}
			}
		};
		var strikes = Strikes.listener;
		Strikes.listener = (state, kind) -> {
			strikes.accept(state, kind);
			Side side = SIDES.get(state.caster);
			if (side != null) {
				side.of("fists")[0]++;
				Side other = other(state);
				if (other != null && other.mind != null) {
					other.mind.onFoeStrike(kind);
				}
			}
		};
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> hurt(entity, source, taken));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (SIDES.containsKey(entity)) {
				hurt(entity, source, lastHealth.getOrDefault(entity, 0F));
			}
		});
	}

	/** So that the blow that ends it counts for what was left. */
	private static final Map<LivingEntity, Float> lastHealth = new HashMap<>();

	private static Side other(CasterState state) {
		return SIDES.get(state.forcedTarget);
	}

	private static void hurt(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source, float taken) {
		Side victim = SIDES.get(entity);
		if (victim == null || taken <= 0) {
			return;
		}
		String type = source.typeHolder().unwrapKey().map(key -> key.identifier().getPath()).orElse("?");
		Side by = source.getEntity() instanceof LivingEntity one && SIDES.get(one) != null ? SIDES.get(one) : null;
		Side credited = by != null && by != victim ? by : SIDES.get(SpellEngine.state(entity).forcedTarget);
		if (by == victim) {
			type = "self";
		}
		if (type.equals("strike")) {
			type = "fists";
		}
		if (credited != null) {
			double[] count = credited.of(type);
			count[1]++;
			count[2] += taken;
		}
	}

	@GameTest(maxTicks = 100_000_000, skyAccess = true)
	public void thousandsOfDuels(GameTestHelper helper) {
		String wanted = System.getenv("MAGUS_BALANCE");
		if (wanted == null) {
			helper.succeed();
			return;
		}
		int total = Integer.parseInt(wanted);
		Random random = new Random(Long.parseLong(System.getenv().getOrDefault("MAGUS_BALANCE_SEED", "1")));
		ServerLevel level = helper.getLevel();
		Vec3 here = helper.absoluteVec(new Vec3(0.5, 1, 0.5));
		List<Site> sites = new ArrayList<>();
		boolean flat = System.getenv("MAGUS_BALANCE_2D") != null;
		List<Arena> arenas = new ArrayList<>();
		for (int i = 0; flat && i < 10; i++) {
			arenas.add(new Arena());
		}
		for (int i = 0; !flat && i < SITES; i++) {
			Vec3 at = new Vec3(here.x + 3000 + i % 5 * APART, here.y, here.z + 3000 + i / 5 * APART);
			ChunkPos chunk = ChunkPos.containing(net.minecraft.core.BlockPos.containing(at));
			for (int x = -4; x <= 4; x++) {
				for (int z = -4; z <= 4; z++) {
					level.setChunkForced(chunk.x() + x, chunk.z() + z, true);
				}
			}
			sites.add(new Site(level, at));
		}
		PrintWriter out;
		try {
			out = new PrintWriter(java.nio.file.Files.newBufferedWriter(java.nio.file.Path.of(System.getenv().getOrDefault("MAGUS_BALANCE_OUT", "duels.tsv"))));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		listen();
		int[] count = {0, 0};
		// Not helper.onEachTick, which makes a list as long as the test might last.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (count[1] >= total) {
				return;
			}
			if (count[0]++ < 200) {
				return; // until the other tests are out of the way
			}
			for (Arena arena : arenas) {
				try {
					if (arena.match == null) {
						arena.begin(server, random);
					}
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}
				String result = arena.tick();
				if (arena.match != null) {
					for (Side side : arena.sides) {
						lastHealth.put(side.mage, side.mage.getHealth());
					}
				} else {
					for (Side side : arena.sides) {
						lastHealth.remove(side.mage);
					}
				}
				if (result != null) {
					out.println(result);
					out.flush();
					if (++count[1] >= total) {
						out.close();
						helper.succeed();
						return;
					}
				}
			}
			for (Site site : sites) {
				if (site.sides[0] == null) {
					site.begin(random);
				}
				String result = site.tick();
				for (Side side : site.sides) {
					lastHealth.put(side.mage, side.mage.getHealth());
				}
				if (result != null) {
					out.println(result);
					out.flush();
					for (Side side : site.sides) {
						lastHealth.remove(side.mage);
					}
					if (++count[1] % 100 == 0) {
						ProjectMagus.LOGGER.info("[balance] {} of {}", count[1], total);
					}
					if (count[1] >= total) {
						out.close();
						sites.forEach(Site::clear);
						helper.succeed();
						return;
					}
					site.begin(random);
				}
			}
		});
	}
}
