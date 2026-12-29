package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Spellbook;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The barbed end of a chain. Flies dead straight; if it bites, the victim goes wherever the caster looks,
 * until the caster throws them, is hurt, or runs out of time.
 */
public class ChainEntity extends MagicEntity {
	public static final int FLYING = 0;
	public static final int BOUND = 1;
	public static final int BROKEN = 2;
	private static final double SPEED = 1.35;
	private static final double RANGE = 20;
	/** How long someone can be dragged about for. */
	private static final int HOLD_TICKS = 60;
	private static final double DRAG_SPEED = 1.2;
	private static final double HURL_SPEED = 1.75;

	private Vec3 direction = Vec3.ZERO;
	private double travelled;
	private float ownerHealth;
	private double reach;
	private boolean heavy;

	public ChainEntity(EntityType<? extends ChainEntity> type, Level level) {
		super(type, level);
	}

	public ChainEntity(ServerLevel level, LivingEntity owner, Vec3 pos, Vec3 direction) {
		this(MagusEntities.CHAIN, level);
		setup(owner, null, pos, owner.getYRot());
		this.direction = direction;
	}

	public boolean isHolding(LivingEntity victim) {
		return stage() == BOUND && getTarget() == victim;
	}

	public void snap() {
		if (stage() != BROKEN) {
			if (stage() == BOUND && getTarget() != null) {
				LivingEntity victim = getTarget();
				SpellEngine.setRooted(victim, 0);
				SpellEngine.hover(victim, false);
				if (victim.getDeltaMovement().length() > 0.6) {
					SpellEngine.launch(getOwner(), victim, victim.getDeltaMovement()); // they keep whatever swing they had
				}
				MagusNetworking.effect((ServerLevel) level(), FxKind.CHAIN_SNAP, getTarget(), position(), Vec3.ZERO, 1);
				MagusSounds.play((ServerLevel) level(), position(), MagusSounds.CHAIN_BIND, 0.9F, 1.5F);
			}
			setStage(BROKEN);
		}
		if (getOwner() != null) {
			CasterState state = SpellEngine.state(getOwner());
			if (state.chain == this) {
				state.chain = null;
				state.dirty = true;
				MagusNetworking.animate(getOwner(), "");
			}
		}
	}

	/** Lets go with a full-body swing, throwing the victim wherever the caster is looking. */
	public void hurl() {
		LivingEntity owner = getOwner();
		LivingEntity victim = getTarget();
		if (stage() != BOUND || owner == null || victim == null) {
			return;
		}
		ServerLevel level = (ServerLevel) level();
		if (!this.heavy) {
			Vec3 throwing = owner.getLookAngle().scale(HURL_SPEED).add(victim.getDeltaMovement().scale(0.4));
			victim.setDeltaMovement(Vec3.ZERO);
			snap();
			throwing = throwing.length() > 2.2 ? throwing.normalize().scale(2.2) : throwing;
			// Thrown upwards, they top out about seven blocks up: high enough to follow, not so high they are gone.
			SpellEngine.launch(owner, victim, new Vec3(throwing.x, Math.min(1.1, throwing.y), throwing.z));
			SpellEngine.stagger(victim, 12);
			MagusNetworking.animate(victim, "launched");
		} else {
			snap();
		}
		MagusNetworking.animate(owner, "chain_hurl");
		MagusSounds.play(level, owner.position(), MagusSounds.CHAIN_HURL, 1.4F, 1);
		MagusNetworking.effect(level, FxKind.HURL, victim, victim.getBoundingBox().getCenter(), owner.getLookAngle(), 1);
		SpellEngine.state(owner).hitConfirm = 20; // follow them straight up
	}

