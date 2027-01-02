package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusConfig;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.Mastery;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellActions;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import flopfleee.projectmagus.magic.Titan;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Noctharoth, the Dark Before Stars. Its spells are its own: each is an {@link Act}, and what they leave behind is in
 * {@link DarkArts}. Near the end it also throws back whatever has been cast at it, through the same engine as everybody else.
 */
public class NoctharothEntity extends Monster implements Titan {
	public enum Act {
		/** Coming up out of the floor. */
		ARRIVE(90, 0),
		NONE(0, 0),
		/** Limbs burst up under people, one after another. */
		GRASP(84, 1),
		/** Looks at someone, and what it looks at burns. */
		GAZE(120, 1),
		/** Puts out every light but a few. */
		ECLIPSE(0, 0),
		/** Breathes in. */
		SWALLOW(84, 2),
		/** Knocked off its balance, with its mouth hanging open. */
		KNEEL(96, 0),
		/** Three claws through the world, and the tears they leave. */
		REND(40, 1),
		/** Goes under, and comes up beneath someone. */
		SHADE_STEP(72, 1),
		/** Nails people's shadows to the floor. */
		SHADOWSTITCH(34, 1),
		/** Darkness closes in from every side, with one way out. */
		CLOSING_NIGHT(46, 1),
		/** Dead stars, and then the lines between them. */
		CONSTELLATION(44, 2),
		/** People's shadows get up and follow them. */
		OWN_SHADOW(36, 2),
		/** Nothing thrown at it arrives, until it is all thrown back. */
		VEIL(92, 2),
		/** Not to be looked at. */
		EYE(64, 2),
		/** Takes down the black sun, and drops it. */
		SUNFALL(124, 3);

		public final int ticks;
		/** The phase it first turns up in, or 0 for things that aren't attacks. */
		public final int phase;

		Act(int ticks, int phase) {
			this.ticks = ticks;
			this.phase = phase;
		}

		public String id() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	/** The spells that are its own, and nobody else's. */
	public static final List<Act> DARK = java.util.Arrays.stream(Act.values()).filter(act -> act.phase > 0).toList();

	/** What {@link FxKind#GOD} is showing. */
	public static final int FX_GRASP = 0;
	public static final int FX_GAZE = 1;
	public static final int FX_LIGHT = 2;
	public static final int FX_DEVOUR = 3;
	public static final int FX_SNAP = 4;
	public static final int FX_ROAR = 5;
	public static final int FX_DEATH = 6;
	public static final int FX_KNEEL = 7;
	public static final int FX_REND = 8;
	public static final int FX_STITCH = 9;
	public static final int FX_TORN = 10;
	public static final int FX_NIGHT = 11;
	public static final int FX_BURST = 12;
	public static final int FX_LINE = 13;
	public static final int FX_SHADE = 14;
	public static final int FX_BOLT = 15;
	public static final int FX_STEP = 16;
	public static final int FX_VEIL = 17;
	public static final int FX_EYE = 18;
	public static final int FX_EYE_OPEN = 19;
	public static final int FX_SUN = 20;
	public static final int FX_SUN_LAND = 21;

	public static final int EYE_OPENS = 42;
	public static final int STEP_LOCK = 38;
	public static final int STEP_RISE = 14;
	public static final int VEIL_TICKS = 58;
	/** How much it takes to make it drop the sun early. */
	private static final float SUN_BREAKS = 45;

	public static final int GRASP_TELL = 22;
	public static final double GRASP_RADIUS = 2.1;
	public static final int GAZE_TELL = 34;
	public static final double GAZE_RADIUS = 1.7;
	public static final double LIGHT_RADIUS = 3.4;
	public static final int WAVE = 76;
	public static final int SNAP_AT = 66;
	private static final double SNAP_REACH = 5.6;
	public static final int DYING = 110;
	/** Where its head is, for things that come out of its eyes. */
	public static final double HEAD = 11.5;
	private static final float POISE = 380;
	private static final double SIGHT = 72;

