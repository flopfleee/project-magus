package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Two attacks locked together. {@link #power()} says where they meet: 0 is half way, 1 is in the second mage's face and -1
 * in the first's. Every press moves it a little. If it gets all the way, or somebody is ahead when time runs out, they win.
 */
public class ClashEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> SPELLS = SynchedEntityData.defineId(ClashEntity.class, EntityDataSerializers.INT);

	public static final int LOCKED = 0;
	public static final int OVER = 1;
	public static final int LASTS = 70;
	/** From here on every press counts for more, so it is never over until it is over. */
	public static final int FRENZY = 45;
	/** Nobody can press faster than this many ticks apart, whatever their finger or their software says. */
	private static final int FASTEST = 2;
	private static final float PRESS = 0.09F;
	private static final float DRAW = 0.1F;

	private final int[] lastPress = {-10, -10};
	private final float[] health = new float[2];
	private float speed;
	/** Client only: where they met last tick, for smooth drawing. */
	public float powerOld;

	public ClashEntity(EntityType<? extends ClashEntity> type, Level level) {
		super(type, level);
	}

	public ClashEntity(ServerLevel level, LivingEntity first, Spell firstSpell, LivingEntity second, Spell secondSpell) {
		this(MagusEntities.CLASH, level);
		Vec3 middle = hands(first, 1).lerp(hands(second, 1), 0.5);
		setup(first, second, middle, first.getYRot());
		this.entityData.set(SPELLS, firstSpell.ordinal() << 8 | secondSpell.ordinal());
		this.health[0] = first.getHealth();
		this.health[1] = second.getHealth();
		for (LivingEntity fighter : new LivingEntity[] {first, second}) {
			MagusNetworking.animate(fighter, "clash");
		}
		MagusSounds.play(level, middle, MagusSounds.CLASH, 2.6F, 1);
		MagusNetworking.effect(level, FxKind.CLASH, this, middle, Vec3.ZERO, 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SPELLS, 0);
	}

	public Spell spell(boolean first) {
		int both = this.entityData.get(SPELLS);
		return Spell.byIndex(first ? both >> 8 : both & 255);
	}

	/** Where someone's hands are while they are holding it back. */
	public static Vec3 hands(LivingEntity fighter, float partial) {
		return fighter.getPosition(partial).add(0, fighter.getBbHeight() * 0.68, 0);
	}

	/** Where the two attacks meet. */
	public Vec3 meeting(float partial, float power) {
		if (getOwner() == null || getTarget() == null) {
			return position();
		}
		Vec3 from = hands(getOwner(), partial);
		Vec3 to = hands(getTarget(), partial);
		Vec3 way = to.subtract(from).normalize().scale(0.9);
		return from.add(way).lerp(to.subtract(way), (power + 1) / 2);
	}

	/** One press of the button. */
	public void push(LivingEntity fighter) {
		int side = fighter == getOwner() ? 0 : fighter == getTarget() ? 1 : -1;
		if (side < 0 || stage() != LOCKED || this.tickCount - this.lastPress[side] < FASTEST) {
			return;
		}
		this.lastPress[side] = this.tickCount;
		// A dearer spell has a little more weight behind it, but not enough to win by itself.
		float weight = 1 + 0.05F * (spell(side == 0).tier.level - 1);
		this.speed += (side == 0 ? 1 : -1) * PRESS * weight * (this.tickCount > FRENZY ? 1.6F : 1) * 0.5F;
	}

	@Override
	public void purge() {
		// It would take more than a flash of light.
	}

	@Override
	protected void serverTick(ServerLevel level) {
		if (stage() == OVER) {
			if (this.stageTick > 4) {
				discard();
			}
			return;
		}
		LivingEntity[] pair = {getOwner(), getTarget()};
		for (int side = 0; side < 2; side++) {
			LivingEntity one = pair[side];
			LivingEntity other = pair[1 - side];
			if (one == null || !one.isAlive() || one.level() != level || SpellEngine.state(one).held || SpellEngine.state(one).clash != this) {
				end(level, null, null);
				return;
			}
			if (one.getHealth() < this.health[side] - 2 && other != null && other.isAlive()) {
				end(level, other, one); // somebody else got to them, and that was that
				return;
			}
		}
		for (int side = 0; side < 2; side++) {
			LivingEntity fighter = pair[side];
			CasterState state = SpellEngine.state(fighter);
			SpellEngine.setRooted(fighter, 3);
			SpellEngine.hover(fighter, !fighter.onGround());
			state.featherFall = Math.max(state.featherFall, 20);
			if (!(fighter instanceof Player player) || !player.onGround()) {
				SpellEngine.impulse(fighter, Vec3.ZERO);
			}
			this.health[side] = fighter.getHealth();
			if (!(fighter instanceof Player) && this.tickCount > 6 && level.getRandom().nextFloat() < state.mash / 20) {
				push(fighter);
			}
		}
		this.speed *= 0.55F;
		float now = Math.clamp(power() + this.speed, -1, 1);
		setPower(now);
		setPos(meeting(1, now));
		if (this.tickCount % 12 == 0) {
			Rubble.scorch(pair[0], position(), 1.5, 1);
		}
		if (Math.abs(now) >= 1 || this.tickCount >= LASTS) {
			boolean draw = Math.abs(now) < DRAW;
			LivingEntity winner = now > 0 ? pair[0] : pair[1];
			end(level, draw ? null : winner, draw ? null : winner == pair[0] ? pair[1] : pair[0]);
			if (draw) {
				burst(level, pair);
			}
		}
	}

	private void end(ServerLevel level, LivingEntity winner, LivingEntity loser) {
		setStage(OVER);
		for (LivingEntity fighter : new LivingEntity[] {getOwner(), getTarget()}) {
			if (fighter != null) {
				CasterState state = SpellEngine.state(fighter);
				if (state.clash == this) {
					state.clash = null;
				}
				SpellEngine.setRooted(fighter, 0);
				SpellEngine.hover(fighter, false);
				MagusNetworking.animate(fighter, winner == fighter ? "clash_win" : "");
			}
		}
		if (winner == null) {
			return;
		}
		// Theirs, and yours, all at once.
		Spell spell = spell(winner == getOwner());
		Vec3 at = loser.getBoundingBox().getCenter();
		Vec3 way = at.subtract(hands(winner, 1));
		Vec3 flat = way.multiply(1, 0, 1).normalize();
		MagusNetworking.effect(level, FxKind.CLASH, winner, hands(winner, 1), way, 100 + spell.ordinal());
		MagusSounds.play(level, at, MagusSounds.CLASH_WIN, 2.6F, 1);
		SpellEngine.stagger(loser, 24);
		SpellEngine.strike(winner, loser, winner, spell.id(), 9, flat.scale(SpellEngine.state(loser).inArena ? 1.0 : 1.5).add(0, 0.55, 0));
		SpellEngine.stagger(loser, 24);
		MagusNetworking.animate(loser, "launched");
		CasterState state = SpellEngine.state(winner);
		state.hitConfirm = Math.max(state.hitConfirm, 20); // go and finish it
		Mastery.earn(winner, 10);
		Rubble.crater(winner, loser.position().add(0, 0.3, 0), 3, 0.6);
	}

	/** Neither would give, so it takes it out on both of them. */
	private void burst(ServerLevel level, LivingEntity[] pair) {
		Vec3 at = position();
		MagusNetworking.effect(level, FxKind.CLASH, this, at, Vec3.ZERO, 1);
		MagusSounds.play(level, at, MagusSounds.CLASH_WIN, 2.6F, 0.8F);
		Rubble.crater(pair[0], at.subtract(0, 0.8, 0), 2.6, 0.6);
		for (LivingEntity fighter : pair) {
			Vec3 away = fighter.position().subtract(at).multiply(1, 0, 1).normalize();
			SpellEngine.impulse(fighter, away.scale(SpellEngine.state(fighter).inArena ? 0.8 : 1.1).add(0, 0.42, 0));
			SpellEngine.stagger(fighter, 10);
		}
	}
}
