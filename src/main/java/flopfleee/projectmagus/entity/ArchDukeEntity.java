package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.duel.DuelManager;
import flopfleee.projectmagus.hell.Hell;
import flopfleee.projectmagus.hell.HellArena;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.Pact;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.SpellKind;
import flopfleee.projectmagus.magic.Titan;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Arch Duke of Hell, who comes with the throne. Nothing touches him until the four totems that feed him are broken;
 * then he gets up; then he takes the floor away. He has read every pact you made, because you made them with him.
 */
public class ArchDukeEntity extends Monster implements Titan {
	public enum Act {
		NONE(0, 0),
		/** Chains come up through the floor under people, and hold them there. */
		HOOKS(84, 1),
		/** A wall of fire crosses the whole arena, with one gap in it. */
		PYRE(70, 1),
		/** Burning rock, where you are going to be. */
		BRIMSTONE(96, 1),
		/** Throws the sword the length of the hall. */
		HURL(64, 1),
		/** Gets up. */
		RISE(76, 0),
		CLEAVE(40, 2),
		/** Straight down, and the floor splits. */
		GUILLOTINE(52, 2),
		/** Throws a chain round somebody and pulls. */
		REEL(44, 2),
		/** The chain goes round him at ankle height, twice. */
		WHIRL(62, 2),
		/** Chains himself to a broken totem and drinks from it. */
		FEED(150, 0),
		KNEEL(84, 0),
		/** Puts the sword through the floor, and there is a lot less floor. */
		BREAK(84, 0),
		/** Tears somebody's soul out, and goes for what it left behind. */
		TEAR(340, 0),
		/** Every soul that was let go has hold of him. */
		HELD(0, 0),
		/** It is being taken out of him. */
		RIPPED(86, 0);

		public final int ticks;
		public final int phase;

		Act(int ticks, int phase) {
			this.ticks = ticks;
			this.phase = phase;
		}

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final List<Act> THRONE = Arrays.stream(Act.values()).filter(act -> act.phase == 1).toList();
	public static final List<Act> STANDING = Arrays.stream(Act.values()).filter(act -> act.phase > 0).toList();

	/** What {@link FxKind#DUKE} is showing. */
	public static final int FX_HOOK = 0, FX_HOOKED = 1, FX_PYRE = 2, FX_ROCK = 3, FX_ROCK_LAND = 4, FX_HURL = 5, FX_CLEAVE = 6, FX_SPLIT = 7, FX_REEL = 8, FX_WHIRL = 9, FX_ROAR = 10, FX_BREAK = 11, FX_TORN = 12, FX_BODY_HIT = 13,
			FX_REJOIN = 14, FX_SOULS = 15, FX_RIP = 16, FX_DEATH = 17, FX_EATEN = 18, FX_REFUSED = 19, FX_CRACKED = 20, FX_SHATTER = 21, FX_CUT = 22, FX_STOLEN = 23, FX_LAND = 24, FX_KNEEL = 25, FX_SHADE = 26, FX_HEART = 27, FX_STEP = 28;

	public static final int HOOK_TELL = 20;
	public static final double HOOK_RADIUS = 1.5;
	public static final int PYRE_TELL = 22;
	public static final double PYRE_SPEED = 0.62;
	public static final double PYRE_GAP = 3.1;
	public static final double PYRE_HEIGHT = 3.4;
	public static final int ROCK_FALL = 26;
	public static final double ROCK_RADIUS = 3;
	public static final int HURL_AT = 24;
	public static final double HURL_SPEED = 1.5;
	public static final double HURL_WIDTH = 1.5;
	public static final double HURL_LENGTH = 50;
	public static final int CLEAVE_AT = 17;
	public static final double CLEAVE_REACH = 6.2;
	public static final int SPLIT_AT = 24;
	public static final double SPLIT_LENGTH = 17;
	public static final double SPLIT_WIDTH = 1.4;
	public static final int REEL_AT = 15;
	public static final double REEL_REACH = 18;
	public static final int[] WHIRLS = {20, 40};
	public static final double WHIRL_REACH = 8.5;
	public static final int BREAK_AT = 34;
	public static final int TEAR_AT = 22;
	public static final int SWINGS = 26;
	public static final int RIP_AT = 46;
	private static final int ECHO = 13;
	/** On what is left standing when a soul comes out. Only he can hurt it, and when he does it is its owner who feels it. */
	public static final String BODY = "projectmagus.empty_body";
	private static final double SIGHT = 70;
	private static final float POISE = 300;
	private static final float HEALS = 1.3F;

	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(ArchDukeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(ArchDukeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FREED = SynchedEntityData.defineId(ArchDukeEntity.class, EntityDataSerializers.INT);
	/** Who he has a chain on, or what, or -1. */
	private static final EntityDataAccessor<Integer> LINK = SynchedEntityData.defineId(ArchDukeEntity.class, EntityDataSerializers.INT);

	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.projectmagus.arch_duke"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Map<Act, Integer> done = new EnumMap<>(Act.class);
	private final List<Peril> perils = new ArrayList<>();
	private final List<SoulTotemEntity> totems = new ArrayList<>();
	private final Set<Pact> turned = EnumSet.noneOf(Pact.class);
	private Hell hell;
	private LivingEntity prey;
	private Act last = Act.NONE;
	private Vec3 mark = Vec3.ZERO;
	private int actTick;
	private int rest = 70;
	private float poise;
	private int sturdy;
	private boolean refused;
	private int borrowRest = 120;
	private int feedRest = 200;
	private int tearRest = 900;
	private int soulRest = 60;
	private float strength = 1;
	private SoulTotemEntity source;
	private Mannequin body;
	private boolean leapt;
	private boolean greeted;
	/** Set by tests and for films: he only does what he is told. */
	public boolean obedient;

	// Client only.
	public int actSince;
	private int lastAct = -1;

	public ArchDukeEntity(EntityType<? extends ArchDukeEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
		this.xpReward = 500;
		bar.setPlayBossMusic(true);
		bar.setCreateWorldFog(false);
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 400).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, SIGHT);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACT, 0);
		builder.define(PHASE, 1);
		builder.define(FREED, 0);
		builder.define(LINK, -1);
	}

