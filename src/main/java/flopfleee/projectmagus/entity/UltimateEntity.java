package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.Arcana;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Rubble;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Targeting;
import flopfleee.projectmagus.magic.Wards;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The four ultimates while they last: a body of fire, a room with no light in it, everyone else's hour, and a pack of cards. */
public class UltimateEntity extends MagicEntity {
	private static final EntityDataAccessor<Integer> SPELL = SynchedEntityData.defineId(UltimateEntity.class, EntityDataSerializers.INT);
	/** 0 for the thing itself. Otherwise it is one card that has been thrown, and this is which. */
	private static final EntityDataAccessor<Integer> CARD = SynchedEntityData.defineId(UltimateEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SHOWN = SynchedEntityData.defineId(UltimateEntity.class, EntityDataSerializers.BOOLEAN);

	public static final int LIVE = 0;
	public static final int ENDING = 1;

	public static final double DARK_RADIUS = 12;
	public static final double HOUR_RADIUS = 14;
	public static final int CARDS = 21;
	private static final double TRAIL = 1.7;
	private static final double BLAST = 6;

	private Vec3 direction = Vec3.ZERO;
	private int shownFor;
	private int owed;
	private float health;
	private int length;
	private final Map<Integer, Integer> touched = new HashMap<>();

	public UltimateEntity(EntityType<? extends UltimateEntity> type, Level level) {
		super(type, level);
		this.trailLength = 6;
	}

	public UltimateEntity(ServerLevel level, Spell spell, LivingEntity owner) {
		this(MagusEntities.ULTIMATE, level);
		setup(owner, null, spell == Spell.LIGHTS_OUT ? SpellActions.ground(level, owner.position(), 6) : owner.position(), owner.getYRot());
		this.entityData.set(SPELL, spell.ordinal());
		this.health = owner.getHealth();
		this.length = flopfleee.projectmagus.magic.Damnation.has(owner, flopfleee.projectmagus.magic.Sin.ENCORE) ? lasts(spell) * 13 / 10 : lasts(spell);
		setPower(CARDS);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder data) {
		super.defineSynchedData(data);
		data.define(SPELL, 0);
		data.define(CARD, 0);
		data.define(SHOWN, false);
	}

	public Spell spell() {
		return Spell.byIndex(this.entityData.get(SPELL));
	}

	public int card() {
		return this.entityData.get(CARD);
	}

	/** In the dark: whether everyone can see them just now. */
	public boolean isShown() {
		return this.entityData.get(SHOWN);
	}

	public boolean isLive() {
		return isAlive() && stage() == LIVE;
	}

	/** How long each one lasts. */
	public static int lasts(Spell spell) {
		return switch (spell) {
			case LIVING_FLAME -> 180;
			case LIGHTS_OUT -> 160;
			case STOLEN_HOUR -> 140;
			default -> 200;
		};
	}

	private void show(Vec3 at, Vec3 dir) {
		Arcana.show((ServerLevel) level(), spell(), this, at, dir);
	}

	private void finish() {
		setStage(ENDING);
	}

	@Override
	protected boolean slowable() {
		return card() > 0;
	}

	@Override
	public void purge() {
		// A great light is exactly what the dark can't stand, and it blows the cards about. The rest are past caring.
		if (card() > 0 || spell() == Spell.LIGHTS_OUT) {
			finish();
		}
	}

	/** Something wet went over them. */
	public void douse() {
		if (spell() == Spell.LIVING_FLAME && isLive()) {
			show(position().add(0, 1, 0), new Vec3(3, 0, 0));
			MagusSounds.play((ServerLevel) level(), position(), MagusSounds.FIZZLE, 1.8F, 0.6F);
			finish();
		}
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (stage() == ENDING || owner == null || !owner.isAlive() || owner.level() != level) {
			if (stage() != ENDING) {
				finish();
			} else if (this.stageTick > 14) {
				discard();
			}
			return;
		}
		if (card() > 0) {
			fly(level, owner);
			return;
		}
		if (spell() != Spell.LIGHTS_OUT) {
			setPos(owner.position());
			setYRot(owner.getYRot());
		}
		switch (spell()) {
			case LIVING_FLAME -> flame(level, owner);
			case LIGHTS_OUT -> dark(level, owner);
			case STOLEN_HOUR -> hour(level, owner);
			case FULL_DECK -> deck(level, owner);
			default -> finish();
		}
		if (isLive() && this.tickCount >= this.length) {
			if (spell() == Spell.LIVING_FLAME) {
				explode(level, owner, 8);
			} else if (spell() == Spell.FULL_DECK) {
				deal(Math.min(8, (int) power())); // whatever is left, all at once
				this.owed = 0;
			}
			finish();
		}
	}

	private Iterable<LivingEntity> foes(ServerLevel level, double radius) {
		LivingEntity owner = getOwner();
		return level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(radius, radius * 0.8, radius), e -> SpellEngine.canHarm(owner, e) && e.distanceTo(this) < radius);
	}