	/** Swings the victim towards the point the caster is looking at. Sneaking reels them in. */
	private void drag(LivingEntity owner, LivingEntity victim) {
		if (this.heavy) {
			return;
		}
		if (owner.isShiftKeyDown()) {
			this.reach = Math.max(2.4, this.reach - 0.3);
		}
		Vec3 goal = owner.getEyePosition().add(owner.getLookAngle().scale(this.reach)).subtract(0, victim.getBbHeight() / 2, 0);
		Vec3 pull = goal.subtract(victim.position()).scale(0.34);
		if (pull.length() > DRAG_SPEED) {
			pull = pull.normalize().scale(DRAG_SPEED);
		}
		SpellEngine.impulse(victim, victim.getDeltaMovement().scale(0.35).add(pull.scale(0.75)));
		victim.resetFallDistance();
		CasterState state = SpellEngine.state(victim);
		if (state.hurled <= 1) {
			state.lastPos = victim.position();
			state.hurlMotion = Vec3.ZERO;
		}
		state.hurled = 4; // being dragged into a wall counts as hitting it
		state.hurledBy = owner;
		state.hurledLevel = spellLevel();
	}

	@Override
	protected boolean slowable() {
		return stage() == FLYING;
	}

	@Override
	public void purge() {
		snap();
	}

	@Override
	protected void serverTick(ServerLevel level) {
		LivingEntity owner = getOwner();
		if (owner == null || !owner.isAlive()) {
			snap();
		}
		if (owner == null) {
			discard();
			return;
		}
		switch (stage()) {
			case FLYING -> fly(level, owner);
			case BOUND -> {
				LivingEntity victim = getTarget();
				// Hurting the caster loosens their grip.
				if (victim == null || !victim.isAlive() || this.stageTick > HOLD_TICKS || owner.getHealth() < this.ownerHealth - 2 || owner.distanceTo(victim) > RANGE + 6) {
					snap();
					return;
				}
				drag(owner, victim);
				setPos(victim.getBoundingBox().getCenter());
			}
			default -> {
				if (this.stageTick > 10) {
					discard();
				}
			}
		}
	}

	private void fly(ServerLevel level, LivingEntity owner) {
		Vec3 from = position();
		Vec3 to = from.add(this.direction.scale(SPEED));
		this.travelled += SPEED;
		if (this.travelled > RANGE) {
			snap();
			return;
		}
		SkullWallEntity wall = Wards.wallBetween(level, from, to, owner);
		if (wall != null) {
			wall.absorb(to, 3);
			snap();
			return;
		}
		if (level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
			snap();
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().expandTowards(to.subtract(from)).inflate(0.2), e -> SpellEngine.canHarm(owner, e))) {
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, from);
				// The chain comes back for the one who threw it.
				setOwner(victim);
				this.direction = owner.getBoundingBox().getCenter().subtract(from).normalize();
				this.travelled = 0;
				return;
			}
			if (SpellEngine.strike(owner, victim, this, "scarlet_chains", 3, Vec3.ZERO)) {
				setTarget(victim);
				this.ownerHealth = owner.getHealth();
				this.reach = Math.clamp(owner.distanceTo(victim), 3.2, 12);
				// Bosses and anything that shrugs off knockback can be held, but not thrown around.
				this.heavy = victim.getBbWidth() > 2.5F || victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE) >= 1;
				SpellEngine.setRooted(victim, HOLD_TICKS);
				SpellEngine.hover(victim, !this.heavy);
				CasterState holder = SpellEngine.state(owner);
				holder.chain = this;
				holder.dirty = true;
				MagusNetworking.animate(owner, "chain_hold");
				if (owner instanceof ServerPlayer player) {
					int slot = Spellbook.of(player).slots().indexOf(Spell.SCARLET_CHAINS.id());
					player.sendOverlayMessage(Component.translatable("hud.projectmagus.chain", Component.keybind("key.projectmagus.slot" + (slot + 1)), Component.keybind("key.sneak")));
				}
				SpellEngine.impulse(victim, new Vec3(0, Math.min(0, victim.getDeltaMovement().y), 0));
				setPos(victim.getBoundingBox().getCenter());
				setStage(BOUND);
				MagusSounds.play(level, position(), MagusSounds.CHAIN_BIND, 1.4F, 1);
				MagusNetworking.effect(level, FxKind.CHAIN_BIND, victim, position(), this.direction, 1);
				return;
			}
		}
		setPos(to);
	}

	/** Where the chain is anchored on the caster's side. */
	public Vec3 anchor() {
		return getOwner() == null ? position() : SpellActions.handPosition(getOwner());
	}
}