	/** Spells that take its body somewhere. It isn't steering while these go on. */
	private static final Set<Spell> LEAPS = EnumSet.of(Spell.RIFT_STRIKE, Spell.METEOR_DIVE, Spell.SKYBREAKER, Spell.BLINK, Spell.RAVEN_FORM, Spell.GOLDEN_THREAD, Spell.SHADOW_SWIM, Spell.PHOENIX_RISE);
	private static final Set<Spell> LIGHT = EnumSet.of(Spell.DAWNFLARE, Spell.SUNSPEAR, Spell.WORLDSPLITTER, Spell.HEAVENFALL, Spell.PHOENIX_RISE, Spell.SANCTUARY);

	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(NoctharothEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> CASTING = SynchedEntityData.defineId(NoctharothEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(NoctharothEntity.class, EntityDataSerializers.INT);

	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.projectmagus.noctharoth"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Map<BlockPos, Mending.Scar> scars = new HashMap<>();
	private final Map<Spell, Integer> told = new HashMap<>();
	private final Map<Act, Integer> done = new java.util.EnumMap<>(Act.class);
	private final List<DarkArts.Hazard> hazards = new ArrayList<>();
	/** What people have thrown at it. It remembers. */
	private final Set<Spell> stolen = EnumSet.noneOf(Spell.class);
	private Act last = Act.NONE;
	private Vec3 mark;
	private int drunk;
	private final Set<UUID> fought = new HashSet<>();
	private final List<Vec3> lights = new ArrayList<>();
	private final List<Grab> grabs = new ArrayList<>();
	private LivingEntity prey;
	private int preyFor;
	private int alone;
	private int actTick;
	private int rest = 30;
	private int waves;
	private float poise;
	private float hurtInAct;
	private float strength = 1;
	private float haste = 1;
	/** What it means to cast next, once it is close enough. */
	private Spell meaning;
	private int stalking;
	private int refused;
	private int sturdyFor;
	private int strafe = 1;
	private int wardRest = 60;
	private Vec3 gaze;
	private int heldFor;
	/** There's a second half to it. */
	private boolean risen;
	/** Set by tests and for films: it only does what it is told. */
	public boolean obedient;

	// Client only.
	public int actSince;
	public int castSince;
	public Vec3 gazeTo;
	public Vec3 gazeFrom;
	public int gazedAt = -100;
	public float awake;
	public float awakeBefore;
	private int lastAct = -1;
	private int lastCast = -1;

	private record Grab(Vec3 at, int due) {
	}

	public NoctharothEntity(EntityType<? extends NoctharothEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.xpReward = 1000;
		bar.setPlayBossMusic(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 6).add(Attributes.FOLLOW_RANGE, SIGHT);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACT, Act.ARRIVE.ordinal());
		builder.define(CASTING, -1);
		builder.define(PHASE, 1);
	}

	/** @param power how hard it hits. @param haste how quickly it follows one thing with another. */
	public void temper(float health, float power, float haste) {
		this.strength = power;
		this.haste = haste;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		setHealth(health);
	}

	public Act act() {
		return Act.values()[entityData.get(ACT)];
	}

	public Spell casting() {
		return Spell.byIndex(entityData.get(CASTING));
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	public List<Vec3> lights() {
		return lights;
	}

	/** How often it has cast each spell. */
	public Map<Spell, Integer> told() {
		return told;
	}

	public void setPrey(LivingEntity prey) {
		this.prey = prey;
		this.preyFor = 200;
	}

	// ------------------------------------------------------------------ being hit

	@Override
	public void jolt(int ticks) {
		if (act() == Act.ARRIVE || act() == Act.ECLIPSE || act() == Act.KNEEL || act() == Act.SHADE_STEP) {
			return;
		}
		poise += sturdyFor > 0 ? ticks * 0.3F : ticks;
		if (poise >= POISE) {
			begin(Act.KNEEL);
		}
	}

	@Override
	public float might(Spell spell) {
		if (spell == null) {
			return strength;
		}
		// The rarer it is, the harder it already hits. A god that did full damage with a Mythic would only ever need one.
		return strength * switch (spell.tier) {
			case COMMON -> 1.1F;
			case RARE -> 1.0F;
			case EPIC -> 0.9F;
			case LEGENDARY -> 0.75F;
			case MYTHIC, ULTIMATE, FORBIDDEN, HALLOWED -> 0.36F;
		};
	}

	@Override
	public float frailty(Spell spell) {
		return (act() == Act.KNEEL ? 1.6F : 1) * (spell != null && LIGHT.contains(spell) ? 1.5F : 1);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (source.getEntity() == null || source.getEntity() == this) {
			return false; // the world itself has nothing to say to it
		}
		if (act() == Act.VEIL && actTick < VEIL_TICKS && source.getEntity().distanceTo(this) > 7.5) {
			drink(source.getDirectEntity() == null ? source.getEntity().getEyePosition() : source.getDirectEntity().position());
			return false; // from out there, nothing gets through
		}
		if (act() == Act.KNEEL && !source.typeHolder().unwrapKey().filter(key -> key.identifier().getNamespace().equals("projectmagus")).isPresent()) {
			amount *= frailty(null);
		}
		// However hard the hit, it doesn't skip a part of itself.
		float floor = getMaxHealth() * (phase() == 1 ? 0.68F : phase() == 2 ? 0.34F : 0);
		boolean through = floor > 0 && amount >= getHealth() - floor;
		if (through) {
			amount = Math.max(1, getHealth() - floor);
		}
		float before = getHealth();
		boolean hurt = super.hurtServer(level, source, amount);
		float taken = before - getHealth();
		if (taken > 0) {
			hurtInAct += taken;
			if (source.getEntity() instanceof ServerPlayer player) {
				fought.add(player.getUUID());
			}
			if (act() == Act.SWALLOW && hurtInAct > 24 + 8 * phase()) {
				begin(Act.KNEEL); // hit hard enough in the mouth, it chokes
			}
			if (act() == Act.SUNFALL && actTick < DarkArts.SUN_LAND - 4 && hurtInAct > SUN_BREAKS * Math.max(1, getMaxHealth() / 500)) {
				begin(Act.KNEEL); // it can't hold on to the sun as well
			}
			if (floor > 0 && (through || getHealth() <= floor) && isAlive()) {
				setHealth(floor);
				entityData.set(PHASE, phase() + 1);
				begin(Act.ECLIPSE);
			}
		}
		return hurt;
	}

	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage) {
	}

	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage, boolean blocked) {
	}

