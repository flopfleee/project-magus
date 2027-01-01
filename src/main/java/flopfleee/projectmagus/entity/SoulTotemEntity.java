package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Titan;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A pile of souls with a chain on it. While any of them stand, nothing touches the Duke, and no two of them break the same way. */
public class SoulTotemEntity extends Mob implements Titan {
	public enum Kind {
		/** Eats whatever is thrown at it, until it has eaten too much. */
		GLUTTONY(0xFF8A2A),
		/** Laughs at you. Only his own blows are heavy enough. */
		WRATH(0xFF3A2A),
		/** Won't be touched from a distance, and takes your mana if you come close. */
		GREED(0xFFD040),
		/** Can't be hurt by anybody who is looking at it. */
		PRIDE(0xC070FF);

		public static final Kind[] ALL = values();
		public final int colour;

		Kind(int colour) {
			this.colour = colour;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public enum State {
		WHOLE, BROKEN,
		/** Broken, but he has put a chain on it again and is drinking what is left. */
		SHACKLED
	}

	public static final float APPETITE = 40;
	private static final float DIGESTS = 0.1F;
	public static final int BLOWS = 2;
	public static final double ARM = 9;
	private static final float STEALS = 1.1F;
	public static final float SHACKLE = 24;
	private static final double BURST = 4.5;

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(SoulTotemEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(SoulTotemEntity.class, EntityDataSerializers.INT);
	/** How near it is to breaking, from 0 to 1. */
	private static final EntityDataAccessor<Float> STRAIN = SynchedEntityData.defineId(SoulTotemEntity.class, EntityDataSerializers.FLOAT);

	private ArchDukeEntity duke;
	private float eaten;
	private int blows;
	private int warned;

	// Client only.
	public float strainSeen;
	public int struckAt = -100;
	private int lastHurt;

	public SoulTotemEntity(EntityType<? extends SoulTotemEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 55).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(KIND, 0);
		builder.define(STATE, 0);
		builder.define(STRAIN, 0F);
	}

	void serve(ArchDukeEntity duke, Kind kind) {
		this.duke = duke;
		entityData.set(KIND, kind.ordinal());
		setHealth(getMaxHealth());
	}

	public Kind kind() {
		return Kind.ALL[entityData.get(KIND)];
	}

	public State state() {
		return State.values()[entityData.get(STATE)];
	}

	public float strain() {
		return entityData.get(STRAIN);
	}

	// ------------------------------------------------------------------ being hit

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			shatter(level);
			return true;
		}
		if (!(source.getEntity() instanceof LivingEntity by) || by == duke || by == this || state() == State.BROKEN) {
			return false;
		}
		if (state() == State.SHACKLED) {
			return wear(level, source, amount, SHACKLE);
		}
		switch (kind()) {
			case GLUTTONY -> {
				eaten += amount;
				entityData.set(STRAIN, Mth.clamp(eaten / APPETITE, 0, 1));
				MagusSounds.play(level, position(), MagusSounds.TOTEM_LAUGH, 1.4F, 0.7F + 0.5F * strain());
				show(level, ArchDukeEntity.FX_EATEN, new Vec3(strain(), 0, 0));
				if (eaten >= APPETITE) {
					shatter(level);
				}
				return true;
			}
			case WRATH -> {
				refuse(level, by);
				return false;
			}
			case GREED -> {
				if (by.position().subtract(position()).horizontalDistance() > ARM) {
					refuse(level, by);
					return false;
				}
				return wear(level, source, amount, getMaxHealth());
			}
			case PRIDE -> {
				if (watching(by)) {
					refuse(level, by);
					return false;
				}
				return wear(level, source, amount, getMaxHealth());
			}
		}
		return false;
	}

	/** Whether they can see it from where they are looking, near enough. */
	public boolean watching(LivingEntity by) {
		Vec3 to = position().add(0, 1.8, 0).subtract(by.getEyePosition());
		Vec3 look = by.getLookAngle();
		return to.multiply(1, 0, 1).normalize().dot(look.multiply(1, 0, 1).normalize()) > 0.35;
	}

	private boolean wear(ServerLevel level, DamageSource source, float amount, float whole) {
		if (getHealth() - amount <= 0) {
			shatter(level);
			return true;
		}
		boolean hurt = super.hurtServer(level, source, amount);
		entityData.set(STRAIN, Mth.clamp(1 - getHealth() / whole, 0, 1));
		return hurt;
	}

