package flopfleee.projectmagus.duel;

import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Strikes;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Two computer-controlled mages with random spells fight for real until one of them drops. Nothing here is scripted. */
public class ExhibitionBout implements DuelManager.Bout {
	static final List<String> NAMES = List.of("Vesper", "Morrow", "Isolde", "Cassius", "Wren", "Thorne", "Ophira", "Lucan", "Sable", "Corvin", "Elowen", "Dravik", "Nyx", "Alaric");
	static final List<String> SKINS = List.of("storm_caller", "bone_warden", "ember_adept", "tide_sage");
	private static final float HEALTH = 40;
	/** After this long, whoever has more health wins. */
	private static final int TIME_LIMIT = 20 * 150;
	private static final double RING = 13;

	private final ServerLevel level;
	private final Vec3 centre;
	private final MageMind first;
	private final MageMind second;
	private final List<ServerBossEvent> bars = new ArrayList<>();
	private final ServerPlayer viewer;
	private final boolean cinematic;
	private int time;
	private int endIn = -1;
	private LivingEntity winner;

	private ExhibitionBout(ServerLevel level, Vec3 centre, MageMind first, MageMind second, ServerPlayer viewer, boolean cinematic) {
		this.level = level;
		this.centre = centre;
		this.first = first;
		this.second = second;
		this.viewer = viewer;
		this.cinematic = cinematic;
	}

	/** Sets up a fight in front of the viewer. */
	public static ExhibitionBout begin(ServerPlayer viewer, boolean cinematic) {
		ServerLevel level = viewer.level();
		DuelManager.stopWatchedBy(viewer);
		Vec3 forward = Vec3.directionFromRotation(0, viewer.getYRot());
		Vec3 side = forward.cross(new Vec3(0, 1, 0));
		Vec3 centre = SpellActions.ground(level, viewer.position().add(forward.scale(11)), 8);
		Random random = new Random(level.getRandom().nextLong());
		List<String> names = new ArrayList<>(NAMES);
		List<String> skins = new ArrayList<>(SKINS);
		Collections.shuffle(names, random);
		Collections.shuffle(skins, random);
		Mannequin a = spawn(level, centre.add(side.scale(-5.5)), names.get(0), skins.get(0));
		Mannequin b = spawn(level, centre.add(side.scale(5.5)), names.get(1), skins.get(1));
		Set<Spell> bookA = arm(a, random);
		Set<Spell> bookB = arm(b, random);
		ExhibitionBout bout = new ExhibitionBout(level, centre, new MageMind(a, b, bookA, Difficulty.HARD, centre, RING), new MageMind(b, a, bookB, Difficulty.HARD, centre, RING), viewer, cinematic);
		for (Mannequin mage : List.of(a, b)) {
			// Even footing, and mana that runs out now and then, so there are lulls.
			SpellEngine.state(mage).manaRegen = 1.7F;
			MagusNetworking.animate(mage, "stance");
			bout.bars.add(new ServerBossEvent(UUID.randomUUID(), mage.getCustomName(), mage == a ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10));
		}
		bout.showBars();
		viewer.sendSystemMessage(Component.translatable("commands.projectmagus.exhibition", a.getCustomName(), b.getCustomName()));
		viewer.sendSystemMessage(describe(a, bookA));
		viewer.sendSystemMessage(describe(b, bookB));
		if (cinematic) {
			Vec3 line = b.position().subtract(a.position());
			MagusNetworking.send(viewer, new MagusNetworking.Cinematic(true, false, a.getId(), b.getId(), centre, (float) Math.toDegrees(Math.atan2(line.z, line.x))));
		}
		DuelManager.add(bout);
		return bout;
	}

	private static Mannequin spawn(ServerLevel level, Vec3 at, String name, String skin) {
		Mannequin mage = DuelManager.spawnMage(level, SpellActions.ground(level, at, 8), 0, skin, Component.literal(name));
		mage.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
		mage.setHealth(HEALTH);
		return mage;
	}

	/** A book drawn from every spell that can be learnt. */
	public static Set<Spell> randomBook(Random random) {
		return randomBook(random, Spell.LEARNABLE, null);
	}

	/**
	 * Never more than eight spells, the same as a player: something to defend with, something to dodge with, and plenty to throw.
	 *
	 * @param from what it may choose from
	 * @param relic a Mythic spell it carries the relic for, which counts as one of the eight, or null
	 */
	public static Set<Spell> randomBook(Random random, Collection<Spell> from, Spell relic) {
		Set<Spell> book = EnumSet.noneOf(Spell.class);
		if (relic != null) {
			book.add(relic);
		}
		pick(book, random, 2, among(from, Spell.OSSUARY_WALL, Spell.ZENITH_AEGIS, Spell.MIRROR_WARD, Spell.DAWNFLARE, Spell.STONE_FORM, Spell.ORBIT_WARDS, Spell.COUNTERSPELL, Spell.SANCTUARY, Spell.SALT_CIRCLE, Spell.BOTTLED_SPELL, Spell.LAST_CANDLE));
		pick(book, random, 1, among(from, Spell.BLINK, Spell.RAVEN_FORM, Spell.PHANTOM_DOUBLE, Spell.BORROWED_TIME, Spell.TRADING_PLACES, Spell.SHADOW_SWIM, Spell.GOLDEN_THREAD, Spell.WINGS_OF_WAX));
		pick(book, random, 1, among(from, Spell.EMBER_LASH, Spell.FROST_FANGS, Spell.PHOENIX_RISE, Spell.MOON_CHAKRAM, Spell.REAPERS_CRESCENT, Spell.BAD_PENNY)); // one cheap, quick spell
		List<Spell> rest = new ArrayList<>(from);
		rest.removeIf(spell -> spell.kind != SpellKind.ASSAULT || spell.needsRelic());
		pick(book, random, Spellbook.SLOTS - book.size(), rest);
		return book;
	}