	@Override
	public boolean canBeAffected(MobEffectInstance effect) {
		return effect.is(MobEffects.INVISIBILITY) || effect.is(MobEffects.GLOWING);
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean isPushedByFluid() {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean onClimbable() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void checkDespawn() {
	}

	// ------------------------------------------------------------------ the world it stands in

	@Override
	public ServerPlayer witness() {
		if (prey instanceof ServerPlayer player) {
			return player;
		}
		for (UUID id : fought) {
			if (((ServerLevel) level()).getPlayerByUUID(id) instanceof ServerPlayer player) {
				return player;
			}
		}
		return level().getNearestPlayer(getX(), getY(), getZ(), SIGHT, e -> true) instanceof ServerPlayer near ? near : null;
	}

	@Override
	public void scar(BlockPos pos, BlockState before, BlockState after) {
		Mending.Scar old = scars.get(pos);
		scars.put(pos.immutable(), new Mending.Scar(old == null ? before : old.before(), after));
	}

	public int scars() {
		return scars.size();
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel level && !scars.isEmpty()) {
			Mending.begin(level, scars);
			scars.clear();
		}
		bar.removeAllPlayers();
		super.remove(reason);
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	/** Moves itself; see {@link #drift}. */
	@Override
	public void travel(Vec3 input) {
	}

	private Vec3 floor() {
		Vec3 from = position().add(0, 2.5, 0);
		Vec3 found = SpellActions.ground((ServerLevel) level(), from, 14);
		// Over a drop, it stays level with whoever it is after.
		return found.y < from.y ? found : new Vec3(from.x, prey == null ? getY() : prey.getY(), from.z);
	}

	/** Slides over the ground as if it wasn't there, unless a spell has hold of it. */
	private void drift(CasterState state, Vec3 wanted) {
		boolean leaping = state.casting != null && LEAPS.contains(state.casting) || !onGround() && getDeltaMovement().y != 0 && state.casting != null;
		double ground = floor().y;
		Vec3 v = getDeltaMovement();
		if (leaping) {
			v = v.length() > 2 ? v.normalize().scale(2) : v;
			Vec3 to = position().add(v);
			setPos(to.x, Math.max(to.y, ground), to.z);
			setOnGround(to.y <= ground + 0.05 && v.y <= 0);
			setDeltaMovement(v.x * 0.9, onGround() ? 0 : (v.y - getGravity()) * 0.98, v.z * 0.9);
			return;
		}
		double drop = ground - getY();
		double y = Mth.clamp(drop, -0.9, 0.45);
		setPos(getX() + wanted.x, getY() + y, getZ() + wanted.z);
		setOnGround(Math.abs(drop - y) < 0.4);
		setDeltaMovement(new Vec3(wanted.x, 0, wanted.z));
	}

	private void face(Vec3 point, float speed) {
		Vec3 to = point.subtract(getEyePosition());
		float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
		float pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
		float turned = getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -speed, speed);
		setYRot(turned);
		setXRot(getXRot() + Mth.clamp(pitch - getXRot(), -speed, speed));
		setYHeadRot(turned);
		setYBodyRot(turned);
	}

	// ------------------------------------------------------------------ thinking

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (entityData.get(ACT) != lastAct) {
				lastAct = entityData.get(ACT);
				actSince = tickCount;
			}
			if (entityData.get(CASTING) != lastCast) {
				lastCast = entityData.get(CASTING);
				castSince = tickCount;
			}
			awakeBefore = awake;
			awake = Mth.approach(awake, phase() - 1, 0.03F);
			return;
		}
		clearFire(); // fire spells hurt it, but it doesn't burn
		if (isAlive()) {
			think((ServerLevel) level());
		}
	}

	private void think(ServerLevel level) {
		CasterState state = SpellEngine.state(this);
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		// The worst of the dark is kept for when it matters.
		bar.setDarkenScreen(act() == Act.ECLIPSE || phase() == 3);
		bar.setCreateWorldFog(act() == Act.ECLIPSE);
		state.freeCasting = true;
		state.featherFall = 20;
		entityData.set(CASTING, state.casting == null ? -1 : state.casting.ordinal());
		if (state.frozen > 0) {
			return; // even it can't argue with that one
		}
		choosePrey(level);
		state.forcedTarget = prey;
		shrugOff(level, state);
		tickGrabs(level);
		for (DarkArts.Hazard hazard : List.copyOf(hazards)) {
			if (!hazard.tick()) {
				hazards.remove(hazard);
			}
		}
		learn(level);
		actTick++;
		sturdyFor--;
		poise = Math.max(0, poise - 0.12F);
		if (prey == null) {
			if (act() == Act.ARRIVE) {
				tickAct(level, state);
			}
			drift(state, Vec3.ZERO);
			if (!obedient && ++alone > 240) {
				whisper("leaves");
				fade(level);
			}
			return;
		}
		alone = 0;
		Vec3 to = Decoys.seenAs(prey).getEyePosition();
		boolean locked = state.casting == Spell.UNMAKING && state.castTick >= Spell.UNMAKING.windup - 6 || state.casting == Spell.WORLDSPLITTER && !state.inWindup() || state.casting == Spell.RIFT_STRIKE && !state.inWindup();
		if (!locked && act() != Act.KNEEL) {
			face(to, state.casting == Spell.WYRMFIRE && !state.inWindup() ? 2.6F : act() == Act.GAZE ? 5 : act() == Act.REND && actTick > 12 ? 0 : 14);
		}
		if (act() != Act.NONE) {
			tickAct(level, state);
			return;
		}
		react(state);
		if (!obedient && (state.casting == null || state.inRecovery() && state.castTick >= state.casting.windup + state.casting.active + state.casting.recovery / 2)) {
			decide(state);
		}
		drift(state, steer(state));
	}