	/** Puts him on his throne, waiting for somebody. */
	public void receive(Hell hell, LivingEntity guest) {
		this.hell = hell;
		challenge(guest);
		snapTo(HellArena.THRONE.x, HellArena.THRONE.y, HellArena.THRONE.z, 0, 0);
		setYHeadRot(0);
		setYBodyRot(0);
	}

	/** Who he is fighting, and so which promises he gets to use. */
	public void challenge(LivingEntity guest) {
		prey = guest;
		turned.clear();
		for (Pact pact : Pact.values()) {
			if (Damnation.of(guest).swore(pact)) {
				turned.add(pact);
			}
		}
	}

	/** Call once he is in the world. */
	public void raiseTotems() {
		for (SoulTotemEntity.Kind kind : SoulTotemEntity.Kind.ALL) {
			SoulTotemEntity totem = MagusEntities.SOUL_TOTEM.create(level(), EntitySpawnReason.TRIGGERED);
			Vec3 at = HellArena.TOTEMS[kind.ordinal()];
			Vec3 in = HellArena.CENTRE.subtract(at);
			float yaw = (float) (Mth.atan2(in.z, in.x) * Mth.RAD_TO_DEG) - 90;
			totem.snapTo(at.x, at.y, at.z, yaw, 0);
			totem.setYHeadRot(yaw);
			totem.setYBodyRot(yaw);
			totem.serve(this, kind);
			level().addFreshEntity(totem);
			totems.add(totem);
		}
	}

