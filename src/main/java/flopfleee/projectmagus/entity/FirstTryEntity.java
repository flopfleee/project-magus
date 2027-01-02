package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.KilnArena;
import flopfleee.projectmagus.kiln.Volcano;
import flopfleee.projectmagus.kiln.Volcanoes;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.School;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Titan;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Solenne had never made anything out of nothing, so she had a go at making somebody out of iron. He was the first try. She
 * meant to come back and finish him.
 *
 * <p>He is metal, and has to be fought like metal. Cold, hardly anything marks him. Hot, he is soft, and hits a good deal
 * harder. Put him in water while he is hot and part of him cracks straight off. There are vents in the floor for the one,
 * and tanks over it for the other, and he has never learnt to look where he is going.
 */
public class FirstTryEntity extends Monster implements Titan {
	public enum Act {
		NONE(0),
		/** Where she left him. */
		SLEEP(0),
		WAKE(90),
		/** The big arm, over the top. It goes off along the floor as well. */
		SLAM(50),
		SWEEP(44),
		/** With the good hand. He only wants a look. */
		REACH(74),
		/** A piece of the floor. */
		HURL(54),
		/** In a straight line, for as far as it goes. */
		CHARGE(96),
		/** Opens his chest. */
		POUR(104),
		/** Presses a couple of moulds into the floor, and turns them out. */
		CAST(86),
		/** Both arms up, and the mountain joins in. */
		RAIN(120),
		COMBO(104),
		/** Kneels in his own mould and tries to do it himself. */
		REMAKE(260),
		/** Something has come off. */
		CRACKED(100),
		DONE(190);

		public final int ticks;

		Act(int ticks) {
			this.ticks = ticks;
		}
	}

	private static final List<Act> FIRST = List.of(Act.SLAM, Act.SWEEP, Act.REACH, Act.HURL, Act.CHARGE);
	private static final List<Act> SECOND = List.of(Act.SLAM, Act.SWEEP, Act.REACH, Act.CHARGE, Act.POUR, Act.CAST, Act.RAIN);
	private static final List<Act> THIRD = List.of(Act.COMBO, Act.SWEEP, Act.REACH, Act.CHARGE, Act.POUR, Act.RAIN);