	private void choosePrey(ServerLevel level) {
		if (prey != null && (!prey.isAlive() || prey.isRemoved() || prey.level() != level || prey.distanceTo(this) > SIGHT || !SpellEngine.canHarm(this, prey))) {
			prey = null;
		}
		if (prey != null && --preyFor > 0 || tickCount % 5 != 0 && prey == null) {
			return;
		}
		List<LivingEntity> near = new ArrayList<>(level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(SIGHT), p -> SpellEngine.canHarm(this, p)));
		if (near.isEmpty()) {
			near.addAll(level.getEntitiesOfClass(Mannequin.class, getBoundingBox().inflate(SIGHT), m -> !Decoys.isDecoy(m) && SpellEngine.canHarm(this, m)));
		}
		if (!near.isEmpty()) {
			prey = near.get(getRandom().nextInt(near.size()));
			preyFor = 140 + getRandom().nextInt(120);
		}
	}

	/** Chains and strings hold it for a moment, and then they don't. */
	private void shrugOff(ServerLevel level, CasterState state) {
		boolean held = false;
		for (MagicEntity magic : level.getEntitiesOfClass(MagicEntity.class, getBoundingBox().inflate(4))) {
			if (magic instanceof ChainEntity chain && chain.isHolding(this) || magic instanceof ConjuredEntity strings && strings.spell() == Spell.PUPPET_STRINGS && strings.getTarget() == this || magic instanceof GraveEntity && magic.getOwner() != this) {
				held = true;
				if (heldFor > 16) {
					magic.purge();
					jolt(14);
				}
			}
		}
		heldFor = held ? heldFor + 1 : 0;
		if (state.rooted > 0 && heldFor == 0 && state.casting != Spell.STONE_FORM) {
			SpellEngine.setRooted(this, 0);
		}
	}

	/** Remembers what is thrown at it, for later. */
	private void learn(ServerLevel level) {
		if (tickCount % 3 != 0) {
			return;
		}
		for (LivingEntity one : people(40)) {
			Spell theirs = SpellEngine.state(one).casting;
			if (theirs != null && theirs.kind == SpellKind.ASSAULT && !theirs.isUltimate() && !theirs.isGiven()) {
				stolen.add(theirs);
			}
		}
	}

	public Set<Spell> stolen() {
		return stolen;
	}

	/** Draws the Veil when something is about to be thrown at it from a distance. */
	private void react(CasterState state) {
		wardRest--;
		CasterState theirs = SpellEngine.state(prey);
		if (obedient || phase() < 2 || wardRest > 0 || !theirs.inWindup() || theirs.casting.range < 12 || prey.distanceTo(this) < 8 || state.casting != null || getRandom().nextInt(4) != 0) {
			return;
		}
		begin(Act.VEIL);
	}

	private void decide(CasterState state) {
		if (state.hush > 0) {
			return;
		}
		if (meaning != null) {
			// Close in until the thing it has in mind will reach.
			if (gap() < reach(meaning) || ++stalking > 45) {
				Spell wanted = meaning;
				meaning = null;
				if (!tell(wanted)) {
					meaning = ++refused > 25 ? null : wanted;
					refused = meaning == null ? 0 : refused;
					return;
				}
				refused = 0;
				name(wanted.title());
				rest = 6;
			}
			return;
		}
		if (--rest > 0) {
			return;
		}
		if (phase() == 3 && getRandom().nextInt(3) == 0) {
			List<Spell> known = new ArrayList<>(stolen);
			known.removeIf(spell -> spell == Spell.HEAVENFALL && !MythicEntity.hasHeavens(level()));
			if (!known.isEmpty()) {
				meaning = known.get(getRandom().nextInt(known.size()));
				stalking = 0;
				return;
			}
		}
		begin(choose());
	}

	/** Whatever it has done least, but never the same thing twice running. */
	private Act choose() {
		List<Act> pool = new ArrayList<>();
		int least = Integer.MAX_VALUE;
		for (Act act : DARK) {
			if (act.phase > phase() || act == last) {
				continue;
			}
			int count = done.getOrDefault(act, 0);
			if (count < least) {
				least = count;
				pool.clear();
			}
			if (count == least) {
				pool.add(act);
			}
		}
		return pool.get(getRandom().nextInt(pool.size()));
	}

	/** How often it has done each of its own spells. */
	public Map<Act, Integer> done() {
		return done;
	}

	private void name(Component what) {
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.distanceTo(this) < SIGHT) {
				player.sendOverlayMessage(what.copy().withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
			}
		}
	}

	/** Where someone who knew what they were doing would be standing, or null if that is where they are. */
	public Vec3 refuge(LivingEntity who) {
		for (DarkArts.Hazard hazard : hazards) {
			Vec3 to = hazard.refuge(who);
			if (to != null) {
				return to;
			}
		}
		for (Grab grab : grabs) {
			Vec3 to = DarkArts.leave(who, grab.at, GRASP_RADIUS);
			if (to != null) {
				return to;
			}
		}
		if (act() == Act.SUNFALL && mark != null && actTick >= DarkArts.SUN_LOCK && actTick < DarkArts.SUN_LAND) {
			return DarkArts.leave(who, mark, DarkArts.SUN_RADIUS);
		}
		return lights.stream().min(java.util.Comparator.comparingDouble(light -> light.distanceToSqr(who.position()))).orElse(null);
	}

	/** Whether now is a good time to be looking somewhere else. */
	public boolean staring() {
		return act() == Act.EYE && actTick > 14 && actTick <= EYE_OPENS + 1;
	}

	/** From the edge of it to whoever it is after. */
	private double gap() {
		return prey == null ? 0 : prey.position().subtract(position()).horizontalDistance();
	}

	private static double reach(Spell spell) {
		return spell.range <= 0 || spell.kind != SpellKind.ASSAULT ? 30 : spell.range < 4 ? spell.range - 0.5 : spell.range * 0.8;
	}

	/** Casts something, whatever it is. */
	public boolean tell(Spell spell) {
		Vec3 aside = prey == null ? Vec3.ZERO : prey.position().subtract(position()).multiply(1, 0, 1).normalize().cross(new Vec3(0, 1, 0)).scale(strafe);
		if (prey != null) {
			face(Decoys.seenAs(prey).getEyePosition(), 60);
		}
		if (!SpellEngine.tryCast(this, spell, aside)) {
			SpellEngine.state(this).buffered = null;
			return false;
		}
		told.merge(spell, 1, Integer::sum);
		return true;
	}

	private Vec3 steer(CasterState state) {
		if (tickCount % 70 == 0 && getRandom().nextBoolean()) {
			strafe = -strafe;
		}
		Vec3 to = prey.position().subtract(position()).multiply(1, 0, 1);
		double distance = to.length();
		Vec3 dir = distance < 0.1 ? Vec3.ZERO : to.scale(1 / distance);
		double wanted = meaning != null ? reach(meaning) - 0.4 : 7;
		double speed = (meaning != null ? 0.38 : 0.16) + 0.03 * phase();
		double go = distance > wanted ? speed : distance < 4 && meaning == null ? -0.08 : 0;
		if (state.casting != null) {
			go *= state.casting.range > 0 && state.casting.range < 12 ? 0.6 : 0.2;
		}
		if (state.rooted > 0 || state.stasis > 0) {
			go *= 0.3;
		}
		return dir.scale(Math.min(go, Math.max(0, distance))).add(dir.cross(new Vec3(0, 1, 0)).scale(state.casting == null ? 0.07 * strafe : 0));
	}

	// ------------------------------------------------------------------ what only it can do

	/** Starts one of its own attacks, whatever else it was in the middle of. */
	public void begin(Act act) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		CasterState state = SpellEngine.state(this);
		if (state.casting != null) {
			SpellEngine.interrupt(state, 0);
		}
		entityData.set(ACT, act.ordinal());
		actTick = 0;
		hurtInAct = 0;
		mark = null;
		drunk = 0;
		if (act.phase > 0) {
			last = act;
			done.merge(act, 1, Integer::sum);
			name(Component.translatable("spell.projectmagus.dark." + act.id()));
		}
		meaning = null;
		rest = 20;
		switch (act) {
			case KNEEL -> {
				poise = 0;
				sturdyFor = 500;
				hazards.clear();
				lights.clear();
				MagusSounds.play(level, position(), MagusSounds.GOD_HURT, 5, 0.9F);
				show(FX_KNEEL, position(), Vec3.ZERO);
			}
			case ECLIPSE -> {
				waves = phase() == 2 ? 2 : 3;
				MagusSounds.play(level, position(), MagusSounds.GOD_ROAR, 6, 1);
				show(FX_ROAR, position(), Vec3.ZERO);
				whisper("eclipse" + phase());
			}
			case GRASP -> MagusSounds.play(level, position(), MagusSounds.GOD_WHISPER, 4, 1);
			case GAZE -> {
				gaze = null;
				MagusSounds.play(level, position(), MagusSounds.GOD_GAZE, 5, 1);
			}
			case SWALLOW -> MagusSounds.play(level, position(), MagusSounds.GOD_INHALE, 5, 1);
			case REND, CONSTELLATION, CLOSING_NIGHT, SHADOWSTITCH, OWN_SHADOW -> MagusSounds.play(level, position(), MagusSounds.DARK_CAST, 4, 0.85F + 0.06F * (act.ordinal() % 5));
			case SHADE_STEP -> MagusSounds.play(level, position(), MagusSounds.DARK_SINK, 4, 1);
			case VEIL -> {
				wardRest = 260;
				MagusSounds.play(level, position(), MagusSounds.DARK_VEIL, 4, 1);
				show(FX_VEIL, position(), new Vec3(VEIL_TICKS, 0, 0));
			}
			case EYE -> {
				MagusSounds.play(level, position(), MagusSounds.DARK_EYE, 5, 1);
				show(FX_EYE, position(), Vec3.ZERO);
			}
			case SUNFALL -> MagusSounds.play(level, position(), MagusSounds.DARK_SUN, 6, 1);
			default -> {
			}
		}
	}

	private void over() {
		entityData.set(ACT, Act.NONE.ordinal());
		actTick = 0;
		rest = Math.round((phase() == 1 ? 20 : phase() == 2 ? 11 : 4) * haste) + getRandom().nextInt(8);
	}

	private void show(int what, Vec3 at, Vec3 more) {
		show(what, at, more, null);
	}

	/** @param about who it is happening to, or null for itself */
	void show(int what, Vec3 at, Vec3 more, LivingEntity about) {
		MagusNetworking.effect((ServerLevel) level(), FxKind.GOD, about == null ? this : about, at, more, what);
	}

	private void whisper(String line) {
		Component text = Component.translatable("message.projectmagus.god." + line).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC);
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.distanceTo(this) < SIGHT) {
				player.sendSystemMessage(text);
			}
		}
	}

	List<LivingEntity> foes(double range) {
		return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range), e -> SpellEngine.canHarm(this, e) && !(e instanceof Mannequin decoy && Decoys.isDecoy(decoy)));
	}

	/** Only those worth the trouble: people, and whoever it is after. */
	private List<LivingEntity> people(double range) {
		return foes(range).stream().filter(e -> e == prey || e instanceof ServerPlayer || e instanceof Mannequin).toList();
	}

	private void tickAct(ServerLevel level, CasterState state) {
		int t = actTick;
		switch (act()) {
			case ARRIVE -> {
				state.invulnerable = Math.max(state.invulnerable, 2);
				if (t == 1) {
					MagusSounds.play(level, position(), MagusSounds.GOD_RISE, 6, 1);
				}
				if (t == 62) {
					MagusSounds.play(level, position(), MagusSounds.GOD_ROAR, 6, 1);
					show(FX_ROAR, position(), Vec3.ZERO);
					whisper("arrives");
				}
			}
			case GRASP -> {
				if (t >= 12 && t <= 72 && t % (phase() == 3 ? 9 : 12) == 0) {
					for (LivingEntity victim : people(40)) {
						// Where they will be, if they keep doing what they are doing.
						Vec3 lead = victim.getKnownMovement().multiply(1, 0, 1).scale(t % 24 == 0 ? 10 : 2);
						grab(level, victim.position().add(lead.length() > 5 ? lead.normalize().scale(5) : lead));
						for (int i = 0; i < phase(); i++) {
							double angle = getRandom().nextFloat() * Math.PI * 2;
							grab(level, victim.position().add(Math.cos(angle) * 5.5, 0, Math.sin(angle) * 5.5));
						}
					}
				}
			}
			case GAZE -> gaze(level, t);
			case ECLIPSE -> eclipse(level, state, t);
			case SWALLOW -> swallow(level, t);
			case REND -> {
				if (t == 12) {
					hazards.add(new DarkArts.Rend(this, prey.position()));
				}
			}
			case SHADOWSTITCH -> {
				if (t == 16) {
					people(36).stream().limit(4).forEach(victim -> hazards.add(new DarkArts.Stitch(this, victim)));
				}
			}
			case CLOSING_NIGHT -> {
				if (t == 14 || t == 44 && phase() == 3) {
					Vec3 at = prey.position().add(prey.getKnownMovement().multiply(8, 0, 8));
					hazards.add(new DarkArts.Night(this, at, getRandom().nextFloat() * Math.PI * 2));
				}
			}
			case CONSTELLATION -> {
				if (t == 14) {
					hazards.add(new DarkArts.Constellation(this, prey.position(), phase() == 3 ? 7 : 5, phase()));
				}
			}
			case OWN_SHADOW -> {
				if (t == 16) {
					people(36).stream().limit(4).forEach(victim -> hazards.add(new DarkArts.Shade(this, victim)));
				}
			}
			case SHADE_STEP -> shadeStep(level, state, t);
			case VEIL -> veil(level, t);
			case EYE -> eye(level, t);
			case SUNFALL -> sunfall(level, t);
			default -> {
			}
		}
		if (act() == Act.NONE) {
			return;
		}
		Vec3 wander = switch (act()) {
			case SWALLOW, GRASP, SHADOWSTITCH, OWN_SHADOW, CLOSING_NIGHT, CONSTELLATION, VEIL -> steer(state).scale(0.45);
			case SHADE_STEP -> mark == null ? steer(state).scale(0.2) : t < STEP_LOCK ? mark : Vec3.ZERO;
			default -> Vec3.ZERO;
		};
		drift(state, prey == null ? Vec3.ZERO : wander);
		if (act() != Act.ECLIPSE && t >= act().ticks) {
			over();
		}
	}

	private void grab(ServerLevel level, Vec3 at) {
		Vec3 spot = SpellActions.ground(level, at, 10);
		grabs.add(new Grab(spot, tickCount + GRASP_TELL));
		show(FX_GRASP, spot, Vec3.ZERO);
	}

	private void tickGrabs(ServerLevel level) {
		for (Grab grab : List.copyOf(grabs)) {
			if (tickCount < grab.due) {
				continue;
			}
			grabs.remove(grab);
			MagusSounds.play(level, grab.at, MagusSounds.GOD_LIMB, 1.8F, 0.85F + getRandom().nextFloat() * 0.3F);
			for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(grab.at, grab.at).inflate(GRASP_RADIUS, 0, GRASP_RADIUS).expandTowards(0, 5, 0), e -> SpellEngine.canHarm(this, e))) {
				if (victim.position().subtract(grab.at).horizontalDistance() > GRASP_RADIUS) {
					continue;
				}
				if (SpellEngine.strike(this, victim, this, "grasp_of_the_deep", 7, new Vec3(0, 0.95, 0))) {
					SpellEngine.stagger(victim, 12);
				}
			}
		}
	}

	private Vec3 headAt() {
		return position().add(0, HEAD, 0).add(Vec3.directionFromRotation(0, getYRot()).scale(2));
	}

	/** Chases them a little slower than they can run. */
	private void gaze(ServerLevel level, int t) {
		if (gaze == null) {
			gaze = SpellActions.ground(level, position().add(prey.position().subtract(position()).multiply(1, 0, 1).normalize().scale(4)), 8);
		}
		if (t > GAZE_TELL) {
			Vec3 to = prey.position().subtract(gaze).multiply(1, 0, 1);
			double pace = 0.2 + 0.025 * phase();
			gaze = SpellActions.ground(level, gaze.add(to.length() < pace ? to : to.normalize().scale(pace)).add(0, 1, 0), 10);
		}
		show(FX_GAZE, gaze, new Vec3(t > GAZE_TELL ? 1 : 0, 0, 0));
		if (t <= GAZE_TELL || t % 4 != 0) {
			return;
		}
		Vec3 head = headAt();
		SkullWallEntity wall = Wards.wallBetween(level, head, gaze.add(0, 1, 0), this);
		if (wall != null) {
			wall.absorb(gaze, 1);
			return;
		}
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(gaze, gaze).inflate(GAZE_RADIUS, 0.6, GAZE_RADIUS).expandTowards(0, 3, 0), e -> SpellEngine.canHarm(this, e))) {
			if (victim.position().subtract(gaze).horizontalDistance() > GAZE_RADIUS + 0.2
					|| level.clip(new ClipContext(head, victim.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) {
				continue;
			}
			if (SpellEngine.strike(this, victim, this, "gaze_of_the_deep", 3, Vec3.ZERO)) {
				victim.igniteForSeconds(1);
			}
		}
	}

	/** Every light goes out but a few, and then whatever isn't standing in one of those does too. */
	private void eclipse(ServerLevel level, CasterState state, int t) {
		state.invulnerable = Math.max(state.invulnerable, 2);
		int into = (t - 20) % WAVE;
		int wave = (t - 20) / WAVE;
		if (t < 20) {
			return;
		}
		if (wave >= waves) {
			lights.clear();
			over();
			return;
		}
		if (into == 0) {
			lights.clear();
			List<LivingEntity> people = people(48);
			int count = 2 + people.size();
			for (int i = 0; i < count; i++) {
				LivingEntity by = people.isEmpty() ? prey : people.get(i % people.size());
				double angle = getRandom().nextFloat() * Math.PI * 2;
				double out = 6 + getRandom().nextFloat() * 5 + wave;
				Vec3 at = SpellActions.ground(level, by.position().add(Math.cos(angle) * out, 2, Math.sin(angle) * out), 12);
				lights.add(at);
				show(FX_LIGHT, at, new Vec3(WAVE - 8, 0, 0));
			}
			MagusSounds.play(level, position(), MagusSounds.GOD_WHISPER, 5, 0.8F + 0.1F * wave);
		}
		if (into == WAVE - 10) {
			MagusSounds.play(level, position(), MagusSounds.GOD_DEVOUR, 6, 1);
			show(FX_DEVOUR, position(), Vec3.ZERO);
			for (LivingEntity victim : people(48)) {
				boolean lit = lights.stream().anyMatch(light -> light.subtract(victim.position()).horizontalDistance() < LIGHT_RADIUS && Math.abs(light.y - victim.getY()) < 5);
				if (!lit && SpellEngine.strike(this, victim, this, "devouring_dark", 15, new Vec3(0, 0.4, 0))) {
					victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
				}
			}
		}
	}

	/** The pool goes on without it, and stops under somebody. */
	private void shadeStep(ServerLevel level, CasterState state, int t) {
		if (t < 14 || t > STEP_LOCK + STEP_RISE) {
			return;
		}
		state.invulnerable = Math.max(state.invulnerable, 2);
		if (t < STEP_LOCK) {
			Vec3 to = DarkArts.flat(prey.position().subtract(position()));
			mark = to.length() < 1.1 ? to : to.normalize().scale(1.1);
		} else if (t == STEP_LOCK) {
			mark = Vec3.ZERO;
			hazards.add(new DarkArts.Surface(this, floor(), STEP_RISE));
			MagusSounds.play(level, position(), MagusSounds.DARK_SINK, 4, 1.4F);
		}
	}

	/** Something has gone into the dark. */
	private void drink(Vec3 at) {
		if (++drunk <= 10) {
			show(FX_BURST, at, new Vec3(0.8, 0, 0));
		}
	}

	private void veil(ServerLevel level, int t) {
		if (t < VEIL_TICKS) {
			for (Entity thrown : level.getEntities(this, getBoundingBox().inflate(3.4))) {
				boolean theirs = thrown instanceof MagicEntity magic && magic.getOwner() != this && !(thrown instanceof MythicEntity) && magic.getDeltaMovement().length() + magic.position().distanceTo(new Vec3(magic.xo, magic.yo, magic.zo)) > 0.3
						|| thrown instanceof net.minecraft.world.entity.projectile.Projectile arrow && arrow.getOwner() != this;
				if (theirs) {
					drink(thrown.position());
					if (thrown instanceof MagicEntity magic) {
						magic.purge();
					} else {
						thrown.discard();
					}
				}
			}
			return;
		}
		List<LivingEntity> people = people(44);
		int count = Math.min(10, drunk) + 2 + phase();
		int turn = (t - VEIL_TICKS) / 2;
		if ((t - VEIL_TICKS) % 2 == 0 && turn < count && !people.isEmpty()) {
			LivingEntity at = people.get(turn % people.size());
			double angle = getRandom().nextFloat() * Math.PI * 2;
			Vec3 from = position().add(Math.cos(angle) * 3, 2.5 + getRandom().nextFloat() * 4, Math.sin(angle) * 3);
			hazards.add(new DarkArts.Bolt(this, from, at.getBoundingBox().getCenter()));
		}
	}

	/** Anyone still looking at it when it opens wishes they weren't. */
	private void eye(ServerLevel level, int t) {
		if (t == 4) {
			name(Component.translatable("hint.projectmagus.look_away"));
		}
		if (t != EYE_OPENS) {
			return;
		}
		Vec3 head = headAt();
		MagusSounds.play(level, head, MagusSounds.DARK_EYE_OPEN, 6, 1);
		show(FX_EYE_OPEN, head, Vec3.ZERO);
		for (LivingEntity victim : people(48)) {
			Vec3 to = head.subtract(victim.getEyePosition());
			boolean looking = DarkArts.flat(victim.getLookAngle()).normalize().dot(DarkArts.flat(to).normalize()) > 0.15;
			if (!looking || Wards.wallBetween(level, victim.getEyePosition(), head, this) != null
					|| level.clip(new ClipContext(victim.getEyePosition(), head, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, victim)).getType() != HitResult.Type.MISS) {
				continue;
			}
			if (SpellEngine.strike(this, victim, this, "the_eye_opens", 12, Vec3.ZERO)) {
				SpellEngine.stagger(victim, 24);
				victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0, false, false));
			}
		}
	}

	private void sunfall(ServerLevel level, int t) {
		if (t < DarkArts.SUN_LOCK) {
			mark = SpellActions.ground(level, prey.position(), 14);
		}
		if (t == DarkArts.SUN_LOCK) {
			show(FX_SUN, mark, Vec3.ZERO);
		}
		if (t != DarkArts.SUN_LAND) {
			return;
		}
		MagusSounds.play(level, mark, MagusSounds.DARK_SUN_LAND, 8, 1);
		show(FX_SUN_LAND, mark, Vec3.ZERO);
		for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(mark, mark).inflate(DarkArts.SUN_RADIUS, 9, DarkArts.SUN_RADIUS), e -> SpellEngine.canHarm(this, e))) {
			Vec3 out = DarkArts.flat(victim.position().subtract(mark));
			if (out.length() > DarkArts.SUN_RADIUS) {
				continue;
			}
			AegisEntity aegis = Wards.aegisAbove(level, victim.position().add(0, 1, 0));
			if (aegis != null) {
				aegis.absorbBlast();
				continue;
			}
			float near = (float) (1 - out.length() / DarkArts.SUN_RADIUS);
			if (SpellEngine.strike(this, victim, this, "black_sunfall", 13 + 15 * near, (out.lengthSqr() < 0.01 ? Vec3.ZERO : out.normalize().scale(1.2)).add(0, 0.9, 0))) {
				SpellEngine.stagger(victim, 18);
			}
		}
		flopfleee.projectmagus.magic.Rubble.Impact hole = flopfleee.projectmagus.magic.Rubble.crush(this, mark, DarkArts.SUN_RADIUS - 1, 6);
		if (hole != null) {
			hazards.add(new DarkArts.Hazard(this) {
				@Override
				boolean tick() {
					return hole.tick();
				}
			});
		}
	}

	private void swallow(ServerLevel level, int t) {
		if (t < SNAP_AT) {
			if (t > 14) {
				for (LivingEntity victim : foes(24)) {
					Vec3 pull = position().subtract(victim.position()).multiply(1, 0, 1);
					double distance = pull.length();
					if (distance < 1 || distance > 24 || SpellEngine.state(victim).rooted > 0) {
						continue;
					}
					double by = 0.034 + 0.05 * Math.max(0, 1 - distance / 24) * Math.min(1, t / 40.0);
					SpellEngine.impulse(victim, victim.getDeltaMovement().add(pull.scale(by / distance)));
				}
			}
			return;
		}
		if (t == SNAP_AT) {
			MagusSounds.play(level, position(), MagusSounds.GOD_SNAP, 5, 1);
			show(FX_SNAP, position(), Vec3.directionFromRotation(0, getYRot()));
			for (LivingEntity victim : foes(SNAP_REACH + 2)) {
				Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1);
				if (away.length() < SNAP_REACH && SpellEngine.strike(this, victim, this, "swallowed", 16, away.normalize().scale(1.2).add(0, 0.6, 0))) {
					SpellEngine.stagger(victim, 16);
					heal(15);
				}
			}
		}
	}

	// ------------------------------------------------------------------ endings

	private void fade(ServerLevel level) {
		show(FX_DEVOUR, position(), Vec3.ZERO);
		discard();
	}

	/** Sends it away without a fight. */
	public void banish() {
		if (level() instanceof ServerLevel level) {
			fade(level);
		}
	}

	@Override
	public void die(DamageSource source) {
		boolean first = !this.dead;
		super.die(source);
		if (first && level() instanceof ServerLevel level) {
			lights.clear();
			grabs.clear();
			hazards.clear();
			MagusSounds.play(level, position(), MagusSounds.GOD_DEATH, 7, 1);
			show(FX_DEATH, position(), Vec3.ZERO);
			whisper("dies");
			risen = flopfleee.projectmagus.stair.Stair.follow(level, position(), fought, strength < 0.7F ? 0.7F : strength > 1 ? 1.35F : 1, strength / 0.8F);
			for (UUID id : fought) {
				if (level.getPlayerByUUID(id) instanceof ServerPlayer player) {
					Mastery.earn(player, 200);
					flopfleee.projectmagus.lore.Pages.award(player, flopfleee.projectmagus.lore.Pages.From.DARK);
				}
			}
		}
	}

	@Override
	protected void tickDeath() {
		if (risen && deathTime == DYING - 6 && level() instanceof ServerLevel server) {
			whisper("opens");
			MagusNetworking.effect(server, FxKind.STAIR, null, position(), new Vec3(flopfleee.projectmagus.stair.Stair.WAITS - DYING + 6, 0, 0), 22);
			MagusSounds.play(server, position(), MagusSounds.GATE_OPENS, 6, 1);
		}
		if (++this.deathTime >= DYING && level() instanceof ServerLevel) {
			remove(RemovalReason.KILLED);
		}
	}

	@Override
	protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
		super.dropCustomDeathLoot(level, source, byPlayer);
		List<ItemStack> relics = new ArrayList<>(MagusItems.RELICS.values().stream().map(ItemStack::new).toList());
		spawnAtLocation(level, relics.get(getRandom().nextInt(relics.size())));
		spawnAtLocation(level, new ItemStack(Items.NETHER_STAR, 2));
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return MagusSounds.GOD_WHISPER;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 260;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return MagusSounds.GOD_LIMB;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return null;
	}

	/** Whether anyone is allowed to call it up here, and how many blocks of open air it wants. */
	public static NoctharothEntity summon(ServerLevel level, Vec3 at, float yaw, float health, float power, float haste) {
		NoctharothEntity god = MagusEntities.NOCTHAROTH.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
		Vec3 ground = SpellActions.ground(level, at, 10);
		int others = Math.max(0, level.getEntitiesOfClass(ServerPlayer.class, new AABB(ground, ground).inflate(48), p -> !p.isSpectator() && !p.isCreative()).size() - 1);
		god.temper(health * (1 + 0.6F * others), power, haste);
		god.snapTo(ground.x, ground.y, ground.z, yaw, 0);
		god.setYHeadRot(yaw);
		god.setYBodyRot(yaw);
		level.addFreshEntity(god);
		return god;
	}
}
