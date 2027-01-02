package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.gear.Charm;
import flopfleee.projectmagus.gear.Essence;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.gloam.GloamBlocks;
import flopfleee.projectmagus.gloam.GloamLand;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.lore.Pages;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Decoys;
import flopfleee.projectmagus.magic.Spell;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.magic.Titan;
import flopfleee.projectmagus.magic.Wards;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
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
 * Vayle dreamt of a world where nobody was afraid of her, and wanted to wake up in it. She didn't wake up. The dream did,
 * and it has been sitting under a tree ever since, hoping for company.
 *
 * <p>She is very pleased to see you. In the dark she is only a dream, and there isn't much to hit. In the light of one of the
 * lanterns she is somebody who was the best hunter that there has ever been, and she can be hurt.
 */
public class KindVayleEntity extends Monster implements Titan {
	public enum Act {
		NONE(0),
		/** On the swing. */
		SIT(0),
		RISE(70),
		/** Arms out, and across the grass towards you. */
		EMBRACE(96),
		/** Rings of it, with gaps. */
		LULLABY(120),
		/** Flowers, where you were standing. */
		GARDEN(84),
		/** Not there any more. Behind you. */
		GUESS_WHO(74),
		/** There are three of her. */
		DREAMS(50),
		THORNS(92),
		WOLVES(60),
		/** Puts out whichever lantern is bothering her. */
		SNUFF(56),
		VOLLEY(112),
		LEAP(88),
		/** She tells you to run, and then she counts. */
		HUNT(190),
		/** She asks nicely. */
		PLEAD(220),
		/** Wide awake, and she doesn't like it. */
		WOKEN(90),
		GONE(200);

		public final int ticks;

		Act(int ticks) {
			this.ticks = ticks;
		}
	}

	private static final List<Act> KIND = List.of(Act.EMBRACE, Act.LULLABY, Act.GARDEN, Act.GUESS_WHO);
	private static final List<Act> UPSET = List.of(Act.EMBRACE, Act.LULLABY, Act.GARDEN, Act.GUESS_WHO, Act.DREAMS, Act.THORNS, Act.WOLVES);
	private static final List<Act> HUNTRESS = List.of(Act.VOLLEY, Act.LEAP, Act.THORNS, Act.HUNT, Act.VOLLEY, Act.GUESS_WHO);

	/** What GLOAM is showing. */
	public static final int FX_RISE = 40, FX_GLIDE = 41, FX_WAVE = 42, FX_BUD = 43, FX_BLOOM = 44, FX_VANISH = 45, FX_POP = 46, FX_THORN = 47, FX_LINE = 10, FX_MASK = 48, FX_LAND = 49, FX_RING = 50, FX_SNUFF = 51, FX_GONE = 52, FX_SLEEP = 53, FX_HIT = 54, FX_GLINT = 55, FX_RUSH = 9;
	public static final double SIGHT = 60, GLOW = 11, HUG = 1.9, BLOOM = 2.3, THORN = 1.5, WAVE_SPEED = 0.42, WAVE = 30, LAND = 4.6;
	/** How wide each gap in a lullaby is, each way, in radians. */
	public static final double GAP = 0.34;
	public static final int GAPS = 4, BUDS = 30;
	private static final float SECOND_AT = 0.62F, THIRD_AT = 0.3F, LAST_AT = 0.1F, POISE = 170;