	private static List<Spell> among(Collection<Spell> from, Spell... spells) {
		return Arrays.stream(spells).filter(from::contains).toList();
	}

	/** One mage in four turns up carrying a relic. */
	private static Set<Spell> arm(Mannequin mage, Random random) {
		if (random.nextInt(4) != 0) {
			return randomBook(random);
		}
		List<Spell> mythics = new ArrayList<>(MagusItems.RELICS.keySet());
		Spell spell = mythics.get(random.nextInt(mythics.size()));
		mage.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(MagusItems.RELICS.get(spell)));
		return randomBook(random, Spell.LEARNABLE, spell);
	}

	private static void pick(Set<Spell> book, Random random, int count, Collection<Spell> from) {
		List<Spell> left = new ArrayList<>(from);
		left.removeAll(book);
		Collections.shuffle(left, random);
		left.stream().distinct().limit(count).forEach(book::add);
	}

	private static Component describe(Mannequin mage, Set<Spell> book) {
		MutableComponent line = mage.getCustomName().copy().append(": ");
		boolean more = false;
		for (Spell spell : book) {
			if (more) {
				line.append(", ");
			}
			line.append(spell.title().copy().withColor(spell.colour));
			more = true;
		}
		return line;
	}

	public LivingEntity winner() {
		return winner;
	}

	public LivingEntity first() {
		return first.self;
	}

	public LivingEntity second() {
		return second.self;
	}

	private void showBars() {
		List<LivingEntity> mages = List.of(first.self, second.self);
		for (int i = 0; i < 2; i++) {
			ServerBossEvent bar = bars.get(i);
			bar.setProgress(Math.clamp(mages.get(i).getHealth() / HEALTH, 0, 1));
			if (time % 20 == 0) {
				for (ServerPlayer player : level.players()) {
					if (player.distanceToSqr(centre) < 48 * 48) {
						bar.addPlayer(player);
					} else {
						bar.removePlayer(player);
					}
				}
			}
		}
	}

	@Override
	public boolean tick() {
		if (viewer.isRemoved() || viewer.level() != level) {
			return false;
		}
		time++;
		showBars();
		if (endIn >= 0) {
			return endIn-- > 0;
		}
		boolean firstUp = first.self.isAlive();
		boolean secondUp = second.self.isAlive();
		if (firstUp && secondUp && time < TIME_LIMIT) {
			if (time > 30) {
				first.tick();
				second.tick();
			}
			return true;
		}
		endIn = 80;
		if (firstUp == secondUp && first.self.getHealth() == second.self.getHealth()) {
			viewer.sendSystemMessage(Component.translatable("commands.projectmagus.exhibition.draw"));
			return true;
		}
		winner = first.self.getHealth() > second.self.getHealth() ? first.self : second.self;
		MagusNetworking.animate(winner, "victory");
		viewer.sendSystemMessage(Component.translatable("commands.projectmagus.exhibition.winner", winner.getCustomName(), String.format(java.util.Locale.ROOT, "%.0f", Math.ceil(winner.getHealth() / 2))));
		return true;
	}

	@Override
	public void onCast(CasterState state) {
		if (state.caster == first.self) {
			second.onFoeCast(state);
		} else if (state.caster == second.self) {
			first.onFoeCast(state);
		}
	}

	@Override
	public void onStrike(CasterState state, Strikes.Kind kind) {
		if (state.caster == first.self) {
			second.onFoeStrike(kind);
		} else if (state.caster == second.self) {
			first.onFoeStrike(kind);
		}
	}

	@Override
	public void finish() {
		bars.forEach(ServerBossEvent::removeAllPlayers);
		for (Mannequin mage : List.of(first.self, second.self)) {
			if (!mage.isRemoved()) {
				mage.discard();
			}
		}
		if (cinematic && !viewer.isRemoved()) {
			MagusNetworking.send(viewer, new MagusNetworking.Cinematic(false, false, -1, -1, Vec3.ZERO, 0));
		}
	}

	@Override
	public boolean involves(LivingEntity entity) {
		return entity == first.self || entity == second.self;
	}

	@Override
	public boolean watchedBy(ServerPlayer player) {
		return player == viewer;
	}
}