	// ------------------------------------------------------------------ Living Flame

	private void flame(ServerLevel level, LivingEntity owner) {
		if (owner.isInWaterOrRain() && owner.isInWater()) {
			douse();
			return;
		}
		owner.clearFire(); // they are the fire
		for (LivingEntity foe : foes(level, TRAIL)) {
			if (this.tickCount - this.touched.getOrDefault(foe.getId(), -99) >= 10) {
				this.touched.put(foe.getId(), this.tickCount);
				SpellEngine.strike(owner, foe, this, "living_flame", 1.5F, Vec3.ZERO);
				foe.igniteForSeconds(3);
			}
		}
		if (this.tickCount % 7 == 0 && owner.onGround()) {
			Rubble.scorch(owner, owner.position().subtract(owner.getLookAngle().multiply(1, 0, 1).scale(1.4)), 0.7, 1);
		}
	}

	/** They should have died. @return whether they got up instead */
	public boolean rise() {
		LivingEntity owner = getOwner();
		if (!isLive() || owner == null) {
			return false;
		}
		owner.setHealth(owner.getMaxHealth() * 0.4F);
		CasterState state = SpellEngine.state(owner);
		state.invulnerable = 24;
		state.stagger = 0;
		explode((ServerLevel) level(), owner, 5);
		SpellEngine.impulse(owner, new Vec3(0, 0.7, 0));
		state.featherFall = Math.max(state.featherFall, 60);
		finish();
		return true;
	}

	private void explode(ServerLevel level, LivingEntity owner, float damage) {
		show(position().add(0, 0.8, 0), new Vec3(2, 0, 0));
		MagusSounds.play(level, position(), MagusSounds.of(Spell.LIVING_FLAME, true), 2.6F, 0.8F);
		for (LivingEntity foe : foes(level, BLAST)) {
			if (Wards.isParrying(foe, position().add(0, 1, 0))) {
				Wards.parried(foe, foe.getEyePosition());
				continue;
			}
			Vec3 away = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
			if (SpellEngine.strike(owner, foe, this, "living_flame", damage, away.scale(0.9).add(0, 0.5, 0))) {
				SpellEngine.stagger(foe, 14);
				foe.igniteForSeconds(5);
			}
		}
		Rubble.crater(owner, position(), 3, 0.6);
		Rubble.scorch(owner, position(), 5, 10);
	}

	// ------------------------------------------------------------------ Lights Out

	/** Lets everyone see them for a moment. */
	public void reveal(int ticks) {
		this.shownFor = Math.max(this.shownFor, ticks);
		this.entityData.set(SHOWN, true);
	}

	public boolean hides(LivingEntity from) {
		LivingEntity owner = getOwner();
		return isLive() && !isShown() && owner != null && owner.distanceTo(this) < DARK_RADIUS && from.distanceTo(owner) > 2.2;
	}

	private void dark(ServerLevel level, LivingEntity owner) {
		if (owner.getHealth() < this.health - 0.5F) {
			reveal(30); // hit something, somewhere in there
		}
		this.health = owner.getHealth();
		if (owner.distanceTo(this) >= DARK_RADIUS) {
			reveal(4);
		}
		if (this.shownFor > 0 && --this.shownFor == 0) {
			this.entityData.set(SHOWN, false);
		}
		if (this.tickCount % 5 == 0) {
			for (LivingEntity foe : foes(level, DARK_RADIUS)) {
				if (!(foe instanceof Player) && foe instanceof net.minecraft.world.entity.Mob mob && hides(foe)) {
					mob.setTarget(null);
				}
			}
			if (this.tickCount % 30 == 0 && !isShown()) {
				// Two footsteps, and a glint of something, if you are paying attention.
				MagusSounds.play(level, owner.position(), MagusSounds.STRIKE_SWING, 0.5F, 0.6F);
				show(owner.getEyePosition(), new Vec3(4, 0, 0));
			}
		}
	}

	// ------------------------------------------------------------------ Stolen Hour