	public Act act() {
		return Act.values()[entityData.get(ACT)];
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	public int freed() {
		return entityData.get(FREED);
	}

	public int link() {
		return entityData.get(LINK);
	}

	public List<SoulTotemEntity> totems() {
		return totems;
	}

	public Mannequin body() {
		return body;
	}

	public Set<Pact> turned() {
		return turned;
	}

	public void weaken(float power) {
		strength = power;
	}

	// ------------------------------------------------------------------ being hit

	@Override
	public void jolt(int ticks) {
		if (phase() == 1 || act().phase == 0 && act() != Act.NONE) {
			return;
		}
		poise += sturdy > 0 ? ticks * 0.3F : ticks;
		if (poise >= POISE) {
			begin(Act.KNEEL);
		}
	}

	@Override
	public float might(Spell spell) {
		// Blood was promised, so it is his that does it.
		float blood = turned.contains(Pact.BLOOD) && phase() > 1 ? 1 + 0.4F * (1 - getHealth() / getMaxHealth()) : 1;
		return strength * blood * (spell == null ? 1 : spell.tier.ordinal() >= 4 ? 0.4F : 0.8F);
	}

	@Override
	public float frailty(Spell spell) {
		return act() == Act.KNEEL ? 1.5F : 1;
	}

	private boolean untouchable() {
		return phase() == 1 || act() == Act.RISE || act() == Act.BREAK || act() == Act.HELD || act() == Act.RIPPED;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (source.getEntity() == null || source.getEntity() == this) {
			return false;
		}
		if (untouchable()) {
			if (phase() == 1 && tickCount % 4 == 0) {
				show(FX_REFUSED, getEyePosition(), source.getEntity().getEyePosition().subtract(getEyePosition()).normalize());
				if (source.getEntity() instanceof ServerPlayer player) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.duke.totems").withStyle(ChatFormatting.GOLD));
				}
			}
			return false;
		}
		float floor = phase() == 2 ? getMaxHealth() * 0.4F : 0;
		float left = getHealth() - amount;
		if (left <= Math.max(floor, 1)) {
			super.hurtServer(level, source, Math.max(0.1F, getHealth() - Math.max(floor, 1)));
			setHealth(Math.max(floor, 1));
			if (phase() == 2) {
				entityData.set(PHASE, 3);
				begin(Act.BREAK);
			} else if (turned.contains(Pact.HOLLOW_HEART) && !refused) {
				refused = true;
				setHealth(getMaxHealth() * 0.15F);
				whisper("hollow");
				show(FX_HEART, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.DUKE_ROAR, 4, 0.7F);
			} else {
				begin(Act.HELD);
			}
			return true;
		}
		return super.hurtServer(level, source, amount);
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

	@Override
	public ServerPlayer witness() {
		return null; // nothing he casts is allowed to dig up the floor
	}

	@Override
	public void scar(BlockPos pos, BlockState before, BlockState after) {
	}

	@Override
	protected void registerGoals() {
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		perils.clear();
		if (body != null) {
			body.discard();
			body = null;
		}
		for (SoulTotemEntity totem : totems) {
			totem.discard();
		}
		totems.clear();
		hell = null;
		prey = null;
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

	// ------------------------------------------------------------------ the totems

	/** One of them has been broken, and what was in it is out. */
	void freed(SoulTotemEntity totem) {
		entityData.set(FREED, freed() + 1);
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.DUKE_ROAR, 4, 1.15F);
		if (freed() < SoulTotemEntity.Kind.ALL.length) {
			whisper("totem" + freed());
			rest = Math.max(rest, 40);
			if (act() != Act.NONE) {
				over();
			}
		} else {
			entityData.set(PHASE, 2);
			begin(Act.RISE);
		}
	}

	/** Somebody has broken the chain he was drinking through. */
	void cut() {
		if (act() == Act.FEED) {
			begin(Act.KNEEL);
		}
	}

	/** He has won, and wants to enjoy it. */
	public void gloat() {
		perils.clear();
		rejoin(false);
		begin(Act.NONE);
		obedient = true;
		whisper("wins");
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.DUKE_LAUGH, 4, 1);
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
			return;
		}
		clearFire();
		if (isAlive()) {
			think((ServerLevel) level());
		}
	}

	private void think(ServerLevel level) {
		CasterState state = SpellEngine.state(this);
		state.freeCasting = true;
		state.featherFall = 20;
		state.forcedTarget = prey;
		bar.setProgress(phase() == 1 ? 1 - freed() / 4F + (totems.isEmpty() ? 0 : 0.0001F) : Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		bar.setColor(phase() == 1 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.RED);
		bar.setDarkenScreen(phase() == 3);
		if (state.frozen > 0) {
			return;
		}
		if (state.rooted > 0) {
			SpellEngine.setRooted(this, 0);
		}
		for (Peril peril : List.copyOf(perils)) {
			if (!peril.tick(level)) {
				perils.remove(peril);
			}
		}
		poise = Math.max(0, poise - 0.15F);
		sturdy--;
		actTick++;
		if (prey != null && (!prey.isAlive() || prey.isRemoved() || prey.level() != level)) {
			prey = null;
		}
		if (prey == null) {
			hold();
			return;
		}
		if (!greeted && tickCount > 30) {
			greeted = true;
			whisper("greets");
		}
		if (phase() > 1 && act() != Act.HELD && act() != Act.RIPPED) {
			haunt(level);
		}
		if (act() != Act.NONE) {
			run(level, state, actTick);
			return;
		}
		face(aimed(), phase() == 1 ? 4 : 12);
		if (phase() == 1) {
			hold();
		} else {
			stalk(5);
		}
		if (!obedient && --rest <= 0 && SpellEngine.state(prey).invulnerable <= 0 && state.casting == null) {
			decide(level, state);
		}
	}

	private Vec3 aimed() {
		return body != null && body.isAlive() ? body.getEyePosition() : Decoys.seenAs(prey).getEyePosition();
	}

	private void decide(ServerLevel level, CasterState state) {
		if (phase() == 1) {
			begin(choose(THRONE));
			return;
		}
		feedRest -= 30;
		tearRest -= 30;
		borrowRest -= 30;
		if (phase() == 3 && tearRest <= 0) {
			tearRest = 900;
			begin(Act.TEAR);
			return;
		}
		if (phase() == 2 && feedRest <= 0 && getHealth() < getMaxHealth() * 0.85F) {
			feedRest = 420;
			begin(Act.FEED);
			return;
		}
		Spell theirs = SpellEngine.state(prey).lastCast;
		if (turned.contains(Pact.BORROWED_NAME) && borrowRest <= 0 && theirs != null && theirs.kind == SpellKind.ASSAULT && !theirs.isUltimate() && !theirs.isGiven() && !theirs.needsRelic() && theirs.range >= 10) {
			borrowRest = 200;
			face(aimed(), 90);
			if (SpellEngine.tryCast(this, theirs, Vec3.ZERO)) {
				name(Component.translatable("message.projectmagus.duke.borrowed", theirs.title()));
				rest = 20;
				return;
			}
			state.buffered = null;
		}
		double gap = gap();
		List<Act> fits = STANDING.stream().filter(act -> switch (act) {
			case CLEAVE -> gap < CLEAVE_REACH + 3;
			case WHIRL -> gap < WHIRL_REACH + 1;
			case REEL -> gap > 6 && gap < REEL_REACH;
			case GUILLOTINE -> gap < SPLIT_LENGTH;
			default -> gap > 5;
		}).toList();
		begin(choose(fits.isEmpty() ? THRONE : fits));
	}

	/** Whatever he has done least, and never the same thing twice running. */
	private Act choose(List<Act> from) {
		List<Act> pool = new ArrayList<>();
		int least = Integer.MAX_VALUE;
		for (Act act : from) {
			int count = done.getOrDefault(act, 0);
			if (act == last && from.size() > 1 || count > least) {
				continue;
			}
			if (count < least) {
				least = count;
				pool.clear();
			}
			pool.add(act);
		}
		// He knows perfectly well what his own blows do to the one that laughs, and is too proud to stop.
		return pool.get(getRandom().nextInt(pool.size()));
	}

	public Map<Act, Integer> done() {
		return done;
	}

	private double gap() {
		return aimed().subtract(position()).horizontalDistance();
	}

	private void face(Vec3 point, float speed) {
		Vec3 to = point.subtract(getEyePosition());
		float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
		float turnedTo = getYRot() + Mth.clamp(Mth.wrapDegrees(yaw - getYRot()), -speed, speed);
		if (phase() == 1) {
			turnedTo = Mth.clamp(Mth.wrapDegrees(turnedTo), -50, 50); // the throne only faces one way
		}
		setYRot(turnedTo);
		setXRot(Mth.clamp((float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG), -50, 50));
		setYHeadRot(turnedTo);
		setYBodyRot(phase() == 1 ? turnedTo * 0.3F : turnedTo);
	}

	private void hold() {
		setDeltaMovement(Vec3.ZERO);
		setOnGround(true);
	}

	private void go(Vec3 to) {
		Vec3 out = new Vec3(to.x - HellArena.CENTRE.x, 0, to.z - HellArena.CENTRE.z);
		if (hell != null && out.length() > HellArena.RADIUS - 2) {
			to = HellArena.CENTRE.add(out.normalize().scale(HellArena.RADIUS - 2));
		}
		setDeltaMovement(new Vec3(to.x - getX(), 0, to.z - getZ()));
		setPos(to.x, getY(), to.z);
		setOnGround(true);
	}

	/** Walks after them, until he is as near as he wants to be. He doesn't much mind what is under his feet, or whether anything is. */
	private void stalk(double near) {
		Vec3 to = aimed().subtract(position()).multiply(1, 0, 1);
		double distance = to.length();
		double pace = phase() == 3 ? 0.2 : 0.16;
		if (distance <= near) {
			hold();
			return;
		}
		go(position().add(to.normalize().scale(Math.min(pace, distance - near))));
		if (tickCount % 16 == 0) {
			MagusSounds.play((ServerLevel) level(), position(), MagusSounds.DUKE_STEP, 1.6F, 0.9F + getRandom().nextFloat() * 0.2F);
			show(FX_STEP, position(), Vec3.ZERO);
		}
	}

	// ------------------------------------------------------------------ what he does

	public void begin(Act act) {
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		CasterState state = SpellEngine.state(this);
		if (state.casting != null) {
			SpellEngine.interrupt(state, 0);
		}
		if (source != null) {
			source.unshackle();
			source = null;
		}
		entityData.set(LINK, -1);
		entityData.set(ACT, act.ordinal());
		actTick = 0;
		leapt = false;
		if (act.phase > 0) {
			last = act;
			done.merge(act, 1, Integer::sum);
			name(Component.translatable("spell.projectmagus.duke." + act.id()));
		}
		switch (act) {
			case RISE -> {
				perils.clear();
				whisper("rises");
				MagusSounds.play(level, position(), MagusSounds.DUKE_ROAR, 5, 0.9F);
			}
			case KNEEL -> {
				poise = 0;
				sturdy = 400;
				MagusSounds.play(level, position(), MagusSounds.DUKE_HURT, 4, 1);
				show(FX_KNEEL, position(), Vec3.ZERO);
			}
			case BREAK -> {
				perils.clear();
				whisper("breaks");
				MagusSounds.play(level, position(), MagusSounds.DUKE_ROAR, 5, 0.75F);
				tearRest = 60;
			}
			case HELD -> {
				perils.clear();
				rejoin(false);
				if (hell != null) {
					Vec3 on = HellArena.safe(position(), hell.arena().broken()); // where he can be reached
					setPos(on.x, on.y, on.z);
				}
				whisper("held");
				MagusSounds.play(level, position(), MagusSounds.SOULS_FREE, 4, 0.9F);
				show(FX_SOULS, position(), Vec3.ZERO);
				name(Component.translatable("hint.projectmagus.duke.take"));
			}
			case FEED -> {
				List<SoulTotemEntity> left = totems.stream().filter(totem -> totem.state() == SoulTotemEntity.State.BROKEN).toList();
				if (left.isEmpty()) {
					over();
					return;
				}
				source = left.get(getRandom().nextInt(left.size()));
				name(Component.translatable("hint.projectmagus.duke.cut"));
				MagusSounds.play(level, position(), MagusSounds.DUKE_CHAIN, 3, 1);
			}
			case HOOKS, REEL, WHIRL -> MagusSounds.play(level, position(), MagusSounds.DUKE_CHAIN, 3, act == Act.WHIRL ? 1.2F : 1);
			case PYRE, BRIMSTONE, TEAR -> MagusSounds.play(level, position(), MagusSounds.DUKE_LAUGH, 3, act == Act.TEAR ? 0.8F : 1);
			default -> {
			}
		}
	}

	private void over() {
		if (source != null) {
			source.unshackle();
			source = null;
		}
		entityData.set(LINK, -1);
		entityData.set(ACT, Act.NONE.ordinal());
		actTick = 0;
		rest = (phase() == 1 ? 34 : phase() == 2 ? 22 : 14) + getRandom().nextInt(12);
	}

	private void show(int what, Vec3 at, Vec3 more) {
		show(what, at, more, this);
	}

	private void show(int what, Vec3 at, Vec3 more, LivingEntity about) {
		MagusNetworking.effect((ServerLevel) level(), FxKind.DUKE, about, at, more, what);
	}

	private void whisper(String line) {
		Component text = Component.translatable("message.projectmagus.duke." + line).withStyle(ChatFormatting.RED, ChatFormatting.ITALIC);
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.distanceTo(this) < SIGHT) {
				player.sendSystemMessage(text);
			}
		}
	}

	private void name(Component what) {
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.distanceTo(this) < SIGHT) {
				player.sendOverlayMessage(what.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			}
		}
	}

	/** Everybody he would like to hit near a place. The body of somebody he has torn out of it isn't a person any more. */
	List<LivingEntity> foes(Vec3 at, double range) {
		return level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range, 8, range), e -> e != body && !(e instanceof SoulTotemEntity) && !(e instanceof ArchDukeEntity)
				&& (e == prey || e instanceof ServerPlayer || e instanceof Mannequin) && SpellEngine.canHarm(this, e) && e.position().subtract(at).horizontalDistance() <= range + e.getBbWidth() / 2);
	}

	/** Where somebody will be, if he can be bothered to work it out. An eye that is open works both ways. */
	private Vec3 lead(LivingEntity who, int ticks) {
		Vec3 go = who.getKnownMovement().multiply(1, 0, 1).scale(ticks * (turned.contains(Pact.OPEN_EYE) ? 1 : 0.35));
		return level(who.position().add(go.length() > 6 ? go.normalize().scale(6) : go));
	}

	private Vec3 level(Vec3 at) {
		return hell == null ? flopfleee.projectmagus.magic.SpellActions.ground((ServerLevel) level(), at.add(0, 1, 0), 8) : new Vec3(at.x, HellArena.FLOOR, at.z);
	}

	private boolean hit(LivingEntity who, String type, float amount, Vec3 knock, int stun) {
		if (SpellEngine.strike(this, who, this, type, amount, knock)) {
			if (stun > 0) {
				SpellEngine.stagger(who, stun);
			}
			return true;
		}
		return false;
	}

	/** Anything of his this heavy counts against the one that can't be hurt by anybody else. */
	private void clobber(Vec3 at, double range) {
		for (SoulTotemEntity totem : totems) {
			if (totem.position().subtract(at).horizontalDistance() < range + 1) {
				totem.clobber();
			}
		}
	}

	private Vec3 ahead() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	private void run(ServerLevel level, CasterState state, int t) {
		switch (act()) {
			case HOOKS -> {
				if (t >= 10 && t <= 62 && t % (phase() == 1 ? 13 : 10) == 0) {
					Vec3 at = lead(prey, t % 26 == 0 ? HOOK_TELL : 3);
					perils.add(new Hook(at));
					for (int i = 0; i < freed() / 2 + 1; i++) {
						double a = getRandom().nextFloat() * Math.PI * 2;
						perils.add(new Hook(level(at.add(Math.cos(a) * 5, 0, Math.sin(a) * 5))));
					}
				}
			}
			case PYRE -> {
				if (t == 12 || t == 40 && phase() == 3) {
					perils.add(new Pyre(t == 12));
				}
			}
			case BRIMSTONE -> {
				if (t >= 12 && t <= 76 && t % 16 == 12) {
					perils.add(new Rock(lead(prey, ROCK_FALL)));
				}
			}
			case HURL -> {
				if (t < HURL_AT - 6) {
					mark = lead(prey, 8);
				}
				if (t == HURL_AT) {
					Vec3 from = position().add(0, phase() == 1 ? 3 : 1.4, 0);
					perils.add(new Sword(from, mark.add(0, 0.9, 0).subtract(from).normalize(), 0));
					echo(Act.HURL, from, mark);
				}
			}
			case RISE -> rise(level, t);
			case CLEAVE -> {
				if (t < CLEAVE_AT - 7 && gap() > 3.5) {
					go(position().add(ahead().scale(Math.min(0.42, gap() - 3.5))));
				}
				if (t == CLEAVE_AT) {
					cleave(position(), ahead(), 1);
					echo(Act.CLEAVE, position(), prey.position());
				}
			}
			case GUILLOTINE -> {
				if (t == SPLIT_AT) {
					split(position(), ahead(), 1);
					echo(Act.GUILLOTINE, position(), prey.position());
				}
			}
			case REEL -> reel(t);
			case WHIRL -> {
				for (int at : WHIRLS) {
					if (t == at) {
						MagusSounds.play(level, position(), MagusSounds.DUKE_SWORD, 2.4F, 0.8F);
						show(FX_WHIRL, position(), Vec3.ZERO);
						for (LivingEntity victim : foes(position(), WHIRL_REACH)) {
							// At ankle height. Anybody off the ground is fine.
							if (victim.getY() < getY() + 0.55) {
								hit(victim, "dukes_chain", 6, victim.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.7).add(0, 0.55, 0), 14);
							}
						}
					}
				}
			}
			case FEED -> feed(level, t);
			case BREAK -> shatter(level, t);
			case TEAR -> tear(level, t);
			case HELD -> {
				state.invulnerable = Math.max(state.invulnerable, 2);
				if (t > 30 && gap() < 4.2 && !obedient) {
					begin(Act.RIPPED);
				}
				if (t % 100 == 0) {
					name(Component.translatable("hint.projectmagus.duke.take"));
				}
			}
			case RIPPED -> ripped(level, t);
			default -> {
			}
		}
		if (act() == Act.NONE || act() == Act.HELD || act() == Act.RIPPED) {
			hold();
			return;
		}
		boolean locked = switch (act()) {
			case CLEAVE -> t > CLEAVE_AT - 5;
			case GUILLOTINE -> t > SPLIT_AT - 7;
			case REEL -> t > REEL_AT - 4;
			case HURL -> t > HURL_AT - 6;
			case KNEEL, BREAK, RISE -> true;
			default -> false;
		};
		if (!locked) {
			face(aimed(), phase() == 1 ? 5 : 11);
		}
		if (act() == Act.TEAR && t > TEAR_AT && body != null) {
			stalk(3.4);
		} else if (!locked && phase() > 1 && act() != Act.FEED && act() != Act.CLEAVE) {
			stalk(7);
		} else if (act() != Act.CLEAVE && act() != Act.RISE) {
			hold();
		}
		if (act().ticks > 0 && t >= act().ticks) {
			over();
		}
	}

	/** If they swore it a second shadow, he has one as well, and his is better behaved. */
	private void echo(Act act, Vec3 from, Vec3 at) {
		if (!turned.contains(Pact.SECOND_SHADOW) || phase() == 1) {
			return;
		}
		// It stands on the other side of them.
		Vec3 across = at.subtract(from).multiply(1, 0, 1);
		Vec3 there = level(at.add(across.lengthSqr() < 0.01 ? ahead() : across.normalize().scale(Math.min(4.5, across.length()))));
		perils.add(new Shadow(act, there, at.subtract(there).multiply(1, 0, 1).normalize()));
	}

	private void cleave(Vec3 from, Vec3 way, float scale) {
		MagusSounds.play((ServerLevel) level(), from, MagusSounds.DUKE_SWORD, 2.6F, scale < 1 ? 1.25F : 1);
		show(FX_CLEAVE, from, way.scale(scale));
		boolean parried = false;
		for (LivingEntity victim : foes(from, CLEAVE_REACH)) {
			Vec3 to = victim.position().subtract(from).multiply(1, 0, 1);
			if (Math.abs(victim.getY() - from.y) > 3.4 || to.length() > 1.4 && to.normalize().dot(way) < 0.1) {
				continue;
			}
			if (Wards.isParrying(victim, from)) {
				Wards.parried(victim, victim.getEyePosition());
				parried = true;
				continue;
			}
			hit(victim, "dukes_sword", 8 * scale, way.scale(0.9).add(0, 0.42, 0), 14);
		}
		if (parried && scale >= 1) {
			jolt(110);
		}
		clobber(from.add(way.scale(3)), 3);
	}

	private void split(Vec3 from, Vec3 way, float scale) {
		MagusSounds.play((ServerLevel) level(), from, MagusSounds.DUKE_SPLIT, 3, scale < 1 ? 1.2F : 1);
		show(FX_SPLIT, from, way.scale(scale));
		for (LivingEntity victim : foes(from, SPLIT_LENGTH)) {
			Vec3 to = victim.position().subtract(from).multiply(1, 0, 1);
			double along = to.dot(way);
			if (along < -0.5 || to.subtract(way.scale(along)).length() > SPLIT_WIDTH + victim.getBbWidth() / 2 || victim.getY() > from.y + 2.6) {
				continue;
			}
			if (hit(victim, "dukes_sword", (along < 6 ? 11 : 7) * scale, new Vec3(0, 0.85, 0), 16)) {
				victim.igniteForSeconds(2);
			}
		}
		for (double d = 2; d < SPLIT_LENGTH; d += 3) {
			clobber(from.add(way.scale(d)), 1.6);
		}
	}

	private void reel(int t) {
		ServerLevel level = (ServerLevel) level();
		if (t == REEL_AT) {
			Vec3 way = ahead();
			LivingEntity caught = null;
			for (LivingEntity victim : foes(position(), REEL_REACH)) {
				Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
				if (to.subtract(way.scale(to.dot(way))).length() < 1.3 && to.dot(way) > 0 && Math.abs(victim.getY() - getY()) < 3.5) {
					caught = victim;
				}
			}
			MagusSounds.play(level, position(), MagusSounds.DUKE_CHAIN, 2.5F, 1.3F);
			if (caught != null && Wards.isParrying(caught, position())) {
				Wards.parried(caught, caught.getEyePosition());
				jolt(90);
				caught = null;
			} else if (caught != null && (Wards.wallBetween(level, getEyePosition(), caught.getEyePosition(), this) != null || !hit(caught, "dukes_chain", 3, Vec3.ZERO, 20))) {
				caught = null;
			}
			show(FX_REEL, position().add(0, 3, 0), caught == null ? way.scale(REEL_REACH).subtract(0, 1.5, 0) : caught.getBoundingBox().getCenter().subtract(position().add(0, 3, 0)));
			entityData.set(LINK, caught == null ? -1 : caught.getId());
		}
		if (t > REEL_AT && t < REEL_AT + 16 && level.getEntity(link()) instanceof LivingEntity held) {
			Vec3 to = position().subtract(held.position()).multiply(1, 0, 1);
			if (to.length() < 3.6 || !SpellEngine.canHarm(this, held)) {
				entityData.set(LINK, -1);
				SpellEngine.impulse(held, Vec3.ZERO);
				cleave(position(), ahead(), 0.7F); // what the other hand was for
			} else {
				SpellEngine.impulse(held, to.normalize().scale(Math.min(1.25, to.length() * 0.3)).add(0, 0.08, 0));
				SpellEngine.stagger(held, 4);
			}
		}
		if (t == REEL_AT + 16) {
			entityData.set(LINK, -1);
		}
	}

	/** Off the throne in one step, into the middle of the floor. */
	private void rise(ServerLevel level, int t) {
		Vec3 from = hell == null ? position() : HellArena.THRONE;
		Vec3 to = hell == null ? position() : HellArena.CENTRE.add(0, 0, -6);
		if (t <= 36) {
			hold();
			return;
		}
		float k = Mth.clamp((t - 36) / 18F, 0, 1);
		Vec3 at = from.lerp(to, k).add(0, 6 * Math.sin(k * Math.PI), 0);
		setDeltaMovement(at.subtract(position()));
		setPos(at.x, at.y, at.z);
		if (k >= 1 && !leapt) {
			leapt = true;
			MagusSounds.play(level, position(), MagusSounds.DUKE_SPLIT, 4, 0.7F);
			show(FX_LAND, position(), Vec3.ZERO);
			for (LivingEntity victim : foes(position(), 7)) {
				hit(victim, "dukes_sword", 6, victim.position().subtract(position()).multiply(1, 0, 1).normalize().scale(1.1).add(0, 0.6, 0), 12);
			}
			if (!turned.isEmpty()) {
				whisper("pacts");
			}
		}
	}

	private void feed(ServerLevel level, int t) {
		if (source == null) {
			over();
			return;
		}
		if (t == 16) {
			source.shackle();
			entityData.set(LINK, source.getId());
			MagusSounds.play(level, source.position(), MagusSounds.DUKE_CHAIN, 3, 0.8F);
		}
		if (t > 16 && t % 2 == 0) {
			setHealth(Math.min(getMaxHealth(), getHealth() + HEALS * 2 * getMaxHealth() / 400));
		}
	}

	private void shatter(ServerLevel level, int t) {
		hold();
		if (t < BREAK_AT || hell == null) {
			if (t == BREAK_AT) {
				show(FX_BREAK, position(), Vec3.ZERO);
			}
			return;
		}
		if (t == BREAK_AT) {
			MagusSounds.play(level, position(), MagusSounds.DUKE_FLOOR, 8, 1);
			show(FX_BREAK, HellArena.CENTRE, Vec3.ZERO);
		}
		if (t <= BREAK_AT + 40 && t % 2 == 0) {
			hell.arena().crumble((t - BREAK_AT + 2) / 40.0);
		}
	}

	// ------------------------------------------------------------------ pulling people out of themselves

	private void tear(ServerLevel level, int t) {
		if (t == TEAR_AT) {
			rip(level);
			return;
		}
		if (t <= TEAR_AT) {
			return;
		}
		if (body == null || body.isRemoved()) {
			over();
			return;
		}
		if (prey.position().distanceTo(body.position()) < 2) {
			rejoin(true);
			jolt(150);
			over();
			rest = 50;
			return;
		}
		if (gap() < 4.4 && t % SWINGS == 0) {
			MagusSounds.play(level, body.position(), MagusSounds.DUKE_SWORD, 2.4F, 0.9F);
			show(FX_BODY_HIT, body.position(), prey.position().subtract(body.position()), prey);
			hit(prey, "body_and_soul", 6, Vec3.ZERO, 0);
		}
		if (t == act().ticks - 1) {
			rejoin(true);
		}
	}

	private void rip(ServerLevel level) {
		Vec3 was = prey.position();
		body = DuelManager.spawnMage(level, was, prey.getYRot(), "flayed_soul", prey.getName().copy());
		body.addTag(BODY);
		body.setCustomNameVisible(false);
		if (prey instanceof ServerPlayer player) {
			body.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(player.getGameProfile()));
		} else if (prey instanceof Mannequin mage) {
			body.setComponent(DataComponents.PROFILE, mage.getProfile());
		}
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot != EquipmentSlot.BODY && slot != EquipmentSlot.SADDLE) {
				body.setItemSlot(slot, prey.getItemBySlot(slot).copy());
			}
		}
		MagusNetworking.animate(body, "stagger");
		// As far away as there is anywhere to stand.
		Vec3 to = hell != null ? HellArena.across(was) : level(was.add(ahead().scale(12)));
		if (prey instanceof ServerPlayer player) {
			Vec3 back = was.subtract(to);
			player.teleportTo(level, to.x, to.y, to.z, Set.of(), (float) (Mth.atan2(back.z, back.x) * Mth.RAD_TO_DEG) - 90, 0, false);
		} else {
			prey.teleportTo(to.x, to.y, to.z);
		}
		SpellEngine.state(prey).invulnerable = 10;
		MagusSounds.play(level, was, MagusSounds.SOUL_TEAR, 3, 1);
		show(FX_TORN, was, to.subtract(was), prey);
		whisper("tears");
		name(Component.translatable("hint.projectmagus.duke.body"));
	}

	private void rejoin(boolean seen) {
		if (body == null) {
			return;
		}
		if (seen) {
			show(FX_REJOIN, body.position(), Vec3.ZERO, body);
			MagusSounds.play((ServerLevel) level(), body.position(), MagusSounds.SOUL_TEAR, 2, 1.5F);
		}
		body.discard();
		body = null;
	}

	/** Everything that was let out of the totems goes for him when it sees a chance. */
	private void haunt(ServerLevel level) {
		if (freed() == 0 || --soulRest > 0 || untouchable() || getHealth() < 12) {
			return;
		}
		soulRest = 46;
		show(FX_SOULS, position(), new Vec3(1, 0, 0), prey);
		var type = level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, flopfleee.projectmagus.ProjectMagus.id("freed_souls")));
		setInvulnerableTime(0);
		hurtServer(level, new DamageSource(type, prey, prey), freed());
	}

	// ------------------------------------------------------------------ the end of him

	private void ripped(ServerLevel level, int t) {
		SpellEngine.state(this).invulnerable = 4;
		SpellEngine.state(prey).invulnerable = Math.max(SpellEngine.state(prey).invulnerable, 6);
		SpellEngine.setRooted(prey, 3);
		face(prey.getEyePosition(), 20);
		if (t == 1) {
			MagusNetworking.animate(prey, "soul_swarm");
			MagusSounds.play(level, position(), MagusSounds.DUKE_HEART, 4, 1);
			show(FX_RIP, position(), Vec3.ZERO, prey);
		}
		if (t == RIP_AT) {
			MagusSounds.play(level, position(), MagusSounds.DUKE_DEATH, 6, 1);
			whisper("dies");
			show(FX_DEATH, position(), Vec3.ZERO);
		}
		if (t >= act().ticks) {
			Hell ended = hell;
			SpellEngine.setRooted(prey, 0);
			discard();
			if (ended != null) {
				ended.win();
			}
		}
	}

	// ------------------------------------------------------------------ things he leaves behind him

	/** Something that is out there until it is over. */
	private abstract class Peril {
		int age;

		/** @return whether it is still going */
		abstract boolean tick(ServerLevel level);

		/** Where somebody who understood it would go, or null. For the computer's mages, and for tests. */
		Vec3 refuge(LivingEntity who) {
			return null;
		}
	}

	/** Where somebody who knew what they were doing would be standing, or null if that is where they are. */
	public Vec3 refuge(LivingEntity who) {
		for (Peril peril : perils) {
			Vec3 to = peril.refuge(who);
			if (to != null) {
				return to;
			}
		}
		return null;
	}

	private static Vec3 out(LivingEntity who, Vec3 at, double radius) {
		Vec3 out = who.position().subtract(at).multiply(1, 0, 1);
		return out.length() > radius + 0.8 ? null : at.add((out.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : out.normalize()).scale(radius + 2));
	}

	private final class Hook extends Peril {
		final Vec3 at;

		Hook(Vec3 at) {
			this.at = at;
			show(FX_HOOK, at, Vec3.ZERO);
		}

		@Override
		boolean tick(ServerLevel level) {
			if (++age < HOOK_TELL) {
				return true;
			}
			MagusSounds.play(level, at, MagusSounds.DUKE_CHAIN, 1.4F, 1.2F + getRandom().nextFloat() * 0.3F);
			for (LivingEntity victim : foes(at, HOOK_RADIUS)) {
				if (victim.getY() < at.y + 2.4 && hit(victim, "dukes_chain", 5, Vec3.ZERO, 8)) {
					SpellEngine.setRooted(victim, 26);
					show(FX_HOOKED, victim.position(), Vec3.ZERO, victim);
				}
			}
			return false;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			return out(who, at, HOOK_RADIUS);
		}
	}

	private final class Rock extends Peril {
		final Vec3 at;

		Rock(Vec3 at) {
			this.at = at;
			show(FX_ROCK, at, Vec3.ZERO);
		}

		@Override
		boolean tick(ServerLevel level) {
			if (++age < ROCK_FALL) {
				return true;
			}
			MagusSounds.play(level, at, MagusSounds.DUKE_ROCK, 3, 0.85F + getRandom().nextFloat() * 0.3F);
			show(FX_ROCK_LAND, at, Vec3.ZERO);
			for (LivingEntity victim : foes(at, ROCK_RADIUS)) {
				if (victim.getY() > at.y + 4) {
					continue;
				}
				AegisEntity aegis = Wards.aegisAbove(level, victim.position().add(0, 1, 0));
				if (aegis != null) {
					aegis.absorbBlast();
					continue;
				}
				hit(victim, "brimstone", 7, victim.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.6, 0), 10);
			}
			clobber(at, ROCK_RADIUS);
			return false;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			return out(who, at, ROCK_RADIUS);
		}
	}

	/** Comes from his side of the arena and goes to the other, unless it is the second, which comes back. */
	private final class Pyre extends Peril {
		final double gap;
		final int way;
		final double from;
		/** Once each. Anything else isn't a wall, it's a grill. */
		final Set<Integer> burnt = new HashSet<>();

		Pyre(boolean away) {
			double x = HellArena.CENTRE.x;
			Vec3 middle = hell == null ? prey.position().add(0, 0, away ? -14 : 14) : null;
			way = away ? 1 : -1;
			from = hell == null ? middle.z : HellArena.CENTRE.z - way * 20;
			gap = Mth.clamp(prey.getX() + (getRandom().nextBoolean() ? 1 : -1) * (5 + getRandom().nextFloat() * 4), x - 15, x + 15);
			show(FX_PYRE, new Vec3(gap, level(prey.position()).y, from), new Vec3(0, 0, way));
			MagusSounds.play((ServerLevel) level(), prey.position(), MagusSounds.DUKE_FIRE, 3, 1);
		}

		double at(int age) {
			return from + way * PYRE_SPEED * Math.max(0, age - PYRE_TELL);
		}

		@Override
		boolean tick(ServerLevel level) {
			age++;
			double z = at(age);
			if (age > PYRE_TELL) {
				for (LivingEntity victim : foes(new Vec3(HellArena.CENTRE.x, prey.getY(), z), 46)) {
					if (Math.abs(victim.getZ() - z) < 0.8 && Math.abs(victim.getX() - gap) > PYRE_GAP && victim.getY() < HellArena.FLOOR + PYRE_HEIGHT - 0.3 && !burnt.contains(victim.getId()) && hit(victim, "pyre", 7, new Vec3(0, 0.45, way * 0.8), 10)) {
						burnt.add(victim.getId());
						victim.igniteForSeconds(3);
					}
				}
			}
			return Math.abs(z - from) < 42;
		}

		@Override
		Vec3 refuge(LivingEntity who) {
			return (who.getZ() - at(age)) * way < -1 || Math.abs(who.getX() - gap) < PYRE_GAP - 0.6 ? null : new Vec3(gap, who.getY(), who.getZ());
		}
	}

	private final class Sword extends Peril {
		final Vec3 from;
		final Vec3 way;
		final Set<LivingEntity> cut = new java.util.HashSet<>();
		final Set<SoulTotemEntity> dented = new java.util.HashSet<>();

		Sword(Vec3 from, Vec3 way, int late) {
			this.from = from;
			this.way = way;
			this.age = -late;
			show(FX_HURL, from, way);
			MagusSounds.play((ServerLevel) level(), from, MagusSounds.DUKE_SWORD, 3, 0.7F);
		}

		@Override
		boolean tick(ServerLevel level) {
			double travelled = ++age * HURL_SPEED;
			for (double d = Math.max(0, travelled - HURL_SPEED); d < travelled; d += 0.5) {
				Vec3 at = from.add(way.scale(d));
				if (hell != null && at.y < HellArena.FLOOR + 0.9) {
					at = new Vec3(at.x, HellArena.FLOOR + 0.9, at.z); // it skims along the floor after that
				}
				for (LivingEntity victim : foes(at, HURL_WIDTH)) {
					if (Math.abs(victim.getBoundingBox().getCenter().y - at.y) > 1.7 || !cut.add(victim)) {
						continue;
					}
					if (Wards.isParrying(victim, from)) {
						Wards.parried(victim, victim.getEyePosition());
						jolt(90);
						return false;
					}
					hit(victim, "dukes_sword", 8, way.multiply(1, 0, 1).normalize().scale(1).add(0, 0.4, 0), 12);
				}
				for (SoulTotemEntity totem : totems) {
					if (totem.position().subtract(at).horizontalDistance() < HURL_WIDTH + 1.1 && dented.add(totem)) {
						totem.clobber();
					}
				}
			}
			return travelled < HURL_LENGTH;
		}
	}

	private final class Shadow extends Peril {
		final Act act;
		final Vec3 at;
		final Vec3 way;

		Shadow(Act act, Vec3 at, Vec3 way) {
			this.act = act;
			this.at = at;
			this.way = way;
			show(FX_SHADE, at, way.scale(act == Act.GUILLOTINE ? 2 : act == Act.HURL ? 3 : 1));
		}

		@Override
		boolean tick(ServerLevel level) {
			if (++age < ECHO) {
				return true;
			}
			switch (act) {
				case CLEAVE -> cleave(at, way, 0.5F);
				case GUILLOTINE -> split(at, way, 0.5F);
				default -> perils.add(new Sword(at.add(0, 1.2, 0), way, 0));
			}
			return false;
		}
	}
}