	private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(KindVayleEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(KindVayleEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(KindVayleEntity.class, EntityDataSerializers.BOOLEAN);
	private static final AttachmentType<Float> DROWSY = AttachmentRegistry.<Float>builder().syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()).buildAndRegister(ProjectMagus.id("drowsy"));

	private record Wave(Vec3 from, int born, double turn, Set<UUID> struck) {
	}

	private record Bud(Vec3 at, int when, boolean thorn) {
	}

	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.projectmagus.kind_vayle"), BossEvent.BossBarColor.PINK, BossEvent.BossBarOverlay.NOTCHED_10);
	private final Map<Act, Integer> done = new EnumMap<>(Act.class);
	private final Map<UUID, Integer> spoken = new HashMap<>();
	private final Set<UUID> struck = new HashSet<>();
	private final Set<UUID> fought = new HashSet<>();
	private final List<Wave> waves = new ArrayList<>();
	private final List<Bud> buds = new ArrayList<>();
	private LivingEntity prey;
	private LivingEntity held;
	/** Somewhere else to be, for tests. */
	private Vec3 elsewhere;
	private double ring = GloamLand.RING;
	private Act last = Act.NONE;
	private int actTick;
	private int rest = 40;
	private int alone;
	private float poise;
	private float grief;
	private boolean pleaded;
	private Vec3 way = Vec3.ZERO;
	private Vec3 mark = Vec3.ZERO;
	/** For tests and films. */
	public boolean obedient;

	// Client only.
	public int actSince;
	private int lastAct = -1;

	public KindVayleEntity(EntityType<? extends KindVayleEntity> type, Level level) {
		super(type, level);
		xpReward = 0;
		noPhysics = true;
		setNoGravity(true);
		bar.setPlayBossMusic(true);
	}

	public static AttributeSupplier.Builder attributes() {
		return createMonsterAttributes().add(Attributes.MAX_HEALTH, 640).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 2).add(Attributes.FOLLOW_RANGE, SIGHT);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACT, 0);
		builder.define(PHASE, 1);
		builder.define(LIT, false);
	}

	/** Back on the swing. */
	public void settle() {
		Vec3 seat = GloamLand.seat();
		snapTo(seat.x, seat.y, seat.z, 0, 0);
		setYHeadRot(0);
		setYBodyRot(0);
		entityData.set(ACT, Act.SIT.ordinal());
		entityData.set(PHASE, 1);
		entityData.set(LIT, false);
	}

	/** Moves the whole thing. @param ring how much room there is */
	public void around(Vec3 middle, double ring) {
		elsewhere = middle;
		this.ring = ring;
	}

	private Vec3 middle() {
		return elsewhere != null ? elsewhere : new Vec3(GloamLand.glade().getX() + 0.5, GloamLand.FLOOR, GloamLand.glade().getZ() + 0.5);
	}

	private double reach() {
		return elsewhere != null ? ring * 1.4 : GloamLand.GLADE;
	}

	private BlockPos lantern(int i) {
		return elsewhere != null ? BlockPos.containing(elsewhere).offset(i == 0 ? 4 : 1000, 3, 0) : GloamLand.lantern(i);
	}

	public Act act() {
		return Act.values()[entityData.get(ACT)];
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	public boolean lit() {
		return entityData.get(LIT);
	}

	public boolean sitting() {
		return act() == Act.SIT;
	}

	public LivingEntity prey() {
		return prey;
	}

	public Map<Act, Integer> done() {
		return done;
	}

	public static float drowsy(Player player) {
		return player.getAttachedOrElse(DROWSY, 0F);
	}

	/** It wears off, once she isn't there to sing. */
	public static void wake(Player player, float by) {
		float now = drowsy(player) - by;
		if (now <= 0) {
			player.removeAttached(DROWSY);
		} else {
			player.setAttached(DROWSY, now);
		}
	}

	/** Whether somebody is in there with her, and she would rather that they stayed. */
	public boolean holds(Player player) {
		return !sitting() && act() != Act.GONE && player.level() == level() && player.position().subtract(middle()).horizontalDistance() < reach();
	}

	/** Whether one of the lanterns is on somewhere. */
	public boolean lit(Vec3 at) {
		for (int i = 0; i < GloamLand.LANTERNS; i++) {
			BlockPos lantern = lantern(i);
			if (Vec3.atCenterOf(lantern).subtract(at).horizontalDistance() < GLOW && level().getBlockState(lantern).getBlock() instanceof GloamBlocks.Lantern && level().getBlockState(lantern).getValue(GloamBlocks.Lantern.LIT)) {
				return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ being spoken to, and being hit

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (!sitting() || hand != InteractionHand.MAIN_HAND) {
			return super.mobInteract(player, hand);
		}
		if (player instanceof ServerPlayer visitor) {
			int n = spoken.merge(player.getUUID(), 1, Integer::sum);
			say("talk" + Math.min(n, 5));
			MagusSounds.play(visitor.level(), position(), MagusSounds.VAYLE_HUM, 1.2F, 1);
			if (n >= 5) {
				rouse(visitor);
			}
		}
		return InteractionResult.SUCCESS;
	}

	public void rouse(LivingEntity by) {
		if (!sitting()) {
			return;
		}
		prey = by;
		begin(Act.RISE);
	}

	@Override
	public void jolt(int ticks) {
		if (act() == Act.WOKEN || untouchable() || !lit()) {
			return;
		}
		poise += ticks;
		if (poise >= POISE) {
			poise = 0;
			begin(Act.WOKEN);
		}
	}

	@Override
	public float might(Spell spell) {
		return 1;
	}

	@Override
	public float frailty(Spell spell) {
		return spell != null && spell.tier.ordinal() >= 4 ? 0.7F : 1;
	}

	private boolean untouchable() {
		return act() == Act.SIT || act() == Act.RISE || act() == Act.GONE;
	}

	private boolean unseen() {
		return act() == Act.GUESS_WHO && actTick > 14 && actTick < 46 || act() == Act.HUNT && actTick > 30 && actTick < 70 || act() == Act.LEAP && actTick > 20 && actTick < 46;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (sitting()) {
			if (source.getEntity() instanceof ServerPlayer player) {
				say("struck");
				rouse(player);
			}
			return false;
		}
		if (source.getEntity() == this || source.getEntity() == null || untouchable() || unseen()) {
			return false;
		}
		boolean real = lit() || act() == Act.WOKEN;
		amount *= act() == Act.WOKEN ? 1.6F : real ? 1.15F : 0.3F;
		if (source.getEntity() instanceof ServerPlayer player) {
			fought.add(player.getUUID());
			if (!real && tickCount % 4 == 0) {
				show(FX_HIT, chest(), Vec3.ZERO);
				if (tickCount % 160 < 8) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.vayle.dream").withColor(0xFFC8E8));
				}
			}
		}
		if (held != null || act() == Act.PLEAD) {
			grief += amount;
		}
		if (getHealth() - amount <= 1) {
			setHealth(1);
			begin(Act.GONE);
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
			for (ServerPlayer player : server.players()) {
				player.removeAttached(DROWSY);
			}
		}
		super.remove(reason);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		bar.removePlayer(player);
	}

	/** Makes somebody that bit sleepier. All the way, and they are hers for a moment. */
	public void drowse(LivingEntity who, float by) {
		if (!(who instanceof ServerPlayer player) || player.isCreative()) {
			return;
		}
		float now = drowsy(player) + by;
		if (now < 100) {
			player.setAttached(DROWSY, Math.max(0, now));
			return;
		}
		player.setAttached(DROWSY, 0F);
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.vayle.asleep").withColor(0xFFC8E8));
		MagusSounds.play(player.level(), player.position(), MagusSounds.VAYLE_LULLABY, 1, 0.7F);
		show(FX_SLEEP, player.position(), Vec3.ZERO);
		player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false));
		SpellEngine.strike(this, player, this, "fell_asleep", 9, Vec3.ZERO);
		SpellEngine.stagger(player, 40);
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
				if (!sitting() && holds(player)) {
					bar.addPlayer(player);
				} else {
					bar.removePlayer(player);
				}
			}
		}
		if (sitting()) {
			waitAbout(level);
			return;
		}
		boolean now = lit(position());
		if (now != lit()) {
			entityData.set(LIT, now);
			if (now && act() != Act.GONE) {
				MagusSounds.play(level, position(), MagusSounds.VAYLE_HURT, 1.5F, 0.9F);
				for (ServerPlayer player : level.players()) {
					if (holds(player)) {
						player.sendOverlayMessage(Component.translatable("hint.projectmagus.vayle.lit").withColor(0xFFE8A0));
					}
				}
			}
		}
		bar.setColor(now ? BossEvent.BossBarColor.YELLOW : phase() == 3 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.PINK);
		if (act() == Act.GONE) {
			finish(level, actTick);
			return;
		}
		company(level);
		falling(level);
		if (state.frozen > 0) {
			return;
		}
		poise = Math.max(0, poise - 0.12F);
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
		face(aimed(), 9);
		float pace = phase() == 3 ? 0.2F : 0.13F;
		Vec3 to = aimed().subtract(position()).multiply(1, 0, 1);
		double near = phase() == 3 ? 9 : 5;
		if (to.length() > near) {
			glide(to.normalize().scale(Math.min(pace, to.length() - near)));
		} else if (phase() == 3 && to.length() < 6) {
			glide(to.normalize().scale(-pace));
		}
		if (!obedient && --rest <= 0) {
			decide(level);
		}
	}

	/** She has seen you. She is trying not to make a fuss about it. */
	private void waitAbout(ServerLevel level) {
		Player near = level.getNearestPlayer(this, 26);
		if (near != null && !near.isSpectator()) {
			face(near.position(), 3);
			if (near instanceof ServerPlayer visitor && !spoken.containsKey(visitor.getUUID())) {
				spoken.put(visitor.getUUID(), 0);
				say("sees");
				MagusSounds.play(level, position(), MagusSounds.VAYLE_HUM, 1.5F, 1);
			}
		}
		// Having got up to say hello, it would be rude to go.
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || player.isCreative() && !spoken.containsKey(player.getUUID()) || spoken.getOrDefault(player.getUUID(), 0) < 1) {
				continue;
			}
			double far = player.position().subtract(middle()).horizontalDistance();
			if (far > ring && far < reach()) {
				say("leaving");
				rouse(player);
				return;
			}
			if (far > reach() + 30) {
				spoken.remove(player.getUUID());
			}
		}
	}

	/** Nobody is going anywhere. */
	private void company(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || !player.isAlive()) {
				continue;
			}
			Vec3 off = player.position().subtract(middle()).multiply(1, 0, 1);
			if (off.length() > ring + 1 && off.length() < reach() + 4 && !player.isCreative()) {
				SpellEngine.impulse(player, off.normalize().scale(-0.7).add(0, 0.25, 0));
				if (player.tickCount % 20 == 0) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.vayle.stay").withColor(0xFFC8E8));
				}
			}
			float was = drowsy(player);
			if (was > 0) {
				player.setAttached(DROWSY, Math.max(0, was - (lit(player.position()) ? 0.9F : 0.13F)));
			}
		}
	}

	private void hunt(ServerLevel level) {
		if (prey != null && (!prey.isAlive() || prey.isRemoved() || prey.level() != level || prey.distanceToSqr(middle()) > SIGHT * SIGHT || prey instanceof Player p && p.isSpectator())) {
			prey = null;
		}
		if (prey == null || tickCount % 90 == 0 && act() == Act.NONE) {
			LivingEntity best = null;
			for (ServerPlayer player : level.players()) {
				if (player.isAlive() && !player.isSpectator() && holds(player) && (best == null || player.distanceToSqr(this) < best.distanceToSqr(this))) {
					best = player;
				}
			}
			prey = best == null ? prey : best;
		}
		alone = prey == null ? alone + 1 : 0;
	}

	private void clear(ServerLevel level) {
		waves.clear();
		buds.clear();
		AABB all = new AABB(middle(), middle()).inflate(reach(), 20, reach());
		level.getEntitiesOfClass(VayleDreamEntity.class, all).forEach(e -> e.pop(level));
		level.getEntitiesOfClass(DuskMob.class, all).forEach(net.minecraft.world.entity.Entity::discard);
	}

	private void giveUp(ServerLevel level) {
		clear(level);
		alone = 0;
		held = null;
		pleaded = false;
		setHealth(getMaxHealth());
		fought.clear();
		done.clear();
		spoken.clear();
		settle();
	}

	private Vec3 aimed() {
		return Decoys.seenAs(prey).position();
	}

	private void decide(ServerLevel level) {
		if (phase() == 3 && !pleaded && getHealth() < getMaxHealth() * LAST_AT * 1.6F) {
			pleaded = true;
			begin(Act.PLEAD);
			return;
		}
		if (phase() > 1 && lit() && last != Act.SNUFF && random.nextFloat() < 0.4F) {
			begin(Act.SNUFF);
			return;
		}
		double gap = aimed().subtract(position()).horizontalDistance();
		List<Act> from = phase() == 1 ? KIND : phase() == 2 ? UPSET : HUNTRESS;
		List<Act> fits = from.stream().filter(act -> act != last && switch (act) {
			case WOLVES -> level.getEntitiesOfClass(DuskMob.class, getBoundingBox().inflate(40)).size() < 2;
			case DREAMS -> level.getEntitiesOfClass(VayleDreamEntity.class, getBoundingBox().inflate(40)).isEmpty();
			case EMBRACE -> gap > 3;
			default -> true;
		}).toList();
		int least = fits.stream().mapToInt(act -> done.getOrDefault(act, 0)).min().orElse(0);
		List<Act> pool = fits.stream().filter(act -> done.getOrDefault(act, 0) <= least + 1).toList();
		begin(pool.get(random.nextInt(pool.size())));
	}

	// ------------------------------------------------------------------ getting about

	private Vec3 ahead() {
		return Vec3.directionFromRotation(0, getYRot());
	}

	private Vec3 chest() {
		return position().add(0, 2.1, 0);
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

	private Vec3 inside(Vec3 at) {
		Vec3 off = at.subtract(middle()).multiply(1, 0, 1);
		if (off.length() > ring - 2) {
			off = off.normalize().scale(ring - 2);
		}
		// Round the tree, and not through it.
		Vec3 tree = new Vec3(0, 0, -22);
		if (elsewhere == null && off.subtract(tree).length() < 8) {
			off = tree.add(off.subtract(tree).lengthSqr() < 0.1 ? new Vec3(0, 0, 8) : off.subtract(tree).normalize().scale(8));
		}
		return middle().add(off);
	}

	private void glide(Vec3 by) {
		Vec3 to = inside(position().add(by));
		setPos(to.x, middle().y, to.z);
		needsSync = true;
	}

	private void jump(Vec3 at) {
		Vec3 to = inside(at);
		teleportTo(to.x, middle().y, to.z);
	}

	private void show(int what, Vec3 at, Vec3 more) {
		MagusNetworking.effect((ServerLevel) level(), FxKind.GLOAM, this, at, more, what);
	}

	private void say(String line) {
		Component text = Component.translatable("message.projectmagus.vayle." + line).withColor(phase() == 3 ? 0xC8B0FF : 0xFFC8E8);
		for (ServerPlayer player : ((ServerLevel) level()).players()) {
			if (player.distanceTo(this) < SIGHT) {
				player.sendSystemMessage(text);
			}
		}
	}

	private List<LivingEntity> foes(Vec3 at, double range) {
		return level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(range, 5, range), e -> e != this && (e == prey || e instanceof ServerPlayer || e instanceof Mannequin) && SpellEngine.canHarm(this, e) && e.position().subtract(at).horizontalDistance() <= range + e.getBbWidth() / 2);
	}

	private boolean hit(LivingEntity who, String type, float amount, Vec3 knock, float sleepy) {
		if (SpellEngine.strike(this, who, this, type, amount, knock)) {
			drowse(who, sleepy);
			return true;
		}
		return false;
	}

	private boolean turned(LivingEntity who) {
		if (!Wards.isParrying(who, position())) {
			return false;
		}
		Wards.parried(who, who.getEyePosition());
		poise += lit() ? 90 : 45;
		if (poise >= POISE) {
			poise = 0;
			begin(Act.WOKEN);
		}
		return true;
	}

	// ------------------------------------------------------------------ what she does

	public void begin(Act act) {
		if (held != null && act != Act.EMBRACE) {
			held = null;
		}
		entityData.set(ACT, act.ordinal());
		actTick = 0;
		struck.clear();
		grief = 0;
		if (act == Act.NONE) {
			rest = 24;
			return;
		}
		ServerLevel level = (ServerLevel) level();
		done.merge(act, 1, Integer::sum);
		last = act;
		switch (act) {
			case RISE -> {
				show(FX_RISE, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.VAYLE_HUM, 3, 0.9F);
				int others = Math.max(0, (int) level.players().stream().filter(p -> !p.isSpectator() && p.distanceToSqr(this) < SIGHT * SIGHT).count() - 1);
				getAttribute(Attributes.MAX_HEALTH).setBaseValue(640 * (1 + 0.6 * others));
				setHealth(getMaxHealth());
			}
			case LULLABY -> MagusSounds.play(level, position(), MagusSounds.VAYLE_LULLABY, 3, 1);
			case GUESS_WHO, EMBRACE -> MagusSounds.play(level, position(), MagusSounds.VAYLE_HUM, 2, act == Act.EMBRACE ? 1.15F : 1.4F);
			case WOKEN -> MagusSounds.play(level, position(), MagusSounds.VAYLE_HURT, 3, 0.8F);
			case GONE -> {
				clear(level);
				MagusSounds.play(level, position(), MagusSounds.VAYLE_HURT, 3, 0.7F);
			}
			case PLEAD -> say("plead");
			default -> {
			}
		}
	}

	private void over() {
		entityData.set(ACT, Act.NONE.ordinal());
		actTick = 0;
		rest = (phase() == 1 ? 26 : phase() == 2 ? 20 : 13) + random.nextInt(12);
		int now = getHealth() < getMaxHealth() * THIRD_AT ? 3 : getHealth() < getMaxHealth() * SECOND_AT ? 2 : 1;
		if (now > phase()) {
			entityData.set(PHASE, now);
			say(now == 2 ? "second" : "third");
			show(FX_MASK, chest(), new Vec3(now, 0, 0));
			MagusSounds.play((ServerLevel) level(), position(), now == 2 ? MagusSounds.VAYLE_HURT : MagusSounds.HUNT_HORN, 4, 1);
		}
	}

	private void bud(ServerLevel level, Vec3 at, int later, boolean thorn) {
		Vec3 on = new Vec3(at.x, middle().y, at.z);
		buds.add(new Bud(on, tickCount + BUDS + later, thorn));
		show(thorn ? FX_RING : FX_BUD, on, new Vec3(BUDS + later, 0, 0));
	}

	private void falling(ServerLevel level) {
		for (Bud bud : List.copyOf(buds)) {
			if (tickCount < bud.when) {
				continue;
			}
			buds.remove(bud);
			show(bud.thorn ? FX_THORN : FX_BLOOM, bud.at, Vec3.ZERO);
			MagusSounds.play(level, bud.at, bud.thorn ? MagusSounds.THORNS_RISE : MagusSounds.DREAM_POP, 1, 0.9F + random.nextFloat() * 0.2F);
			for (LivingEntity near : foes(bud.at, bud.thorn ? THORN : BLOOM)) {
				if (near.getY() < bud.at.y + 2.4) {
					hit(near, bud.thorn ? "vayle_thorns" : "vayle_garden", bud.thorn ? 7 : 4, new Vec3(0, bud.thorn ? 0.5 : 0.1, 0), bud.thorn ? 0 : 24);
				}
			}
		}
		for (Wave wave : List.copyOf(waves)) {
			double r = (tickCount - wave.born) * WAVE_SPEED + 1.5;
			if (r > WAVE) {
				waves.remove(wave);
				continue;
			}
			for (LivingEntity near : foes(wave.from, r + 0.6)) {
				Vec3 off = near.position().subtract(wave.from);
				if (off.horizontalDistance() < r - 0.6 || gap(Math.atan2(off.z, off.x), wave.turn) || !wave.struck.add(near.getUUID())) {
					continue;
				}
				hit(near, "vayle_lullaby", 5, Vec3.ZERO, 26);
			}
		}
	}

	/** Whether that way round is one of the quiet bits. */
	public static boolean gap(double angle, double turn) {
		double each = Math.PI * 2 / GAPS;
		double off = Math.abs((angle - turn) / each - Math.round((angle - turn) / each)) * each;
		return off < GAP;
	}

	private void run(ServerLevel level, int t) {
		Act act = act();
		switch (act) {
			case RISE -> {
				if (t == 34) {
					say("rise");
				}
				if (t > 20 && t < 60) {
					glide(new Vec3(0, 0, 0.2));
				}
			}
			case EMBRACE -> embrace(level, t);
			case LULLABY -> {
				if (t == 24 || t == 50 || t == 76) {
					double turn = random.nextDouble() * Math.PI * 2;
					waves.add(new Wave(position(), tickCount, turn, new HashSet<>()));
					show(FX_WAVE, position(), new Vec3(turn, 0, 0));
				}
			}
			case GARDEN -> {
				if (prey != null && t >= 16 && t <= 64 && t % 8 == 0) {
					Vec3 at = prey.position().add(prey.getKnownMovement().multiply(1, 0, 1).scale(12));
					bud(level, inside(at), 0, false);
					double a = random.nextDouble() * Math.PI * 2;
					bud(level, inside(prey.position().add(Math.cos(a) * 5, 0, Math.sin(a) * 5)), 4, false);
				}
			}
			case GUESS_WHO -> {
				if (t == 14) {
					show(FX_VANISH, chest(), Vec3.ZERO);
				}
				if (t == 24 && prey != null) {
					mark = inside(prey.position().subtract(Vec3.directionFromRotation(0, prey.getYRot()).scale(1.9)));
					show(FX_RING, mark, new Vec3(24, 2, 0));
					say("guess");
				}
				if (t == 46 && prey != null) {
					jump(mark);
					face(prey.position(), 360);
					show(FX_VANISH, chest(), Vec3.ZERO);
				}
				if (t == 48) {
					for (LivingEntity near : foes(position(), 2.7)) {
						if (!turned(near) && hit(near, "vayle_hands", phase() == 3 ? 9 : 6, Vec3.ZERO, 26)) {
							near.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
						}
					}
				}
			}
			case DREAMS -> {
				if (t == 26) {
					say("dreams");
					show(FX_VANISH, chest(), Vec3.ZERO);
					for (int i = 0; i < 2; i++) {
						VayleDreamEntity dream = MagusEntities.VAYLE_DREAM.create(level, EntitySpawnReason.MOB_SUMMONED);
						dream.snapTo(getX(), getY(), getZ(), getYRot(), 0);
						dream.copy(this, i);
						level.addFreshEntity(dream);
					}
				}
			}
			case THORNS -> {
				if (prey != null && (t == 14 || t == 32 || t == 50)) {
					face(aimed(), 360);
					Vec3 go = aimed().subtract(position()).multiply(1, 0, 1).normalize();
					for (int i = 1; i < 12; i++) {
						bud(level, position().add(go.scale(i * 2.1)), i * 2 - 10, true);
					}
				}
			}
			case WOLVES -> {
				if (t == 30) {
					say("wolves");
					MagusSounds.play(level, position(), MagusSounds.DUSK_GROWL, 3, 0.8F);
					for (int i = -1; i <= 1; i++) {
						Vec3 at = inside(position().add(ahead().cross(new Vec3(0, 1, 0)).scale(i * 4)).add(ahead().scale(-2)));
						DuskMob hound = MagusEntities.DUSK_HOUND.create(level, EntitySpawnReason.MOB_SUMMONED);
						hound.snapTo(at.x, at.y, at.z, getYRot(), 0);
						hound.setTarget(prey);
						level.addFreshEntity(hound);
						show(6, at, Vec3.ZERO);
					}
				}
			}
			case SNUFF -> {
				if (t == 32) {
					BlockPos best = null;
					for (int i = 0; i < GloamLand.LANTERNS; i++) {
						BlockPos at = lantern(i);
						if (level.getBlockState(at).getBlock() instanceof GloamBlocks.Lantern && level.getBlockState(at).getValue(GloamBlocks.Lantern.LIT) && (best == null || at.distToCenterSqr(position()) < best.distToCenterSqr(position()))) {
							best = at;
						}
					}
					if (best != null) {
						level.setBlockAndUpdate(best, level.getBlockState(best).setValue(GloamBlocks.Lantern.LIT, false));
						show(FX_SNUFF, Vec3.atCenterOf(best), Vec3.ZERO);
						MagusSounds.play(level, Vec3.atCenterOf(best), MagusSounds.DREAM_POP, 2, 0.6F);
					}
				}
			}
			case VOLLEY -> volley(level, t);
			case LEAP -> leap(level, t);
			case HUNT -> stalk(level, t);
			case PLEAD -> {
				if (grief > getMaxHealth() * 0.025F) {
					say("refused");
					begin(Act.WOKEN);
					return;
				}
				if (t > 40 && t % 10 == 0) {
					heal(getMaxHealth() * 0.012F);
				}
				if (t == 200) {
					say("stayed");
				}
			}
			default -> {
			}
		}
		if (act() == act && actTick >= act.ticks) {
			over();
		}
	}

	private void embrace(ServerLevel level, int t) {
		if (held != null) {
			if (!held.isAlive() || grief > 12 || t > 84) {
				if (held.isAlive()) {
					SpellEngine.impulse(held, ahead().scale(0.5).add(0, 0.3, 0));
				}
				over();
				held = null;
				return;
			}
			Vec3 at = position().add(ahead().scale(0.9));
			held.fallDistance = 0;
			SpellEngine.impulse(held, at.subtract(held.position()).scale(0.5));
			SpellEngine.stagger(held, 3);
			if (t % 6 == 0) {
				drowse(held, 7);
				SpellEngine.strike(this, held, this, "vayle_embrace", 1.5F, Vec3.ZERO);
			}
			return;
		}
		if (t < 24) {
			face(aimed(), 12);
		} else if (t == 24) {
			way = ahead();
			show(FX_GLINT, chest(), Vec3.ZERO);
		} else if (t == 30) {
			show(FX_RUSH, position(), way.scale(16));
		} else if (t > 32 && t < 58) {
			glide(way.scale(0.62));
			if (t % 3 == 0) {
				show(FX_GLIDE, position(), way);
			}
			for (LivingEntity near : foes(position().add(way.scale(0.6)), HUG)) {
				if (turned(near)) {
					if (act() == Act.EMBRACE) {
						over();
					}
					return;
				}
				if (hit(near, "vayle_embrace", 4, Vec3.ZERO, 12)) {
					held = near;
					grief = 0;
					say("embrace");
					return;
				}
			}
		} else if (t >= 62) {
			over();
		}
	}

	private void volley(ServerLevel level, int t) {
		if (prey == null) {
			return;
		}
		int in = t % 34;
		if (t > 102) {
			return;
		}
		Vec3 hand = position().add(0, 2.2, 0);
		if (in < 14) {
			face(aimed(), 20);
		}
		if (in == 14) {
			way = aimed().add(0, 0.9, 0).subtract(hand).normalize();
			for (int i = -2; i <= 2; i++) {
				show(FX_LINE, hand, way.yRot(i * 0.2F).scale(30));
			}
		}
		if (in == 24) {
			for (int i = -2; i <= 2; i++) {
				level.addFreshEntity(new DuskArrowEntity(level, this, hand, way.yRot(i * 0.2F), 1.8, 7, "vayle_arrow", 1.3F));
			}
			MagusSounds.play(level, hand, MagusSounds.DUSK_ARROW, 2, 0.9F);
		}
	}

	private void leap(ServerLevel level, int t) {
		if (t < 20) {
			face(aimed(), 14);
		} else if (t == 20) {
			show(FX_VANISH, chest(), new Vec3(1, 0, 0));
		} else if (t == 24 && prey != null) {
			mark = inside(prey.position().add(prey.getKnownMovement().multiply(1, 0, 1).scale(10)));
			show(FX_RING, mark, new Vec3(22, 1, 0));
		} else if (t == 46) {
			jump(mark);
			show(FX_LAND, mark, Vec3.ZERO);
			MagusSounds.play(level, mark, MagusSounds.THORNS_RISE, 3, 0.6F);
			for (LivingEntity near : foes(mark, LAND)) {
				if (near.getY() < mark.y + 2.5 && !turned(near)) {
					hit(near, "vayle_leap", 11, near.position().subtract(mark).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.5, 0), 0);
				}
			}
		}
	}

	/** Gone for a couple of seconds, and then three times out of the dark. */
	private void stalk(ServerLevel level, int t) {
		if (t == 6) {
			say("run");
			MagusSounds.play(level, position(), MagusSounds.HUNT_HORN, 4, 1.2F);
		}
		if (t == 30) {
			show(FX_VANISH, chest(), Vec3.ZERO);
			for (ServerPlayer player : level.players()) {
				if (holds(player)) {
					player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 130, 0, false, false));
				}
			}
		}
		if (t < 70 || prey == null) {
			return;
		}
		int in = (t - 70) % 38;
		if (in == 0) {
			double a = random.nextDouble() * Math.PI * 2;
			jump(prey.position().add(Math.cos(a) * 13, 0, Math.sin(a) * 13));
			face(prey.position(), 360);
			struck.clear();
			show(FX_VANISH, chest(), Vec3.ZERO);
		} else if (in < 12) {
			face(aimed(), 20);
			way = ahead();
		} else if (in == 12) {
			show(FX_RUSH, position(), way.scale(19));
			show(FX_GLINT, chest(), Vec3.ZERO);
		} else if (in > 19 && in < 35) {
			glide(way.scale(1.25));
			if (in % 2 == 0) {
				show(FX_GLIDE, position(), way);
			}
			for (LivingEntity near : foes(position(), 1.9)) {
				if (struck.add(near.getUUID())) {
					if (turned(near)) {
						return;
					}
					hit(near, "vayle_knife", 9, way.scale(0.5).add(0, 0.35, 0), 0);
				}
			}
		}
	}

	// ------------------------------------------------------------------ waking up

	private void finish(ServerLevel level, int t) {
		if (t == 1) {
			setHealth(1);
		}
		if (t == 44) {
			say("end1");
		}
		if (t == 96) {
			say("end2");
		}
		if (t == 146) {
			say("end3");
			show(FX_GONE, chest(), Vec3.ZERO);
			MagusSounds.play(level, position(), MagusSounds.VAYLE_GONE, 4, 1);
			reward(level);
		}
		if (t >= Act.GONE.ticks) {
			Gloam.beaten(this);
			discard();
		}
	}

	private void give(ServerPlayer player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
	}

	private void reward(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (!fought.contains(player.getUUID()) || player.distanceToSqr(this) > SIGHT * SIGHT) {
				continue;
			}
			give(player, new ItemStack(MagusItems.ESSENCES.get(Essence.KIND)));
			give(player, new ItemStack(MagusItems.MOONFLAX, 8 + random.nextInt(7)));
			give(player, new ItemStack(MagusItems.ESSENCES.get(Essence.values()[random.nextInt(4)]), 3));
			boolean first = Gloam.seal(player);
			if (first) {
				give(player, new ItemStack(MagusItems.GLOAM_SEAL));
				player.sendSystemMessage(Component.translatable("message.projectmagus.vayle.trusted").withColor(0xB8D0C8));
			}
			if (first || random.nextFloat() < 0.25F) {
				ItemStack amulet = new ItemStack(MagusItems.CHARMS.get(Essence.KIND)[1]);
				amulet.set(Charm.TYPE, new Charm(Essence.KIND, true, 5, 100, true));
				give(player, amulet);
			}
			if (random.nextFloat() < 0.35F) {
				give(player, flopfleee.projectmagus.gear.WearItem.of(flopfleee.projectmagus.gear.Wear.VAYLES_VEIL, random));
			}
			Pages.award(player, Pages.From.DREAM);
			flopfleee.projectmagus.magic.Mastery.earn(player, 170);
			player.sendSystemMessage(Component.translatable("message.projectmagus.vayle.reward").withColor(0xFFC8E8));
		}
	}

	/** Straight to a part of it. */
	public void skipTo(int phase) {
		entityData.set(PHASE, phase);
		setHealth(getMaxHealth() * (phase == 2 ? SECOND_AT : THIRD_AT));
	}

	public void chase(LivingEntity who) {
		prey = who;
	}
}