	private void hour(ServerLevel level, LivingEntity owner) {
		CasterState mine = SpellEngine.state(owner);
		for (int i = 0; i < mine.cooldowns.length; i++) {
			mine.cooldowns[i] = Math.max(0, mine.cooldowns[i] - 3);
		}
		mine.dirty = mine.dirty || this.tickCount % 3 == 0;
		if (this.tickCount % 10 == 1) {
			owner.addEffect(new MobEffectInstance(MobEffects.SPEED, 14, 1, false, false, false));
		}
		for (LivingEntity foe : foes(level, HOUR_RADIUS)) {
			CasterState theirs = SpellEngine.state(foe);
			for (int i = 0; i < theirs.cooldowns.length; i++) {
				if (theirs.cooldowns[i] > 0 && this.tickCount % 2 == 0) {
					theirs.cooldowns[i]++; // every other minute of theirs goes to somebody else
				}
			}
			if (this.tickCount % 10 == 1) {
				foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 14, 1, false, false, false));
			}
		}
	}

	/** Whether somebody's stolen hour has hold of this spell. */
	static boolean slows(ServerLevel level, MagicEntity magic) {
		for (UltimateEntity hour : level.getEntitiesOfClass(UltimateEntity.class, new AABB(magic.position(), magic.position()).inflate(HOUR_RADIUS))) {
			if (hour.card() == 0 && hour.spell() == Spell.STOLEN_HOUR && hour.isLive() && magic.getOwner() != null && SpellEngine.canHarm(hour.getOwner(), magic.getOwner()) && hour.distanceTo(magic) < HOUR_RADIUS) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ Full Deck

	/** Throws some of what is left. */
	public void deal(int cards) {
		this.owed = Math.min((int) power(), this.owed + cards);
		while (stage() == LIVE && this.tickCount >= this.length && this.owed > 0) {
			toss((ServerLevel) level(), getOwner());
		}
	}

	private void deck(ServerLevel level, LivingEntity owner) {
		if (this.owed > 0 && this.tickCount % 2 == 0) {
			toss(level, owner);
		}
		if (this.tickCount % 24 == 0 && prey(owner) != null) {
			this.owed++;
		}
		if (power() < 1) {
			finish();
		}
	}

	private static LivingEntity prey(LivingEntity owner) {
		LivingEntity forced = SpellEngine.state(owner).forcedTarget;
		return forced != null ? forced.isAlive() && forced.distanceTo(owner) < 26 ? forced : null : Targeting.nearest(owner, 26);
	}

	private void toss(ServerLevel level, LivingEntity owner) {
		this.owed--;
		if (power() < 1) {
			return;
		}
		int which = (int) power();
		setPower(which - 1);
		UltimateEntity card = new UltimateEntity(level, Spell.FULL_DECK, owner);
		double angle = which * 2.4 + this.tickCount * 0.12;
		Vec3 from = owner.position().add(Math.cos(angle) * 1.5, 1.2, Math.sin(angle) * 1.5);
		card.entityData.set(CARD, which);
		card.setPos(from);
		LivingEntity prey = prey(owner);
		card.setTarget(prey);
		Vec3 out = new Vec3(Math.cos(angle), 0.35, Math.sin(angle));
		card.direction = out.scale(0.6).add(prey == null ? owner.getLookAngle() : prey.getBoundingBox().getCenter().subtract(from).normalize()).normalize();
		level.addFreshEntity(card);
		MagusSounds.play(level, from, MagusSounds.BLADE_THROW, 0.7F, 1.5F + level.getRandom().nextFloat() * 0.3F);
	}

	private void fly(ServerLevel level, LivingEntity owner) {
		if (this.tickCount > 44) {
			finish();
			return;
		}
		Vec3 from = position();
		LivingEntity prey = getTarget();
		if (prey != null && prey.isAlive() && this.tickCount > 3) {
			// They curve. They don't follow you round corners for ever.
			Vec3 want = prey.getBoundingBox().getCenter().subtract(from).normalize();
			this.direction = this.direction.lerp(want, this.direction.dot(want) < -0.2 ? 0.03 : Math.min(0.5, 0.16 + 0.03 * this.tickCount)).normalize();
		}
		Vec3 to = from.add(this.direction.scale(0.95));
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (wall != null) {
			wall.absorb(to, 1);
			finish();
			return;
		}
		if (level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
			finish();
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.8), e -> SpellEngine.canHarm(owner, e) && e.getBoundingBox().inflate(0.3).clip(from, to).isPresent())) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, from);
				setOwner(victim);
				setTarget(owner);
				this.tickCount = 4;
				this.direction = owner.getBoundingBox().getCenter().subtract(from).normalize();
				return;
			}
			if (SpellEngine.strike(owner, victim, this, "full_deck", 2.2F, this.direction.multiply(1, 0, 1).scale(0.08))) {
				SpellEngine.stagger(victim, 5);
			}
			show(victim.getBoundingBox().getCenter(), new Vec3(5, card(), 0));
			finish();
			return;
		}
		setPos(to);
	}
}
