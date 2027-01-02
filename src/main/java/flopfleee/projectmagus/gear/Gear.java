package flopfleee.projectmagus.gear;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * What somebody is wearing, and what it does for them. It all counts against monsters, hardly any of it counts against
 * other people, and none of it counts in a 2D match: nobody should lose a duel to somebody's armour.
 */
public final class Gear {
	/** How much of it is left when the other side is a person. */
	public static final float AGAINST_PEOPLE = 0.25F;
	/** The most anybody can ever have over somebody else, however long this goes on for. */
	public static final float MOST_OVER_PEOPLE = 0.15F;
	private static final int FIGHTING = 200;

	/** Power, ward and haste and poise are shares; mana is mana. */
	public record Stats(float power, float ward, float mana, float haste, float poise, int pieces) {
		public static final Stats NONE = new Stats(0, 0, 0, 0, 0, 0);
	}

	/** A patch of floor that somebody in the whole set has been over. */
	private record Ember(ServerLevel level, LivingEntity by, Vec3 at, int until) {
	}

	private static final List<Ember> EMBERS = new ArrayList<>();

	private Gear() {
	}

	public static void init() {
		Made.init();
		Charms.init();
		Knacks.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			int now = server.getTickCount();
			EMBERS.removeIf(ember -> ember.until < now || ember.by.isRemoved());
			if (now % 10 != 0) {
				return;
			}
			for (Ember ember : List.copyOf(EMBERS)) {
				for (LivingEntity near : ember.level.getEntitiesOfClass(LivingEntity.class, new AABB(ember.at, ember.at).inflate(1.1, 1.2, 1.1))) {
					if (near != ember.by && SpellEngine.canHarm(ember.by, near)) {
						near.igniteForSeconds(2);
						SpellEngine.strike(ember.by, near, ember.by, "still_hot", person(near) ? 2 * AGAINST_PEOPLE : 2, Vec3.ZERO);
					}
				}
			}
		});
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			if (server.getTickCount() == 1) {
				EMBERS.clear();
			}
		});
	}

	public static Stats of(LivingEntity entity) {
		float power = 0, ward = 0, mana = 0, haste = 0, poise = 0;
		int pieces = 0;
		for (Piece piece : Piece.ALL) {
			net.minecraft.world.item.ItemStack stack = entity.getItemBySlot(piece.slot);
			Made made = Made.of(stack);
			if (made == null || made.piece() != piece) {
				continue;
			}
			float worth = made.worth();
			Wear wear = Wear.of(stack);
			if (wear != null) {
				power += wear.power * worth;
				ward += wear.ward * worth;
				mana += wear.mana * worth;
				haste += wear.haste * worth;
				poise += wear.poise * worth;
				continue;
			}
			pieces++;
			power += piece.power * worth;
			ward += piece.ward * worth;
			mana += piece.mana * worth;
			haste += piece.haste * worth;
			poise += piece.poise * worth;
		}
		for (int i = 0; i < 2; i++) {
			Charm charm = Charm.of(Charms.of(entity).get(i == 1));
			if (charm != null) {
				Stats stats = charm.stats();
				power += stats.power;
				ward += stats.ward;
				mana += stats.mana;
				haste += stats.haste;
				poise += stats.poise;
			}
		}
		return new Stats(power, ward, mana, haste, poise, pieces);
	}

	/** What a piece gives by itself. */
	public static Stats of(Made made) {
		Piece p = made.piece();
		float w = made.worth();
		return new Stats(p.power * w, p.ward * w, p.mana * w, p.haste * w, p.poise * w, 1);
	}

	public static boolean person(LivingEntity entity) {
		return entity instanceof Player || entity instanceof Mannequin;
	}

	private static float share(LivingEntity wearer, LivingEntity other, float stat) {
		CasterState state = SpellEngine.peek(wearer);
		if (stat == 0 || state != null && state.inArena) {
			return 0;
		}
		return other != null && person(other) ? Math.min(MOST_OVER_PEOPLE, stat * AGAINST_PEOPLE) : stat;
	}

	/** The same, for things that aren't about anybody in particular: it goes by who they were last fighting. */
	private static float share(LivingEntity wearer, float stat) {
		CasterState state = SpellEngine.peek(wearer);
		if (stat == 0 || state != null && state.inArena) {
			return 0;
		}
		return state != null && state.foughtPerson > wearer.tickCount ? Math.min(MOST_OVER_PEOPLE, stat * AGAINST_PEOPLE) : stat;
	}

	// ------------------------------------------------------------------ what the engine asks

	public static float might(LivingEntity caster, LivingEntity victim) {
		if (person(caster) && person(victim)) {
			fought(caster);
			fought(victim);
		}
		return (1 + share(caster, victim, of(caster).power + Knacks.bonus(caster, victim))) * Charms.chase(caster, victim);
	}

	private static void fought(LivingEntity entity) {
		SpellEngine.state(entity).foughtPerson = entity.tickCount + FIGHTING;
	}

	/** What is left of a blow once it has gone through what they are wearing. */
	public static float soak(LivingEntity victim, LivingEntity by, float amount) {
		return Charms.shrug(victim, by, amount * (1 - Math.min(0.6F, share(victim, by, of(victim).ward + Knacks.guard(victim)))));
	}

	public static float mana(LivingEntity caster) {
		CasterState state = SpellEngine.peek(caster);
		return state != null && state.inArena ? 0 : Math.round(of(caster).mana);
	}

	public static float wait(LivingEntity caster) {
		return 1 - Math.min(0.4F, share(caster, of(caster).haste + Knacks.haste(caster)));
	}

	public static int steady(LivingEntity entity, int ticks) {
		return Math.round(ticks * (1 - Math.min(0.5F, share(entity, of(entity).poise + (flopfleee.projectmagus.item.Meal.has(entity, flopfleee.projectmagus.item.Meal.POTATO) ? 0.25F : 0)))));
	}

	/** Somebody in all five of them, going somewhere quickly. */
	public static void moved(CasterState state, Spell spell) {
		LivingEntity caster = state.caster;
		if (spell.kind == SpellKind.MOTION && !state.inArena) {
			Charms.moved(caster);
			Knacks.moved(state);
		}
		if (spell.kind == SpellKind.MOTION && !state.inArena && of(caster).pieces == Piece.ALL.length) {
			state.embers = 16;
		}
	}

	/** What somebody else's fist does, when you put your own weight behind it. */
	public static void slag(LivingEntity caster, LivingEntity victim) {
		CasterState state = SpellEngine.state(caster);
		if (state.inArena || !(caster.level() instanceof ServerLevel level) || !caster.getOffhandItem().is(flopfleee.projectmagus.item.MagusItems.FIRST_HAND) || caster.tickCount < state.slagAgain && caster.tickCount > state.slagAgain - 60) {
			return;
		}
		state.slagAgain = caster.tickCount + 30;
		Vec3 ahead = Vec3.directionFromRotation(0, caster.getYRot());
		Vec3 from = caster.position();
		MagusNetworking.effect(level, FxKind.KILN, caster, from, ahead, flopfleee.projectmagus.entity.FirstTryEntity.FX_SLAG);
		flopfleee.projectmagus.MagusSounds.play(level, from, flopfleee.projectmagus.MagusSounds.FORGE_POUR, 1.4F, 1.3F);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(7, 2.5, 7))) {
			Vec3 to = near.position().subtract(from).multiply(1, 0, 1);
			double along = to.dot(ahead);
			// Not at people. It was made for bigger things than that.
			if (near == caster || person(near) || along < 0 || along > 6.5 || to.subtract(ahead.scale(along)).length() > 1.3 + near.getBbWidth() / 2 || !SpellEngine.canHarm(caster, near)) {
				continue;
			}
			SpellEngine.strike(caster, near, caster, "still_hot", 5, near == victim ? Vec3.ZERO : ahead.scale(0.4).add(0, 0.25, 0));
			near.igniteForSeconds(3);
		}
	}

	public static void tick(CasterState state) {
		Knacks.tick(state);
		if (state.embers <= 0) {
			return;
		}
		state.embers--;
		LivingEntity caster = state.caster;
		if (state.embers % 2 == 0 && caster.level() instanceof ServerLevel level) {
			Vec3 at = caster.position();
			if (EMBERS.stream().noneMatch(ember -> ember.by == caster && ember.at.distanceToSqr(at) < 0.8)) {
				EMBERS.add(new Ember(level, caster, at, level.getServer().getTickCount() + 50));
				MagusNetworking.effect(level, FxKind.KILN, caster, at, Vec3.ZERO, 1);
			}
		}
	}
}