	/** What {@link FxKind#KILN} is showing, over and above what the volcanoes do. */
	public static final int FX_STEP = 20, FX_SLAM = 21, FX_WAVE = 22, FX_SWEEP = 23, FX_POUR = 24, FX_POOL = 25, FX_QUENCH = 26, FX_PLATE = 27, FX_VENT = 28, FX_BLAST = 29, FX_TANK = 30, FX_WAKE = 31, FX_MOULD = 32, FX_REMAKE = 33, FX_DONE = 34,
			FX_GLINT = 35, FX_CORE = 36, FX_RUN = 37, FX_CLANG = 38, FX_COOL = 39, FX_SLAG = 40;
	public static final int PLATES = 4;
	/** Hot enough to crack, and so cold that there isn't much point. */
	public static final float HOT = 70, COLD = 30;
	public static final double SIGHT = 64;
	public static final double SLAM_AHEAD = 4.4, SLAM_REACH = 3.3, WAVE = 15, WAVE_SPEED = 0.6, SWEEP_REACH = 6.2, POUR_REACH = 15;
	public static final double VENT_REACH = 3.5, TANK_REACH = 7.5;
	private static final int VENT_TELL = 55, VENT_BLOWS = 34, REFILL = 20 * 40;
	private static final float SECOND_AT = 0.62F, THIRD_AT = 0.3F;
	private static final float POISE = 190;

	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(FirstTryEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(FirstTryEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> GONE = SynchedEntityData.defineId(FirstTryEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> HEAT = SynchedEntityData.defineId(FirstTryEntity.class, EntityDataSerializers.FLOAT);

	private record Wave(Vec3 from, int born, Set<UUID> struck) {
	}

	private record Pool(Vec3 at, int until) {
	}

	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.projectmagus.first_try"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Map<Act, Integer> done = new EnumMap<>(Act.class);
	private final Set<UUID> struck = new HashSet<>();
	private final Set<UUID> fought = new HashSet<>();
	private final List<Wave> waves = new ArrayList<>();
	private final List<Pool> pools = new ArrayList<>();
	private final long[] filled = new long[KilnArena.TANKS];
	private final int[] dropping = new int[KilnArena.TANKS];
	private Volcano mould;
	private Vec3 home;
	private LivingEntity prey;
	private LivingEntity held;
	private Act last = Act.NONE;
	private int actTick;
	private int rest = 40;
	private float poise;
	private float chill;
	private float grief;
	private int alone;
	private int vent = -1;
	private int ventTick = -90;
	private int remade;
	private int told = -1000;
	private boolean soft;
	private Vec3 way = Vec3.ZERO;
	private boolean hurtToday;
	/** Set by tests and for films: he only does what he is told. */
	public boolean obedient;

	// Client only.
	public int actSince;
	private int lastAct = -1;

	public FirstTryEntity(EntityType<? extends FirstTryEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
		bar.setPlayBossMusic(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 720).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 4).add(Attributes.FOLLOW_RANGE, SIGHT).add(Attributes.STEP_HEIGHT, 1.6);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACT, 0);
		builder.define(PHASE, 1);
		builder.define(GONE, 0);
		builder.define(HEAT, 0F);
	}

	/** Puts him back where she left him. */
	public void settle(Volcano mould) {
		this.mould = mould;
		home = new Vec3(mould.x() + 0.5, Volcano.ARENA, mould.z() + 0.5);
		float yaw = (float) Math.toDegrees(Math.atan2(-mould.ahead().x, mould.ahead().z));
		snapTo(home.x, home.y, home.z, yaw, 0);
		setYHeadRot(yaw);
		setYBodyRot(yaw);
		entityData.set(ACT, Act.SLEEP.ordinal());
		entityData.set(HEAT, 0F);
		entityData.set(GONE, 0);
		entityData.set(PHASE, 1);
	}

	public Act act() {
		return Act.values()[entityData.get(ACT)];
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	/** How hot he is, out of a hundred. */
	public float heat() {
		return entityData.get(HEAT);
	}

	/** How many bits have come off him. */
	public int gone() {
		return entityData.get(GONE);
	}

	public boolean asleep() {
		return act() == Act.SLEEP;
	}

	public Map<Act, Integer> done() {
		return done;
	}

	public void warm(float by) {
		entityData.set(HEAT, Mth.clamp(heat() + by, 0, 100));
	}

	private Vec3 middle() {
		return home == null ? home = position() : home;
	}

	// ------------------------------------------------------------------ being hit

	@Override
	public void jolt(int ticks) {
		if (act() == Act.CRACKED || untouchable()) {
			return;
		}
		poise += ticks * (heat() >= HOT ? 1.2F : 0.7F);
		if (poise >= POISE) {
			poise = 0;
			begin(Act.CRACKED);
		}
	}

	@Override
	public float might(Spell spell) {
		return heat() >= HOT ? 1.15F : 1;
	}

	@Override
	public float frailty(Spell spell) {
		return spell != null && spell.tier.ordinal() >= 4 ? 0.7F : 1;
	}

	/** What is left of a blow after it has hit him. */
	private float soft() {
		if (act() == Act.CRACKED) {
			return 1.6F;
		}
		float heat = heat();
		float metal = heat >= HOT ? 1.25F : heat < COLD ? 0.35F : Mth.lerp((heat - COLD) / (HOT - COLD), 0.5F, 1);
		return metal * (0.76F + 0.06F * gone());
	}

	private boolean untouchable() {
		return act() == Act.SLEEP || act() == Act.WAKE || act() == Act.DONE;
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!asleep() || hand != InteractionHand.MAIN_HAND) {
			return super.mobInteract(player, hand);
		}
		if (!(player instanceof ServerPlayer waker)) {
			return InteractionResult.SUCCESS;
		}
		if (!held.is(MagusItems.EVEREMBER)) {
			waker.sendOverlayMessage(Component.translatable("hint.projectmagus.first_try.cold").withColor(0xFFB060));
			return InteractionResult.SUCCESS;
		}
		held.consume(1, player);
		wake(waker);
		return InteractionResult.SUCCESS;
	}

	public void wake(LivingEntity by) {
		prey = by;
		entityData.set(HEAT, 20F);
		begin(Act.WAKE);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (asleep()) {
			if (source.getEntity() instanceof ServerPlayer player) {
				show(FX_CLANG, chest(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.FORGE_CLANG, 1.2F, 0.5F);
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.first_try.cold").withColor(0xFFB060));
			}
			return false;
		}
		if (source.getEntity() == this || source.getEntity() == null || untouchable()) {
			return false;
		}
		Spell spell = source.typeHolder().unwrapKey().map(key -> Spell.byId(key.identifier().getPath())).orElse(null);
		if (spell != null && School.CINDER.spells.contains(spell)) {
			warm(9);
		} else if (spell == Spell.FROST_FANGS || spell == Spell.TIDEBREAKER || source.is(DamageTypeTags.IS_FREEZING)) {
			if (heat() >= HOT) {
				chill += 34;
				if (chill >= 100) {
					quench();
				}
			} else {
				warm(-6);
			}
		}
		float soft = soft();
		if (soft < 0.5F) {
			show(FX_CLANG, source.getEntity().getEyePosition().lerp(chest(), 0.6), Vec3.ZERO);
			if (tickCount > told + 160 && source.getEntity() instanceof ServerPlayer player) {
				told = tickCount;
				player.sendOverlayMessage(Component.translatable("hint.projectmagus.first_try.hard").withColor(0x9AC8FF));
			}
		}
		amount *= soft;
		if (source.getEntity() instanceof ServerPlayer player) {
			fought.add(player.getUUID());
		}
		if (held != null) {
			grief += amount;
		}
		if (act() == Act.REMAKE) {
			grief += amount;
		}
		if (getHealth() - amount <= 1) {
			setHealth(1);
			begin(Act.DONE);
			return true;
		}
		return super.hurtServer(level, source, amount);
	}

	/** Cold water on hot iron. */
	public void quench() {
		ServerLevel level = (ServerLevel) level();
		chill = 0;
		show(FX_QUENCH, chest(), Vec3.ZERO);
		MagusSounds.play(level, position(), MagusSounds.FORGE_QUENCH, 4, 0.6F);
		boolean hot = heat() >= HOT;
		entityData.set(HEAT, 0F);
		if (!hot || untouchable()) {
			return;
		}
		boolean whole = gone() < PLATES;
		if (whole) {
			show(FX_PLATE, chest(), new Vec3(gone(), getYRot(), 0));
			entityData.set(GONE, gone() + 1);
			MagusSounds.play(level, position(), MagusSounds.FIRST_CRACK, 4, 1);
			say(switch (gone()) {
				case 1 -> "plate1";
				case 2 -> "plate2";
				case 3 -> "plate3";
				default -> "plate4";
			});
		}
		// It takes a good piece of him with it.
		float off = getMaxHealth() * (whole ? 0.075F : 0.05F);
		setHealth(Math.max(2, getHealth() - off));
		begin(Act.CRACKED);
	}

	/** Somebody has pulled the hatch on one of the tanks. @return whether there was anything in it */
	public boolean tank(int which) {
		if (mould == null || asleep() || act() == Act.DONE) {
			return false;
		}
		long now = level().getGameTime();
		if (now < filled[which] || dropping[which] > 0) {
			return false;
		}
		filled[which] = now + REFILL;
		dropping[which] = 14;
		MagusSounds.play((ServerLevel) level(), KilnArena.tank(mould, which), MagusSounds.TANK_DUMP, 3, 1);
		show(FX_TANK, KilnArena.tank(mould, which).add(0, 5, 0), new Vec3(0, 0, 0));
		return true;
	}

	/** How long until a tank is full again. */
	public int refilling(int which) {
		return (int) Math.max(0, filled[which] - level().getGameTime());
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
	public boolean canUsePortal(boolean ignorePassenger) {
		return false;
	}

	@Override
	public void checkDespawn() {
	}

	@Override
	public ServerPlayer witness() {
		return null;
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
		if (mould != null && level() instanceof ServerLevel server) {
			Volcanoes.settle(server, mould);
		}
		super.remove(reason);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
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
		middle();
		if (state.rooted > 0) {
			SpellEngine.setRooted(this, 0);
		}
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		bar.setColor(heat() >= HOT ? BossEvent.BossBarColor.RED : heat() < COLD ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.YELLOW);
		if (tickCount % 10 == 0) {
			for (ServerPlayer player : level.players()) {
				if (!asleep() && player.distanceToSqr(this) < SIGHT * SIGHT) {
					bar.addPlayer(player);
				} else {
					bar.removePlayer(player);
				}
			}
		}
		move(MoverType.SELF, new Vec3(0, onGround() ? -0.08 : -0.5, 0));
		actTick++;
		if (asleep()) {
			return;
		}
		if (mould != null) {
			works(level);
		}
		hazards(level);
		if (act() == Act.DONE) {
			finish(level, actTick);
			return;
		}
		if (state.frozen > 0) {
			return;
		}
		// He loses it slowly. Once it is all coming up through the floor, he doesn't lose it at all.
		warm(phase() == 1 ? -0.07F : 0.05F);
		if (soft != heat() >= HOT) {
			soft = !soft;
			if (soft) {
				MagusSounds.play(level, position(), MagusSounds.FORGE_LIGHT, 2.5F, 0.7F);
				for (ServerPlayer player : level.players()) {
					if (player.distanceTo(this) < SIGHT) {
						player.sendOverlayMessage(Component.translatable("hint.projectmagus.first_try.soft").withColor(0xFFB060));
					}
				}
			}
		}
		poise = Math.max(0, poise - 0.12F);
		chill = Math.max(0, chill - 0.25F);
		hunt(level);
		if (alone > 200) {
			giveUp(level);
			return;
		}
		if (act() != Act.NONE) {
			run(level, actTick);
			return;
		}
		if (prey == null) {
			return;
		}
		face(aimed(), 6);
		walk(aimed(), phase() == 1 ? 0.15 : 0.19, 3.6);
		if (!obedient && --rest <= 0) {
			decide();
		}
	}

	private void hunt(ServerLevel level) {
		if (prey != null && (!prey.isAlive() || prey.isRemoved() || prey.level() != level || prey.distanceToSqr(middle()) > SIGHT * SIGHT || prey instanceof Player p && p.isSpectator())) {
			prey = null;
		}
		if (prey == null || tickCount % 80 == 0 && act() == Act.NONE) {
			LivingEntity best = null;
			for (ServerPlayer player : level.players()) {
				if (player.isAlive() && !player.isSpectator() && player.distanceToSqr(middle()) < SIGHT * SIGHT && (best == null || player.distanceToSqr(this) < best.distanceToSqr(this))) {
					best = player;
				}
			}
			prey = best == null ? prey : best;
		}
		alone = prey == null ? alone + 1 : 0;
	}

	/** Nobody has come back for him this time either. */
	private void giveUp(ServerLevel level) {
		alone = 0;
		waves.clear();
		pools.clear();
		entityData.set(HEAT, 0F);
		entityData.set(GONE, 0);
		entityData.set(PHASE, 1);
		setHealth(getMaxHealth());
		fought.clear();
		done.clear();
		remade = 0;
		if (mould != null) {
			Volcanoes.settle(level, mould);
			settle(mould);
		} else {
			discard();
		}
	}

	private Vec3 aimed() {
		return Decoys.seenAs(prey).position();
	}

	private void decide() {
		if (phase() == 3 && remade < 2 && getHealth() < getMaxHealth() * (remade == 0 ? 0.24F : 0.12F) && mould != null) {
			remade++;
			begin(Act.REMAKE);
			return;
		}
		double gap = aimed().subtract(position()).horizontalDistance();
		List<Act> from = phase() == 1 ? FIRST : phase() == 2 ? SECOND : THIRD;
		List<Act> fits = from.stream().filter(act -> switch (act) {
			case SLAM -> gap < 13; // it goes off along the floor
			case COMBO -> gap < 8;
			case SWEEP -> gap < SWEEP_REACH + 1;
			case REACH -> gap < 6.5;
			case HURL -> gap > 6;
			case CHARGE -> gap > 5;
			case POUR -> gap < POUR_REACH;
			case CAST -> level().getEntitiesOfClass(KilnMob.class, getBoundingBox().inflate(40)).size() < 3;
			default -> true;
		}).toList();
		int least = fits.stream().filter(act -> act != last || fits.size() == 1).mapToInt(act -> done.getOrDefault(act, 0)).min().orElse(0);
		List<Act> pool = fits.stream().filter(act -> (act != last || fits.size() == 1) && done.getOrDefault(act, 0) <= least + 1).toList();
		begin(pool.isEmpty() ? Act.CHARGE : pool.get(getRandom().nextInt(pool.size())));
	}

	private Vec3 ahead() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	private Vec3 chest() {
		return position().add(0, 4.2, 0);
	}

	private void face(Vec3 point, float speed) {
		Vec3 to = point.subtract(position());
		if (to.horizontalDistanceSqr() < 0.01) {
			return;
		}
		float now = getYRot() + Mth.clamp(Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90 - getYRot()), -speed, speed);
		setYRot(now);
		setYHeadRot(now);
		setYBodyRot(now);
	}

	/** One step nearer. He doesn't hurry, and he doesn't go out of the crater. */
	private void walk(Vec3 to, double speed, double near) {
		Vec3 way = to.subtract(position()).multiply(1, 0, 1);
		if (way.length() <= near) {
			return;
		}
		go(ahead().scale(Math.min(speed, way.length() - near)));
		if (tickCount % 19 == 0) {
			show(FX_STEP, position(), Vec3.ZERO);
			MagusSounds.play((ServerLevel) level(), position(), MagusSounds.FIRST_STEP, 1.6F, 0.9F + getRandom().nextFloat() * 0.2F);
		}
	}

	/** @return whether he got as far as he meant to */
	private boolean go(Vec3 by) {
		Vec3 before = position();
		if (mould != null) {
			Vec3 out = before.add(by).subtract(middle()).multiply(1, 0, 1);
			if (out.length() > Volcano.ARENA_WIDE - 2.2) {
				by = middle().add(out.normalize().scale(Volcano.ARENA_WIDE - 2.2)).subtract(before).multiply(1, 0, 1);
			}
		}
		move(MoverType.SELF, by);
		needsSync = true;
		return position().subtract(before).horizontalDistance() > by.horizontalDistance() * 0.5 && by.horizontalDistance() > 0.05;
	}

	// ------------------------------------------------------------------ the things she left in the floor

	private void works(ServerLevel level) {
		for (int i = 0; i < KilnArena.TANKS; i++) {
			if (dropping[i] > 0 && --dropping[i] == 0) {
				Vec3 at = KilnArena.tank(mould, i);
				show(FX_TANK, at, new Vec3(1, 0, 0));
				MagusSounds.play(level, at, MagusSounds.FORGE_QUENCH, 2.5F, 0.9F);
				for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(TANK_REACH, 7, TANK_REACH), e -> e.position().subtract(at).horizontalDistance() < TANK_REACH)) {
					near.clearFire();
				}
				pools.removeIf(pool -> pool.at.subtract(at).horizontalDistance() < TANK_REACH);
				if (position().subtract(at).horizontalDistance() < TANK_REACH + 0.8) {
					quench();
				}
			}
		}
		if (++ventTick == 0) {
			// Whichever he is nearest to, more often than not. He isn't the only one that they can hurt.
			vent = 0;
			for (int i = 1; i < KilnArena.VENTS; i++) {
				if (distanceToSqr(KilnArena.vent(mould, i)) < distanceToSqr(KilnArena.vent(mould, vent))) {
					vent = i;
				}
			}
			if (getRandom().nextFloat() < 0.3F) {
				vent = getRandom().nextInt(KilnArena.VENTS);
			}
			show(FX_VENT, KilnArena.vent(mould, vent), Vec3.ZERO);
			MagusSounds.play(level, KilnArena.vent(mould, vent), MagusSounds.VOLCANO_RUMBLE, 1.6F, 1.5F);
		}
		if (vent < 0 || ventTick < VENT_TELL) {
			return;
		}
		Vec3 at = KilnArena.vent(mould, vent);
		if (ventTick == VENT_TELL) {
			show(FX_BLAST, at, Vec3.ZERO);
			MagusSounds.play(level, at, MagusSounds.VENT_BLOW, 3, 1);
		}
		if (ventTick % 5 == 0) {
			if (position().subtract(at).horizontalDistance() < VENT_REACH + 1.6) {
				warm(13);
			}
			for (LivingEntity near : foes(at, VENT_REACH)) {
				if (hit(near, "first_vent", 4, new Vec3(0, 0.55, 0), 0)) {
					near.igniteForSeconds(3);
				}
			}
		}
		if (ventTick >= VENT_TELL + VENT_BLOWS) {
			vent = -1;
			ventTick = -(phase() == 1 ? 70 : 110);
		}
	}