	private void refuse(ServerLevel level, LivingEntity by) {
		show(level, ArchDukeEntity.FX_REFUSED, by.getEyePosition().subtract(position().add(0, 1.6, 0)).normalize());
		if (tickCount - warned > 50 || warned == 0) {
			warned = tickCount;
			MagusSounds.play(level, position(), MagusSounds.TOTEM_LAUGH, 1.6F, 0.8F + 0.15F * kind().ordinal());
			if (by instanceof ServerPlayer player) {
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.totem." + kind().id()).withStyle(ChatFormatting.GOLD));
			}
		}
	}

	/** One of his own attacks has landed on it. */
	void clobber() {
		if (state() != State.WHOLE || kind() != Kind.WRATH && kind() != Kind.PRIDE || !(level() instanceof ServerLevel level)) {
			return;
		}
		// Pride was made to be looked at, not hit. It takes longer, but it goes the same way if nobody can find another.
		int most = kind() == Kind.PRIDE ? BLOWS * 2 : BLOWS;
		blows++;
		entityData.set(STRAIN, Math.max(strain(), (float) blows / most));
		show(level, ArchDukeEntity.FX_CRACKED, Vec3.ZERO);
		MagusSounds.play(level, position(), MagusSounds.TOTEM_BREAK, 1.6F, 1.3F);
		if (blows >= most) {
			shatter(level);
		}
	}

	private void shatter(ServerLevel level) {
		if (state() == State.BROKEN) {
			return;
		}
		boolean shackled = state() == State.SHACKLED;
		entityData.set(STATE, State.BROKEN.ordinal());
		entityData.set(STRAIN, 0F);
		MagusSounds.play(level, position(), shackled ? MagusSounds.DUKE_CHAIN : MagusSounds.TOTEM_BREAK, 3, shackled ? 0.7F : 1);
		show(level, shackled ? ArchDukeEntity.FX_CUT : ArchDukeEntity.FX_SHATTER, Vec3.ZERO);
		if (shackled) {
			if (duke != null) {
				duke.cut();
			}
			return;
		}
		MagusSounds.play(level, position(), MagusSounds.SOULS_FREE, 2.4F, 1);
		if (kind() == Kind.GLUTTONY && duke != null) {
			// All of it comes back out at once.
			for (LivingEntity near : duke.foes(position(), BURST)) {
				SpellEngine.strike(duke, near, this, "overfed", 7, near.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.9).add(0, 0.5, 0));
			}
		}
		if (duke != null) {
			duke.freed(this);
		}
	}

	void shackle() {
		setHealth(SHACKLE);
		entityData.set(STRAIN, 0F);
		entityData.set(STATE, State.SHACKLED.ordinal());
	}

	void unshackle() {
		if (state() == State.SHACKLED) {
			entityData.set(STATE, State.BROKEN.ordinal());
			entityData.set(STRAIN, 0F);
		}
	}

	void show(ServerLevel level, int what, Vec3 more) {
		flopfleee.projectmagus.net.MagusNetworking.effect(level, flopfleee.projectmagus.net.FxKind.DUKE, this, position(), more, what);
	}

	// ------------------------------------------------------------------ every tick

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			if (hurtTime > lastHurt) {
				struckAt = tickCount;
			}
			lastHurt = hurtTime;
			strainSeen += (strain() - strainSeen) * 0.2F;
			return;
		}
		clearFire();
		setDeltaMovement(Vec3.ZERO);
		if (duke == null || duke.isRemoved()) {
			discard();
			return;
		}
		if (state() != State.WHOLE || !isAlive()) {
			return;
		}
		if (kind() == Kind.GLUTTONY && eaten > 0) {
			eaten = Math.max(0, eaten - DIGESTS);
			entityData.set(STRAIN, Mth.clamp(eaten / APPETITE, 0, 1));
		}
		if (kind() == Kind.GREED) {
			for (LivingEntity near : duke.foes(position(), ARM)) {
				CasterState theirs = SpellEngine.state(near);
				if (theirs.mana > 0) {
					theirs.mana = Math.max(0, theirs.mana - STEALS);
					theirs.dirty = true;
				}
				if (tickCount % 6 == 0) {
					show(level, ArchDukeEntity.FX_STOLEN, near.getBoundingBox().getCenter().subtract(position()));
				}
			}
		}
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage) {
	}

	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage, boolean blocked) {
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void checkDespawn() {
	}

	// ------------------------------------------------------------------ too heavy to be thrown

	@Override
	public void jolt(int ticks) {
	}

	@Override
	public float might(Spell spell) {
		return 1;
	}

	@Override
	public float frailty(Spell spell) {
		return 1;
	}

	@Override
	public ServerPlayer witness() {
		return null;
	}

	@Override
	public void scar(BlockPos pos, BlockState before, BlockState after) {
	}
}
