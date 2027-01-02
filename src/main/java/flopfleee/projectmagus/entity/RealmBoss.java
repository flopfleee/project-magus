package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Titan;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.HashMap;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Whoever is at the end of one of the last two realms. They do one thing at a time, in a ring, and nobody leaves until it's settled. */
public abstract class RealmBoss<A extends Enum<A>> extends Monster implements Titan {
	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(RealmBoss.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(RealmBoss.class, EntityDataSerializers.INT);
	protected static final double SIGHT = 70;
	private final ServerBossEvent bar;
	private final String name;
	private final int colour;
	private final Map<A, Integer> done = new HashMap<>();
	protected final Set<UUID> struck = new HashSet<>();
	private final Set<UUID> fought = new HashSet<>();
	protected LivingEntity prey;
	/** Somewhere else to be, for tests. */
	protected Vec3 elsewhere;
	protected double room = 16;
	protected int actTick;
	protected int rest = 30;
	private int alone;
	private A last;
	protected Vec3 way = Vec3.ZERO;
	/** For tests and films: does nothing that it isn't told to. */
	public boolean obedient;

	// Client only.
	public int actSince;
	private int lastAct = -1;

	protected RealmBoss(EntityType<? extends RealmBoss<A>> type, Level level, String name, BossEvent.BossBarColor bar, int colour) {
		super(type, level);
		this.name = name;
		this.colour = colour;
		this.bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.projectmagus." + name), bar, BossEvent.BossBarOverlay.NOTCHED_10);
		this.bar.setPlayBossMusic(true);
		xpReward = 0;
		noPhysics = true;
		setNoGravity(true);
	}

	public static AttributeSupplier.Builder attributes(double health, double armour) {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, armour).add(Attributes.FOLLOW_RANGE, SIGHT);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACT, 0);
		builder.define(PHASE, 1);
	}

	// ------------------------------------------------------------------ what each of them says for themselves

	protected abstract A[] acts();

	protected abstract int length(A act);

	protected abstract Vec3 home();

	protected abstract double ring();

	protected abstract FxKind kind();

	protected abstract List<A> choices();

	protected abstract A ending();

	protected abstract boolean untouchable();

	protected abstract void run(ServerLevel level, A act, int t);

	protected abstract void started(ServerLevel level, A act);

	/** Everybody has gone, or died. */
	protected abstract void given(ServerLevel level);

	protected abstract void clear(ServerLevel level);

	protected boolean allow(A act) {
		return true;
	}

	/** Something that goes on whatever else they are doing. */
	protected void always(ServerLevel level) {
	}

	/** Whether now is the time for the next part of it, having started on that. */
	protected boolean turn() {
		return false;
	}

	protected float hurts(LivingEntity by) {
		return 1;
	}

	/** Hit, and it did nothing. */
	protected void glanced(LivingEntity by) {
	}

	protected double stand() {
		return 5;
	}

	protected float pace() {
		return 0.14F;
	}

	protected int pause() {
		return 22;
	}

	protected boolean holdsAnyone() {
		return true;
	}

	// ------------------------------------------------------------------ where they are up to

	/** Moves the whole thing. */
	public void around(Vec3 middle, double ring) {
		elsewhere = middle;
		room = ring;
	}

	protected Vec3 middle() {
		return elsewhere != null ? elsewhere : home();
	}

	public A act() {
		return acts()[entityData.get(ACT)];
	}

	public int actTick() {
		return actTick;
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	protected void phase(int phase) {
		entityData.set(PHASE, phase);
	}

	public Map<A, Integer> done() {
		return done;
	}

	public void chase(LivingEntity who) {
		prey = who;
	}

	public LivingEntity prey() {
		return prey;
	}

	public boolean holds(Player player) {
		return holdsAnyone() && player.level() == level() && player.position().subtract(middle()).horizontalDistance() < ring() + 6 && Math.abs(player.getY() - middle().y) < 24;
	}

	protected List<ServerPlayer> company() {
		List<ServerPlayer> all = new ArrayList<>();
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.isAlive() && !player.isSpectator() && player.position().subtract(middle()).horizontalDistance() < ring() + 6) {
				all.add(player);
			}
		}
		return all;
	}

	protected List<ServerPlayer> rewarded() {
		return company().stream().filter(player -> fought.contains(player.getUUID())).toList();
	}

	public void begin(A act) {
		entityData.set(ACT, act.ordinal());
		actTick = 0;
		struck.clear();
		if (act.ordinal() == 0) {
			rest = 24;
			return;
		}
		done.merge(act, 1, Integer::sum);
		last = act;
		started((ServerLevel) level(), act);
	}

	protected void over() {
		entityData.set(ACT, 0);
		actTick = 0;
		rest = pause() + random.nextInt(10);
	}

	// ------------------------------------------------------------------ being hit

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (!(source.getEntity() instanceof LivingEntity by) || by == this || by instanceof Monster) {
			return false;
		}
		if (by instanceof ServerPlayer player) {
			fought.add(player.getUUID());
		}
		if (untouchable()) {
			glanced(by);
			return false;
		}
		amount *= hurts(by);
		if (getHealth() - amount <= 1) {
			setHealth(1);
			begin(ending());
			return true;
		}
		return super.hurtServer(level, source, amount);
	}

	@Override
	public void jolt(int ticks) {
	}

	@Override
	public float might(Spell spell) {
		return 1;
	}

	@Override
	public float frailty(Spell spell) {
		return spell != null && spell.tier.ordinal() >= 4 ? 0.7F : 1;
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
		if (level() instanceof ServerLevel server) {
			clear(server);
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
		if (isAlive()) {
			think((ServerLevel) level());
		}
	}

	private void think(ServerLevel level) {
		CasterState state = SpellEngine.state(this);
		state.freeCasting = true;
		if (state.rooted > 0) {
			SpellEngine.setRooted(this, 0);
		}
		setDeltaMovement(Vec3.ZERO);
		actTick++;
		bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
		if (tickCount % 10 == 0) {
			for (ServerPlayer player : level.players()) {
				if (holds(player)) {
					bar.addPlayer(player);
				} else {
					bar.removePlayer(player);
				}
			}
			if (getMaxHealth() > 0 && tickCount == 20) {
				int others = Math.max(0, company().size() - 1);
				if (others > 0) {
					getAttribute(Attributes.MAX_HEALTH).setBaseValue(getMaxHealth() * (1 + 0.6 * others));
					setHealth(getMaxHealth());
				}
			}
		}
		if (act() == ending()) {
			run(level, act(), actTick);
			return;
		}
		for (ServerPlayer player : level.players()) {
			Vec3 off = player.position().subtract(middle()).multiply(1, 0, 1);
			if (!player.isCreative() && !player.isSpectator() && player.isAlive() && off.length() > ring() + 1 && off.length() < ring() + 5) {
				SpellEngine.impulse(player, off.normalize().scale(-0.7).add(0, 0.25, 0));
				if (player.tickCount % 20 == 0) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus." + name + ".stay").withColor(colour));
				}
			}
		}
		always(level);
		if (state.frozen > 0) {
			return;
		}
		hunt(level);
		if (alone > 200 && !obedient) {
			given(level);
			return;
		}
		if (act().ordinal() != 0) {
			A now = act();
			run(level, now, actTick);
			if (act() == now && actTick >= length(now) && !isRemoved()) {
				over();
			}
			return;
		}
		if (prey == null) {
			return;
		}
		if (turn()) {
			return;
		}
		face(aimed(), 9);
		Vec3 to = aimed().subtract(position()).multiply(1, 0, 1);
		if (to.length() > stand()) {
			glide(to.normalize().scale(Math.min(pace(), to.length() - stand())));
		}
		if (!obedient && --rest <= 0) {
			List<A> fits = choices().stream().filter(act -> act != last && allow(act)).toList();
			int least = fits.stream().mapToInt(act -> done.getOrDefault(act, 0)).min().orElse(0);
			List<A> pool = fits.stream().filter(act -> done.getOrDefault(act, 0) <= least + 1).toList();
			begin(pool.get(random.nextInt(pool.size())));
		}
	}

	private void hunt(ServerLevel level) {
		if (prey != null && (!prey.isAlive() || prey.isRemoved() || prey.level() != level || prey.distanceToSqr(middle()) > SIGHT * SIGHT || prey instanceof Player p && p.isSpectator())) {
			prey = null;
		}
		if (prey == null || tickCount % 90 == 0 && act().ordinal() == 0) {
			LivingEntity best = null;
			for (ServerPlayer player : company()) {
				if (best == null || player.distanceToSqr(this) < best.distanceToSqr(this)) {
					best = player;
				}
			}
			prey = best == null ? prey : best;
		}
		alone = prey == null ? alone + 1 : 0;
	}

	// ------------------------------------------------------------------ getting about, and hitting things

	protected Vec3 aimed() {
		return prey == null ? position().add(ahead()) : Decoys.seenAs(prey).position();
	}

	protected Vec3 ahead() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	protected Vec3 chest() {
		return position().add(0, getBbHeight() * 0.65, 0);
	}

	protected void face(Vec3 point, float most) {
		Vec3 to = point.subtract(position());
		if (to.horizontalDistanceSqr() < 0.01) {
			return;
		}
		float now = getYRot() + Mth.clamp(Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90 - getYRot()), -most, most);
		setYRot(now);
		setYHeadRot(now);
		setYBodyRot(now);
	}

	protected Vec3 inside(Vec3 at) {
		Vec3 off = at.subtract(middle()).multiply(1, 0, 1);
		if (off.length() > ring() - 1.5) {
			off = off.normalize().scale(ring() - 1.5);
		}
		return middle().add(off);
	}

	protected void glide(Vec3 by) {
		Vec3 to = inside(position().add(by));
		setPos(to.x, middle().y, to.z);
		needsSync = true;
	}

	protected void jump(Vec3 at) {
		Vec3 to = inside(at);
		teleportTo(to.x, middle().y, to.z);
	}

	protected void show(int what, Vec3 at, Vec3 more) {
		MagusNetworking.effect((ServerLevel) level(), kind(), this, at, more, what);
	}

	protected void say(String line) {
		Component text = Component.translatable("message.projectmagus." + name + "." + line).withColor(colour);
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.distanceTo(this) < SIGHT) {
				player.sendSystemMessage(text);
			}
		}
	}

	protected List<LivingEntity> foes(Vec3 at, double range) {
		return level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range, 6, range), e -> e != this && (e == prey || e instanceof ServerPlayer || e instanceof Mannequin) && SpellEngine.canHarm(this, e) && e.position().subtract(at).horizontalDistance() <= range + e.getBbWidth() / 2);
	}

	protected boolean hit(LivingEntity who, String type, float amount, Vec3 knock) {
		return SpellEngine.strike(this, who, this, type, amount, knock);
	}

	protected boolean parried(LivingEntity who) {
		if (!Wards.isParrying(who, position())) {
			return false;
		}
		Wards.parried(who, who.getEyePosition());
		over();
		rest = 46; // long enough to be worth it
		return true;
	}

	/** Straight to a part of it. */
	public void skipTo(int phase, float health) {
		phase(phase);
		setHealth(getMaxHealth() * health);
	}
}