	private void hazards(ServerLevel level) {
		for (Wave wave : List.copyOf(waves)) {
			double r = (tickCount - wave.born) * WAVE_SPEED + SLAM_REACH;
			if (r > WAVE) {
				waves.remove(wave);
				continue;
			}
			for (LivingEntity near : foes(wave.from, r + 0.7)) {
				double far = near.position().subtract(wave.from).horizontalDistance();
				if (far > r - 0.9 && near.getY() < wave.from.y + 0.55 && wave.struck.add(near.getUUID())) {
					hit(near, "first_slam", 6, near.position().subtract(wave.from).multiply(1, 0, 1).normalize().scale(0.4).add(0, 0.4, 0), 8);
				}
			}
		}
		pools.removeIf(pool -> tickCount > pool.until);
		if (tickCount % 10 == 0) {
			Set<LivingEntity> burnt = new HashSet<>();
			for (Pool pool : pools) {
				burnt.addAll(foes(pool.at, 1.7));
			}
			for (LivingEntity near : burnt) {
				if (near.getY() < middle().y + 0.6 && hit(near, "first_pour", 2, Vec3.ZERO, 0)) {
					near.igniteForSeconds(2);
				}
			}
		}
	}

	private List<LivingEntity> foes(Vec3 at, double range) {
		return level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range, 6, range), e -> !(e instanceof KilnMob) && !(e instanceof KilnBeast) && e != this && (e == prey || e instanceof ServerPlayer || e instanceof Mannequin)
				&& SpellEngine.canHarm(this, e) && e.position().subtract(at).horizontalDistance() <= range + e.getBbWidth() / 2);
	}

	private boolean hit(LivingEntity who, String type, float amount, Vec3 knock, int stun) {
		if (SpellEngine.strike(this, who, this, type, amount, knock)) {
			if (stun > 0) {
				SpellEngine.stagger(who, stun);
			}
			if (heat() >= HOT) {
				who.igniteForSeconds(2);
			}
			return true;
		}
		return false;
	}

	/** Whether they have put it back where it came from. */
	private boolean turned(LivingEntity who) {
		if (!Wards.isParrying(who, position())) {
			return false;
		}
		Wards.parried(who, who.getEyePosition());
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.FORGE_CLANG, 2.5F, 0.6F);
		poise += 100;
		return true;
	}

	// ------------------------------------------------------------------ what he does

	public void begin(Act act) {
		if (held != null && act != Act.REACH) {
			drop(Vec3.ZERO);
		}
		entityData.set(ACT, act.ordinal());
		actTick = 0;
		struck.clear();
		if (act == Act.NONE) {
			rest = 30;
			return;
		}
		ServerLevel level = (ServerLevel) level();
		done.merge(act, 1, Integer::sum);
		last = act;
		switch (act) {
			case WAKE -> {
				show(FX_WAKE, chest(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.FIRST_GROAN, 4, 0.8F);
				int others = Math.max(0, (int) level.players().stream().filter(p -> !p.isSpectator() && p.distanceToSqr(this) < SIGHT * SIGHT).count() - 1);
				var health = getAttribute(Attributes.MAX_HEALTH);
				health.setBaseValue(720 * (1 + 0.6 * others));
				setHealth(getMaxHealth());
			}
			case CRACKED -> MagusSounds.play(level, position(), MagusSounds.FIRST_GROAN, 3, 1.2F);
			case REMAKE -> {
				grief = 0;
				say(remade > 1 ? "remake_again" : "remake");
			}
			case REACH -> grief = 0;
			case DONE -> {
				waves.clear();
				pools.clear();
				for (KilnMob mob : level.getEntitiesOfClass(KilnMob.class, getBoundingBox().inflate(50))) {
					mob.kill(level);
				}
				MagusSounds.play(level, position(), MagusSounds.FIRST_GROAN, 4, 0.6F);
			}
			case CHARGE, POUR, RAIN -> MagusSounds.play(level, position(), MagusSounds.FIRST_GROAN, 2.5F, act == Act.CHARGE ? 1.1F : 0.9F);
			default -> {
			}
		}
	}

	private void over() {
		entityData.set(ACT, Act.NONE.ordinal());
		actTick = 0;
		rest = (phase() == 1 ? 26 : phase() == 2 ? 20 : 12) + getRandom().nextInt(12);
		int now = getHealth() < getMaxHealth() * THIRD_AT ? 3 : getHealth() < getMaxHealth() * SECOND_AT ? 2 : 1;
		if (now > phase()) {
			entityData.set(PHASE, now);
			say(now == 2 ? "second" : "third");
			show(FX_CORE, chest(), Vec3.ZERO);
			MagusSounds.play((ServerLevel) level(), position(), MagusSounds.FIRST_CORE, 4, now == 2 ? 1 : 0.8F);
			warm(45);
			if (mould != null) {
				Volcanoes.wake((ServerLevel) level(), mould, true);
			}
		}
	}

	private void show(int what, Vec3 at, Vec3 more) {
		MagusNetworking.effect((ServerLevel) level(), FxKind.KILN, this, at, more, what);
	}

	private void say(String line) {
		Component text = Component.translatable("message.projectmagus.first_try." + line).withColor(0xFFC48A);
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.distanceTo(this) < SIGHT) {
				player.sendSystemMessage(text);
			}
		}
	}

	private void glint(Vec3 at) {
		show(FX_GLINT, at, Vec3.ZERO);
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.VOW_BELL, 1.1F, 0.6F);
	}

	private void slam(ServerLevel level, double ahead, float amount, boolean rings) {
		Vec3 at = position().add(ahead().scale(ahead));
		show(FX_SLAM, at, new Vec3(heat() >= HOT ? 1 : 0, 0, 0));
		MagusSounds.play(level, at, MagusSounds.FIRST_SLAM, 3.5F, 0.9F + getRandom().nextFloat() * 0.15F);
		for (LivingEntity near : foes(at, SLAM_REACH)) {
			if (near.getY() > at.y + 3.5 || turned(near)) {
				continue;
			}
			hit(near, "first_slam", amount, near.position().subtract(position()).multiply(1, 0, 1).normalize().scale(0.9).add(0, 0.55, 0), 16);
		}
		if (rings) {
			waves.add(new Wave(at, tickCount, new HashSet<>()));
			show(FX_WAVE, at, Vec3.ZERO);
		}
	}

	private void run(ServerLevel level, int t) {
		Act act = act();
		switch (act) {
			case WAKE -> {
				if (t == 46) {
					say("wakes");
				}
				if (t == 60) {
					show(FX_CORE, chest(), Vec3.ZERO);
					MagusSounds.play(level, position(), MagusSounds.FIRST_CORE, 3, 1.1F);
				}
			}
			case SLAM -> {
				if (t < 17) {
					face(aim(), 9);
				} else if (t == 17) {
					glint(position().add(0, 7.5, 0));
				} else if (t == 27) {
					slam(level, SLAM_AHEAD, 13, true);
				}
			}
			case COMBO -> {
				if (t < 14 || t > 27 && t < 38 || t > 51 && t < 66) {
					face(aim(), 11);
					go(ahead().scale(0.12));
				}
				if (t == 14 || t == 38 || t == 66) {
					glint(position().add(0, 7.5, 0));
				}
				if (t == 22 || t == 46) {
					slam(level, SLAM_AHEAD, 9, false);
				} else if (t == 76) {
					slam(level, SLAM_AHEAD, 12, true);
				}
			}
			case SWEEP -> {
				if (t < 15) {
					face(aim(), 9);
				} else if (t == 15) {
					glint(position().add(ahead().scale(-1)).add(0, 2.5, 0));
				} else if (t == 22) {
					show(FX_SWEEP, position().add(0, 1.3, 0), new Vec3(getYRot(), SWEEP_REACH, 0));
					MagusSounds.play(level, position(), MagusSounds.FIRST_STEP, 2.5F, 0.6F);
				}
				if (t >= 23 && t <= 27) {
					for (LivingEntity near : foes(position(), SWEEP_REACH)) {
						Vec3 to = near.position().subtract(position()).multiply(1, 0, 1);
						// It is a low one. Anybody in the air is over it.
						if (to.normalize().dot(ahead()) > -0.1 && near.getY() < getY() + 1.7 && struck.add(near.getUUID()) && !turned(near)) {
							hit(near, "first_sweep", 9, to.normalize().cross(new Vec3(0, 1, 0)).scale(-0.9).add(0, 0.45, 0), 12);
						}
					}
				}
			}
			case REACH -> reach(level, t);
			case HURL -> {
				if (t < 34) {
					face(aim(), 8);
				}
				if (t == 12) {
					MagusSounds.play(level, position(), MagusSounds.FIRST_SLAM, 1.5F, 1.4F);
					show(FX_STEP, position().add(ahead().scale(2.5)), new Vec3(1, 0, 0));
				}
				if (t == 34 && prey != null) {
					Vec3 to = prey.position().add(prey.getKnownMovement().multiply(1, 0, 1).scale(14));
					Volcanoes.lob(level, position().add(0, 7.4, 0), to.x, to.z, true, false);
				}
			}
			case CHARGE -> {
				if (t < 30) {
					face(aim(), 7);
					if (t % 10 == 4) {
						show(FX_STEP, position(), new Vec3(1, 0, 0));
						MagusSounds.play(level, position(), MagusSounds.FIRST_STEP, 2, 0.8F);
					}
				} else if (t == 30) {
					way = ahead();
					glint(position().add(0, 6.4, 0));
				} else if (t > 36) {
					if (t % 5 == 0) {
						show(FX_RUN, position(), way);
						MagusSounds.play(level, position(), MagusSounds.FIRST_STEP, 2.2F, 1.1F);
					}
					for (LivingEntity near : foes(position().add(way.scale(1)), 2.5)) {
						if (struck.add(near.getUUID()) && !turned(near)) {
							hit(near, "first_charge", 12, way.scale(1.3).add(0, 0.7, 0), 20);
						}
					}
					if (!go(way.scale(0.62)) || t == 94) {
						crash(level);
						return;
					}
				}
			}
			case POUR -> pour(level, t);
			case CAST -> {
				if (t == 24) {
					glint(chest());
				}
				if (t == 30) {
					slam(level, 2.5, 8, false);
				}
				if (t == 34 || t == 72) {
					for (int i = 0; i < 2; i++) {
						Vec3 at = mouldAt(i);
						if (t == 34) {
							show(FX_MOULD, at, new Vec3(38, 0, 0));
						} else {
							boolean hound = i == 1;
							KilnMob mob = (hound ? MagusEntities.SLAG_HOUND : MagusEntities.UNFINISHED).create(level, EntitySpawnReason.MOB_SUMMONED);
							mob.snapTo(at.x, at.y, at.z, getYRot(), 0);
							mob.setTarget(prey);
							level.addFreshEntity(mob);
							MagusSounds.play(level, at, MagusSounds.FORGE_BREAK, 2, 0.8F);
						}
					}
				}
			}
			case RAIN -> {
				if (t == 26) {
					Volcanoes.show(level, position().add(0, 24, 0), new Vec3(34, 1, 1), Volcanoes.FX_ERUPTION);
					MagusSounds.play(level, position(), MagusSounds.VOLCANO_ERUPT, 6, 1.1F);
				}
				if (t >= 30 && t <= 104 && t % 7 == 0) {
					boolean sure = t % 21 == 0 && prey != null;
					double a = getRandom().nextDouble() * Math.PI * 2, r = 4 + getRandom().nextDouble() * 20;
					Vec3 to = sure ? prey.position() : middle().add(Math.cos(a) * r, 0, Math.sin(a) * r);
					Volcanoes.lob(level, position().add(0, 26, 0), to.x, to.z, getRandom().nextInt(4) == 0, false);
				}
			}
			case REMAKE -> remake(level, t);
			case CRACKED -> {
				if (t % 20 == 1) {
					show(FX_COOL, chest(), Vec3.ZERO);
				}
			}
			default -> {
			}
		}
		if (act() == act && actTick >= act.ticks) {
			over();
		}
	}

	private Vec3 aim() {
		return prey == null ? position().add(ahead()) : aimed();
	}

	private Vec3 mouldAt(int i) {
		Vec3 side = ahead().cross(new Vec3(0, 1, 0)).scale(i == 0 ? 6 : -6);
		return position().add(ahead().scale(3)).add(side);
	}

	/** Into a wall, or a tank, or just out of breath. */
	private void crash(ServerLevel level) {
		show(FX_SLAM, position().add(way.scale(2)), new Vec3(heat() >= HOT ? 1 : 0, 0, 0));
		MagusSounds.play(level, position(), MagusSounds.FIRST_SLAM, 3.5F, 0.75F);
		if (mould != null) {
			for (int i = 0; i < KilnArena.TANKS; i++) {
				if (position().subtract(KilnArena.tank(mould, i)).horizontalDistance() < 6.5) {
					tank(i);
				}
			}
		}
		over();
		rest = 46; // he needs a moment
	}

	private Vec3 palm(float up) {
		return position().add(ahead().scale(3.4)).add(ahead().cross(new Vec3(0, 1, 0)).scale(-1.2)).add(0, up, 0);
	}

	private void reach(ServerLevel level, int t) {
		if (t < 18) {
			face(aim(), 9);
		} else if (t == 18) {
			glint(palm(2));
		} else if (t >= 26 && t <= 30 && held == null) {
			for (LivingEntity near : foes(palm(1), 2.3)) {
				if (turned(near)) {
					over();
					return;
				}
				if (near.getY() < getY() + 3 && hit(near, "first_hand", 4, Vec3.ZERO, 0)) {
					held = near;
					grief = 0;
					if (!hurtToday) {
						hurtToday = true;
						say("holds");
					}
					MagusSounds.play(level, position(), MagusSounds.FIRST_GROAN, 1.6F, 1.5F);
					break;
				}
			}
		} else if (t == 31 && held == null) {
			over();
			return;
		}
		if (held == null) {
			return;
		}
		if (!held.isAlive() || held.level() != level || grief > 14) {
			// Hitting him hard enough makes him let go.
			drop(Vec3.ZERO);
			over();
			return;
		}
		if (t < 62) {
			Vec3 at = palm(Math.min(3.9F, 1 + (t - 26) * 0.25F));
			held.fallDistance = 0;
			SpellEngine.impulse(held, at.subtract(held.position()).scale(0.5));
			SpellEngine.stagger(held, 3);
		} else if (t == 62) {
			hit(held, "first_hand", 7, Vec3.ZERO, 14);
			drop(ahead().scale(1.5).add(0, 0.55, 0));
		}
	}

	private void drop(Vec3 away) {
		if (held != null && held.isAlive()) {
			SpellEngine.impulse(held, away);
		}
		held = null;
	}

	/** The far end of whatever is coming out of him. */
	private void pour(ServerLevel level, int t) {
		if (t < 22) {
			face(aim(), 6);
			return;
		}
		if (t == 22) {
			glint(chest());
			return;
		}
		if (t < 30 || t > 88) {
			return;
		}
		face(aim(), 1.7F);
		Vec3 ahead = ahead();
		double out = Math.min(POUR_REACH, 3 + (t - 30) * 0.8);
		if (t % 2 == 0) {
			show(FX_POUR, chest().add(ahead.scale(1.5)), new Vec3(getYRot(), out, 0));
		}
		if (t % 8 == 0) {
			MagusSounds.play(level, position(), MagusSounds.FORGE_POUR, 3, 0.7F);
		}
		if (t % 4 == 0) {
			for (LivingEntity near : foes(position(), out)) {
				Vec3 to = near.position().subtract(position()).multiply(1, 0, 1);
				double along = to.dot(ahead);
				if (along > 1 && to.subtract(ahead.scale(along)).length() < 1.5 && near.getY() < getY() + 4 - along * 0.2) {
					if (hit(near, "first_pour", 4, ahead.scale(0.25), 0)) {
						near.igniteForSeconds(3);
					}
				}
			}
		}
		if (t % 9 == 0) {
			Vec3 at = position().add(ahead.scale(out - 1 - getRandom().nextDouble() * 5));
			pools.add(new Pool(at, tickCount + 150));
			show(FX_POOL, at, new Vec3(150, 0, 0));
		}
	}

	/** She used to do this part. */
	private void remake(ServerLevel level, int t) {
		Vec3 off = middle().subtract(position()).multiply(1, 0, 1);
		if (t < 60 && off.length() > 1.5) {
			face(middle(), 12);
			go(off.normalize().scale(Math.min(0.5, off.length())));
			actTick = Math.min(actTick, 40);
			return;
		}
		if (t == 60 || t % 30 == 0) {
			show(FX_REMAKE, position(), Vec3.ZERO);
			MagusSounds.play(level, position(), MagusSounds.FORGE_CLANG, 3, 0.55F);
		}
		if (t > 60) {
			warm(0.4F);
			if (t % 10 == 0) {
				setHealth(Math.min(getMaxHealth() * 0.45F, getHealth() + getMaxHealth() * 0.011F));
			}
		}
		if (grief > getMaxHealth() * 0.05F) {
			say("stopped");
			begin(Act.CRACKED);
		}
	}

	// ------------------------------------------------------------------ the end of it

	private void finish(ServerLevel level, int t) {
		if (t == 1) {
			setHealth(1);
		}
		warm(-0.7F);
		if (t == 50) {
			say("asks");
		}
		if (t == 110) {
			say("done");
			show(FX_DONE, chest(), Vec3.ZERO);
			MagusSounds.play(level, position(), MagusSounds.FIRST_DEATH, 4, 1);
		}
		if (t == 130) {
			reward(level);
		}
		if (t >= Act.DONE.ticks) {
			show(FX_DONE, chest(), new Vec3(1, 0, 0));
			MagusSounds.play(level, position(), MagusSounds.FIRST_CRACK, 3, 0.7F);
			flopfleee.projectmagus.kiln.Kiln.beaten(this);
			discard();
		}
	}

	private void reward(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (!fought.contains(player.getUUID()) || player.distanceToSqr(this) > SIGHT * SIGHT) {
				continue;
			}
			List<ItemStack> all = new ArrayList<>(List.of(new ItemStack(MagusItems.FIRST_HEART), new ItemStack(MagusItems.RAW_KILNSTEEL, 8 + getRandom().nextInt(6)), new ItemStack(MagusItems.EVEREMBER, 3)));
			if (flopfleee.projectmagus.kiln.Kiln.seal(player)) {
				player.sendSystemMessage(Component.translatable("message.projectmagus.first_try.trusted").withColor(0xFFC890));
				player.sendSystemMessage(Component.translatable("message.projectmagus.kiln.onward").withColor(0xC8B8FF));
				all.addFirst(new ItemStack(MagusItems.KILN_SEAL));
				all.add(firstHand());
			} else if (getRandom().nextFloat() < 0.25F) {
				all.add(firstHand());
			}
			if (getRandom().nextFloat() < 0.35F) {
				all.add(flopfleee.projectmagus.gear.WearItem.of(flopfleee.projectmagus.gear.Wear.FURNACE_PLATE, getRandom()));
			}
			for (ItemStack stack : all) {
				player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
			}
			flopfleee.projectmagus.magic.Mastery.earn(player, 150);
			player.sendSystemMessage(Component.translatable("message.projectmagus.first_try.reward").withColor(0xFFB060));
		}
	}

	private static ItemStack firstHand() {
		ItemStack hand = new ItemStack(MagusItems.FIRST_HAND);
		hand.set(flopfleee.projectmagus.gear.Made.TYPE, new flopfleee.projectmagus.gear.Made(flopfleee.projectmagus.gear.Piece.GAUNTLET, 5, 100));
		return hand;
	}

	/** For tests and films: straight to a part of it. */
	public void skipTo(int phase) {
		entityData.set(PHASE, phase);
		setHealth(getMaxHealth() * (phase == 2 ? SECOND_AT : THIRD_AT));
	}

	public void chase(LivingEntity who) {
		prey = who;
	}
}
