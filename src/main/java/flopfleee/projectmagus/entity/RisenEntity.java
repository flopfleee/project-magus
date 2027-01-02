package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.hour.Hour;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.kiln.Kiln;
import flopfleee.projectmagus.lore.Pages;
import flopfleee.projectmagus.magic.CasterState;
import flopfleee.projectmagus.magic.Damnation;
import flopfleee.projectmagus.magic.Grace;
import flopfleee.projectmagus.magic.SpellEngine;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.realm.Realms;
import flopfleee.projectmagus.realm.Seals;
import flopfleee.projectmagus.stair.Stair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Noctharoth, after it has seen them. It went out through the gate to have a look, and it doesn't know what to do about it, so it
 * does what it has always done. It remembers six people very well, because it was the one that put them out.
 *
 * <p>It doesn't cast a shadow. Everything else does.
 */
public class RisenEntity extends RealmBoss<RisenEntity.Act> {
	public enum Act {
		NONE(0),
		ARRIVE(190),
		/** Three lots of three. */
		CLAWS(100),
		/** What's left of them, coming down. */
		DEAD_STARS(128),
		/** Puts out one of your spells, between two fingers. */
		SNUFF(76),
		/** There isn't any reason that down should be down, out here. */
		TURN(140),
		/** It saw somebody else do this once. */
		STILL(104),
		/** Six of them, and it. */
		SPLIT(660),
		/** Found. */
		REEL(104),
		/** All of it goes out. And then it doesn't. */
		LIGHTS(330),
		GONE(420);

		final int ticks;

		Act(int ticks) {
			this.ticks = ticks;
		}
	}

	/** The ones that it put out. There was a seventh, and it never found her. */
	public enum Aeon {
		SOLENNE(0xFFA040), VAYLE(0xC080E8), MORROWEN(0x9CE0C0), GORRIM(0xC0B8A8), ASTRIEN(0x80B8FF), ANSUR(0xF0D890);

		public final int colour;

		Aeon(int colour) {
			this.colour = colour;
		}
	}

	/** Everybody who has been beaten, or talked to, and remembers it. Each of them will do one thing. */
	public enum Help {
		FIRST(Kiln::trusted), VAYLE(Gloam::trusted), COLLECTOR(Crossing::trusted), KING(Hour::trusted), MICHAEL(player -> Grace.of(player).blessed() || !Grace.of(player).vows().isEmpty()),
		AZBERITH(player -> Damnation.of(player).master() || !Damnation.of(player).pacts().isEmpty());

		final Predicate<Player> owes;

		Help(Predicate<Player> owes) {
			this.owes = owes;
		}
	}

	private static final List<Act> FIRST = List.of(Act.CLAWS, Act.DEAD_STARS, Act.SNUFF, Act.TURN);
	private static final List<Act> LATER = List.of(Act.CLAWS, Act.DEAD_STARS, Act.SNUFF, Act.TURN, Act.STILL);
	private static final List<Act> LAST = List.of(Act.CLAWS, Act.DEAD_STARS, Act.TURN, Act.STILL);

	/** What STAIR is showing. */
	public static final int FX_ARRIVE = 1, FX_LINE = 2, FX_CLAW = 3, FX_MARK = 4, FX_LAND = 5, FX_REACH = 6, FX_TAKEN = 7, FX_TURN = 8, FX_TIDE = 9, FX_STILL = 10, FX_POP = 11, FX_FREED = 12, FX_REEL = 13, FX_RING = 14, FX_FIRE_LINE = 15, FX_FIRE = 16, FX_HELP = 18, FX_OUT = 19, FX_LIT = 20, FX_GONE = 21;
	public static final double CLAW = 1.3, CLAW_FAR = 32, STAR = 2.7, FIRE = 1.3, RING_SPEED = 0.46;
	public static final int TURNED = 34, TURNS_BACK = 80, TIDE = 66, ON = 96, LIGHTS = 311;
	private static final float[] FLOORS = {1, 0.67F, 0.36F, 0.13F, 0};
	private static final double[] EDGES = {Stair.RADIUS + 3, Stair.RADIUS + 3, 22, 17, 17};
	private static final float[] HELPS = {0.92F, 0.8F, 0.6F, 0.48F, 0.3F, 0.2F};
	private static final Identifier UP = ProjectMagus.id("turned_over");

	private record Later(Vec3 at, int when, double reach, String type, float amount, int colour, Vec3 knock, Aeon by) {
	}

	private record Line(Vec3 from, Vec3 way, int when, double wide, String type, float amount, boolean fire) {
	}

	private static final class Ring {
		final Vec3 at;
		final int since;
		final Set<UUID> struck = new HashSet<>();

		Ring(Vec3 at, int since) {
			this.at = at;
			this.since = since;
		}
	}

	private final List<Later> falling = new ArrayList<>();
	private final List<Line> lines = new ArrayList<>();
	private final List<Ring> rings = new ArrayList<>();
	private final List<AeonCopyEntity> copies = new ArrayList<>();
	private final Set<Help> helped = EnumSet.noneOf(Help.class);
	private Stair stair;
	private float power = 1;
	private int halted, helps, turnOf;
	private boolean handless;
	private boolean waking = true;

	public RisenEntity(EntityType<? extends RisenEntity> type, Level level) {
		super(type, level, "noctharoth_risen", BossEvent.BossBarColor.WHITE, 0xC8B8FF);
	}

	public static AttributeSupplier.Builder attributes() {
		return RealmBoss.attributes(1000, 6);
	}

	public void rise(Stair stair, float health, float power) {
		this.stair = stair;
		this.power = power;
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000 * health);
		setHealth(getMaxHealth());
		Vec3 at = middle().add(0, 0, -10);
		snapTo(at.x, at.y, at.z, 0, 0);
		setYHeadRot(0);
		setYBodyRot(0);
	}

	/** For tests: no hello. */
	public void awake() {
		waking = false;
	}

	// ------------------------------------------------------------------ what it is

	@Override
	protected Act[] acts() {
		return Act.values();
	}

	@Override
	protected int length(Act act) {
		return act.ticks;
	}

	@Override
	protected Vec3 home() {
		return Stair.CENTRE;
	}

	@Override
	protected double ring() {
		return elsewhere != null ? room : EDGES[Math.min(4, phase())] - 3;
	}

	@Override
	protected FxKind kind() {
		return FxKind.STAIR;
	}

	@Override
	protected boolean untouchable() {
		return act() == Act.ARRIVE || act() == Act.LIGHTS || act() == Act.GONE;
	}

	@Override
	protected float hurts(LivingEntity by) {
		return act() == Act.REEL ? 1.6F : halted > 0 ? 1.2F : 1;
	}

	@Override
	protected List<Act> choices() {
		return phase() == 1 ? FIRST : phase() == 4 ? LAST : LATER;
	}

	@Override
	protected boolean allow(Act act) {
		return act != Act.SNUFF || !handless && !(prey instanceof ServerPlayer player && Seals.count(player) > 3);
	}

	@Override
	protected double stand() {
		return 8;
	}

	@Override
	protected float pace() {
		return 0.15F + 0.03F * phase();
	}

	@Override
	protected int pause() {
		return phase() == 1 ? 24 : phase() == 2 ? 17 : phase() == 3 ? 12 : 8;
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		EntityDimensions all = super.getDefaultDimensions(pose);
		return small ? EntityDimensions.scalable(1.9F, 5.2F).withEyeHeight(4.4F) : all;
	}

	private boolean small;

	@Override
	public void tick() {
		if (small != (act() == Act.SPLIT)) {
			small = !small;
			refreshDimensions();
		}
		super.tick();
	}

	/** Everybody who's up there with it, wherever they've got to. */
	@Override
	protected List<ServerPlayer> company() {
		if (SpellEngine.state(this).onlyHarms instanceof ServerPlayer one) {
			return List.of(one);
		}
		return elsewhere != null ? super.company() : ((ServerLevel) level()).players().stream().filter(player -> player.isAlive() && !player.isSpectator()).toList();
	}

	// ------------------------------------------------------------------ being hit

	/** However hard the hit, there's a part of it that has to happen first. */
	private float floor() {
		return getMaxHealth() * FLOORS[Math.min(4, phase())];
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return super.hurtServer(level, source, amount);
		}
		if (phase() < 4 && !untouchable()) {
			if (getHealth() <= floor() + 0.5F) {
				return false;
			}
			amount = Math.min(amount, (getHealth() - floor()) * 1.6F + 1); // its armour takes some of that
		}
		boolean was = act() == Act.SPLIT;
		float before = getHealth();
		boolean hurt = super.hurtServer(level, source, amount);
		if (phase() < 4 && getHealth() < floor()) {
			setHealth(floor());
		}
		if (was && hurt && before > getHealth()) {
			// There wasn't a shadow under that one.
			say("found");
			begin(Act.REEL);
		}
		return hurt;
	}

	/** Takes some off it, for somebody who isn't here. */
	private void chip(float amount) {
		setHealth(Math.max(Math.max(floor(), 1), getHealth() - amount));
	}

	@Override
	protected boolean hit(LivingEntity who, String type, float amount, Vec3 knock) {
		return super.hit(who, type, amount * power, knock);
	}

	@Override
	protected boolean turn() {
		if (waking) {
			waking = false;
			begin(Act.ARRIVE);
			return true;
		}
		if (phase() < 4 && getHealth() <= floor() + 0.5F) {
			if (phase() == 3) {
				begin(Act.LIGHTS);
			} else {
				phase(phase() + 1);
				if (stair != null) {
					stair.shrink(EDGES[phase()]);
				} else if (elsewhere != null) {
					room = Math.max(7, room - 1);
				}
				say("phase" + phase());
				begin(Act.SPLIT);
			}
			return true;
		}
		return false;
	}

	@Override
	protected void started(ServerLevel level, Act act) {
		if (act != Act.SPLIT) {
			copies.forEach(AeonCopyEntity::discard);
			copies.clear();
		}
		switch (act) {
			case ARRIVE -> {
				show(FX_ARRIVE, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.RISEN_WAKE, 6, 1);
			}
			case REEL -> {
				show(FX_REEL, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.GOD_HURT, 5, 1.1F);
				lines.clear();
				falling.clear();
			}
			case SPLIT -> {
				turnOf = 0;
				show(FX_POP, position(), new Vec3(1, 0, 0));
				MagusSounds.play(level, position(), MagusSounds.RISEN_SPLIT, 5, 1);
				List<Aeon> all = new ArrayList<>(Arrays.asList(Aeon.values()));
				Collections.shuffle(all, new Random(random.nextLong()));
				for (Aeon aeon : all) {
					AeonCopyEntity copy = MagusEntities.AEON_COPY.create(level, EntitySpawnReason.MOB_SUMMONED);
					copy.setup(this, aeon);
					copy.stand(position(), middle());
					copies.add(copy);
				}
				shuffle();
				copies.forEach(level::addFreshEntity);
				for (ServerPlayer player : company()) {
					player.sendOverlayMessage(Component.translatable("hint.projectmagus.noctharoth_risen.split").withColor(0xE8E0FF));
				}
			}
			case LIGHTS, GONE -> {
				clear(level);
				for (ServerPlayer player : company()) {
					settle(player);
				}
			}
			default -> {
			}
		}
	}

	/** Everybody somewhere else, all at once. */
	private void shuffle() {
		int spots = copies.size() + 1;
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < spots; i++) {
			order.add(i);
		}
		Collections.shuffle(order, new Random(random.nextLong()));
		double turn = random.nextDouble() * Math.PI * 2, out = Math.min(ring() - 3, 15);
		for (int i = 0; i < spots; i++) {
			double a = turn + Math.PI * 2 * order.get(i) / spots;
			Vec3 at = middle().add(Math.cos(a) * out, 0, Math.sin(a) * out);
			show(FX_POP, at, Vec3.ZERO);
			if (i < copies.size()) {
				copies.get(i).stand(at, middle());
			} else {
				jump(at);
				face(middle(), 360);
			}
		}
	}

	/** One of them has been let go of. */
	void freed(AeonCopyEntity copy, ServerPlayer by) {
		copies.remove(copy);
		ServerLevel level = (ServerLevel) level();
		show(FX_FREED, copy.position(), new Vec3(copy.aeon().ordinal(), 0, 0));
		MagusSounds.play(level, copy.position(), MagusSounds.LIGHTS_ON, 1.5F, 1.2F + 0.06F * copy.aeon().ordinal());
		Component line = Component.translatable("message.projectmagus.noctharoth_risen.freed." + copy.aeon().name().toLowerCase(java.util.Locale.ROOT)).withColor(copy.aeon().colour);
		for (ServerPlayer player : company()) {
			player.sendSystemMessage(line);
		}
		if (by != null) {
			by.heal(3);
		}
	}

	public List<AeonCopyEntity> copies() {
		return copies;
	}

	@Override
	protected void clear(ServerLevel level) {
		falling.clear();
		lines.clear();
		rings.clear();
		copies.forEach(AeonCopyEntity::discard);
		copies.clear();
		level.getEntitiesOfClass(DartEntity.class, new net.minecraft.world.phys.AABB(middle(), middle()).inflate(50, 40, 50), dart -> dart.getOwner() == this).forEach(net.minecraft.world.entity.Entity::discard);
		for (ServerPlayer player : level.players()) {
			settle(player);
		}
	}

	@Override
	protected void given(ServerLevel level) {
		discard();
	}

	/** Puts down back where it was. */
	public static void settle(ServerPlayer player) {
		AttributeInstance gravity = player.getAttribute(Attributes.GRAVITY);
		if (gravity != null && gravity.hasModifier(UP)) {
			gravity.removeModifier(UP);
		}
	}

	// ------------------------------------------------------------------ everything that it has left lying about

	private void mark(Vec3 at, int later, double reach, String type, float amount, int colour, Vec3 knock) {
		mark(at, later, reach, type, amount, colour, knock, null);
	}

	private void mark(Vec3 at, int later, double reach, String type, float amount, int colour, Vec3 knock, Aeon by) {
		Vec3 on = inside(new Vec3(at.x, middle().y, at.z));
		falling.add(new Later(on, tickCount + later, reach, type, amount, colour, knock, by));
		show(FX_MARK, on, new Vec3(reach, later, colour));
	}

	private void line(Vec3 from, Vec3 way, int later, double far, double wide, String type, float amount, boolean fire) {
		lines.add(new Line(from, way.scale(far), tickCount + later, wide, type, amount, fire));
		show(fire ? FX_FIRE_LINE : FX_LINE, from, new Vec3(way.x * far, later, way.z * far));
	}

	@Override
	protected void always(ServerLevel level) {
		halted--;
		for (Later star : List.copyOf(falling)) {
			if (tickCount < star.when) {
				continue;
			}
			falling.remove(star);
			show(FX_LAND, star.at, new Vec3(star.reach, 0, star.colour));
			MagusSounds.play(level, star.at, star.by == Aeon.GORRIM ? MagusSounds.FIRST_SLAM : MagusSounds.STAR_LAND, 2, 0.9F + 0.2F * random.nextFloat());
			for (LivingEntity near : foes(star.at, star.reach)) {
				if (near.getY() < star.at.y + 2.6 && hit(near, star.type, star.amount, star.knock) && star.by == Aeon.VAYLE) {
					near.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 50, 1, false, false));
				}
			}
		}
		for (Line line : List.copyOf(lines)) {
			if (tickCount < line.when) {
				continue;
			}
			lines.remove(line);
			show(line.fire ? FX_FIRE : FX_CLAW, line.from, line.way);
			MagusSounds.play(level, line.from.add(line.way.scale(0.3)), line.fire ? MagusSounds.VENT_BLOW : MagusSounds.RISEN_CLAW, 2, 1);
			Vec3 along = line.way.normalize();
			for (LivingEntity near : foes(line.from.add(line.way.scale(0.5)), line.way.length() / 2 + 2)) {
				Vec3 off = near.position().subtract(line.from).multiply(1, 0, 1);
				double far = off.dot(along);
				if (far > -0.5 && far < line.way.length() + 0.5 && Math.abs(off.x * along.z - off.z * along.x) < line.wide + near.getBbWidth() / 2 && near.getY() < middle().y + 2.8 && hit(near, line.type, line.amount, along.scale(0.4).add(0, 0.35, 0)) && line.fire) {
					near.igniteForSeconds(3);
				}
			}
		}
		rings.removeIf(ring -> 1.5 + (tickCount - ring.since) * RING_SPEED > ring() * 2);
		for (Ring ring : rings) {
			double r = 1.5 + (tickCount - ring.since) * RING_SPEED;
			for (LivingEntity near : foes(middle(), ring() + 2)) {
				if (Math.abs(near.position().subtract(ring.at).horizontalDistance() - r) < 0.6 && near.getY() < middle().y + 0.95 && ring.struck.add(near.getUUID())) {
					hit(near, "aeon_bell", 8, near.position().subtract(ring.at).multiply(1, 0, 1).normalize().scale(0.4).add(0, 0.35, 0));
				}
			}
		}
		help(level);
	}

	// ------------------------------------------------------------------ everybody else

	private void help(ServerLevel level) {
		if (helps >= HELPS.length || obedient || act() == Act.ARRIVE || act() == Act.SPLIT || act() == Act.LIGHTS || act() == Act.GONE || act() == Act.REEL || getHealth() / getMaxHealth() > HELPS[helps]) {
			return;
		}
		helps++;
		for (Help one : Help.values()) {
			if (!helped.contains(one) && company().stream().anyMatch(one.owes)) {
				help(level, one);
				return;
			}
		}
	}

	public Set<Help> helped() {
		return helped;
	}

	/** One of them, once. */
	public void help(ServerLevel level, Help who) {
		helped.add(who);
		Component line = Component.translatable("message.projectmagus.help." + who.name().toLowerCase(java.util.Locale.ROOT)).withColor(0xFFE8B8);
		for (ServerPlayer player : company()) {
			player.sendSystemMessage(line);
		}
		show(FX_HELP, position(), new Vec3(who.ordinal(), 0, 0));
		switch (who) {
			case FIRST -> {
				MagusSounds.play(level, position(), MagusSounds.FIRST_SLAM, 5, 0.8F);
				chip(40);
				begin(Act.REEL);
			}
			case VAYLE -> {
				MagusSounds.play(level, position(), MagusSounds.VAYLE_HUM, 3, 1);
				for (ServerPlayer player : company()) {
					player.heal(12);
					player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 40, 2, false, false));
				}
			}
			case COLLECTOR -> {
				// He has come for something that was never given to it.
				MagusSounds.play(level, position(), MagusSounds.SEAL_SLAM, 4, 0.8F);
				handless = true;
				chip(20);
				for (ServerPlayer player : company()) {
					Seals.free(player);
				}
				if (act() == Act.SNUFF) {
					over();
				}
			}
			case KING -> {
				MagusSounds.play(level, position(), MagusSounds.HOUR_STOP, 4, 0.8F);
				halted = 110;
				lines.clear();
				falling.clear();
				over();
			}
			case MICHAEL -> {
				MagusSounds.play(level, position(), MagusSounds.MICHAEL_SPEAR, 5, 1);
				chip(70);
				over();
			}
			case AZBERITH -> {
				MagusSounds.play(level, position(), MagusSounds.DUKE_CHAIN, 5, 0.9F);
				chip(50);
				halted = 50;
				over();
			}
		}
	}

	// ------------------------------------------------------------------ what it does

	private void claws(float spread) {
		Vec3 to = aimed().subtract(position()).multiply(1, 0, 1).normalize();
		if (to.lengthSqr() < 0.5) {
			to = ahead();
		}
		for (int i = -1; i <= 1; i++) {
			line(position(), to.yRot(i * spread), 20, CLAW_FAR, CLAW, "risen_claw", 12, false);
		}
	}

	private Vec3 lead(LivingEntity who, double ticks) {
		return who.position().add(who.getKnownMovement().multiply(1, 0, 1).scale(ticks));
	}

	/** One of the six, from wherever it's standing. */
	private void aeon(ServerLevel level, Aeon which, Vec3 from) {
		if (prey == null) {
			return;
		}
		Vec3 at = prey.position(), to = at.subtract(from).multiply(1, 0, 1).normalize();
		switch (which) {
			case SOLENNE -> line(from, to, 24, 30, FIRE, "aeon_fire", 10, true);
			case VAYLE -> mark(lead(prey, 6), 26, 3.4, "aeon_dusk", 8, which.ordinal(), Vec3.ZERO, which);
			case MORROWEN -> {
				rings.add(new Ring(from, tickCount));
				show(FX_RING, from, new Vec3(ring() * 2, RING_SPEED, which.ordinal()));
				MagusSounds.play(level, from, MagusSounds.CLOCK_STRIKE, 1.2F, 1.5F);
			}
			case GORRIM -> mark(lead(prey, 8), 30, 4.2, "aeon_stone", 13, which.ordinal(), new Vec3(0, 0.7, 0), which);
			case ASTRIEN -> {
				Vec3 hand = from.add(0, 3, 0);
				for (int i = -2; i <= 2; i++) {
					level.addFreshEntity(new DartEntity(level, this, DartEntity.Look.STAR, hand.add(to.cross(new Vec3(0, 1, 0)).scale(i * 0.9)), at.add(0, 1, 0).subtract(hand).normalize().yRot(-i * 0.1F), 1.15, 6 * power, 1.4F).after(16));
				}
			}
			case ANSUR -> {
				double turn = random.nextDouble() * 6.28;
				Vec3 mid = at.add(0, 1, 0);
				for (int i = 0; i < 7; i++) {
					double a = turn + Math.PI * 2 * i / 10;
					Vec3 start = mid.add(Math.cos(a) * 7, 0.15, Math.sin(a) * 7);
					level.addFreshEntity(new DartEntity(level, this, DartEntity.Look.HAND, start, mid.subtract(start), 1.2, 5 * power, 2.2F).after(26));
				}
			}
		}
	}

	@Override
	protected void run(ServerLevel level, Act act, int t) {
		if (halted > 0 && act != Act.LIGHTS && act != Act.GONE) {
			actTick--;
			return;
		}
		switch (act) {
			case ARRIVE -> {
				if (t == 50) {
					say("arrive1");
				}
				if (t == 104) {
					say("arrive2");
				}
				if (t == 160) {
					say("arrive3");
					MagusSounds.play(level, position(), MagusSounds.GOD_ROAR, 6, 1.15F);
				}
			}
			case CLAWS -> {
				if (t == 6 || t == 34 || t == 62) {
					face(aimed(), 360);
					claws(t == 34 ? 0.5F : 0.3F);
				}
			}
			case DEAD_STARS -> {
				if (t >= 8 && t < 92 && (t - 8) % (phase() > 2 ? 6 : 8) == 0) {
					int n = (t - 8) / (phase() > 2 ? 6 : 8);
					if (n % 2 == 0 && prey != null) {
						mark(lead(prey, 10), 30, STAR, "dead_star", 10, 6, new Vec3(0, 0.4, 0));
					}
					double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * ring();
					mark(middle().add(Math.cos(a) * r, 0, Math.sin(a) * r), 34, STAR, "dead_star", 10, 6, new Vec3(0, 0.4, 0));
				}
			}
			case SNUFF -> {
				face(aimed(), 10);
				if (t == 6 && prey != null) {
					say("snuff");
					show(FX_REACH, chest(), new Vec3(prey.getId(), 44, 0));
					MagusSounds.play(level, position(), MagusSounds.DARK_CAST, 3, 1);
				}
				if (t == 50 && prey != null && prey.distanceTo(this) < 40 && !parried(prey)) {
					hit(prey, "snuffed", 6, Vec3.ZERO);
					show(FX_TAKEN, prey.getBoundingBox().getCenter(), chest().subtract(prey.getBoundingBox().getCenter()));
					if (prey instanceof ServerPlayer player) {
						Seals.take(player, 20 * 26);
					}
				}
			}
			case TURN -> turnOver(level, t);
			case STILL -> still(level, t);
			case SPLIT -> split(level, t);
			case LIGHTS -> lights(level, t);
			case GONE -> finish(level, t);
			default -> {
			}
		}
	}

	/** Everybody that it has anything to do with, however high up they are. */
	private List<LivingEntity> about() {
		List<LivingEntity> all = new ArrayList<>(company());
		if (prey != null && !all.contains(prey)) {
			all.add(prey);
		}
		return all;
	}

	private void turnOver(ServerLevel level, int t) {
		if (t == 6) {
			say("turn");
			show(FX_TURN, middle(), new Vec3(TURNED - 6, TURNS_BACK - TURNED, ring()));
			MagusSounds.play(level, middle(), MagusSounds.WORLD_TURN, 5, 1);
		}
		if (t == TURNED) {
			for (LivingEntity near : about()) {
				AttributeInstance gravity = near.getAttribute(Attributes.GRAVITY);
				if (gravity != null) {
					gravity.addOrUpdateTransientModifier(new AttributeModifier(UP, -1.26, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				}
				SpellEngine.impulse(near, new Vec3(near.getDeltaMovement().x, 0.34, near.getDeltaMovement().z));
			}
		}
		if (t > TURNED && t < TURNS_BACK + 40) {
			for (LivingEntity near : about()) {
				near.resetFallDistance();
			}
		}
		if ((t == TURNED + 12 || t == TURNED + 30) && prey != null) {
			Vec3 hand = position().add(0, 7, 0), at = prey.getBoundingBox().getCenter().add(0, 2, 0);
			for (int i = -2; i <= 2; i++) {
				level.addFreshEntity(new DartEntity(level, this, DartEntity.Look.STAR, hand, at.subtract(hand).normalize().yRot(i * 0.17F), 1.0, 5 * power, 1.6F).after(6));
			}
		}
		if (t == TIDE) {
			// Anybody who found a way of staying down there shouldn't have.
			show(FX_TIDE, middle(), new Vec3(ring() + 2, 0, 0));
			MagusSounds.play(level, middle(), MagusSounds.VOID_COLLAPSE, 4, 0.7F);
			for (LivingEntity near : foes(middle(), ring() + 4)) {
				if (near.getY() < middle().y + 2.5) {
					hit(near, "turned_over", 14, new Vec3(0, 0.8, 0));
				}
			}
		}
		if (t == TURNS_BACK) {
			MagusSounds.play(level, middle(), MagusSounds.WORLD_TURN, 4, 1.3F);
			for (LivingEntity near : about()) {
				AttributeInstance gravity = near.getAttribute(Attributes.GRAVITY);
				if (gravity != null) {
					gravity.removeModifier(UP);
				}
			}
		}
	}

	private void still(ServerLevel level, int t) {
		if (t == 4) {
			say("still");
		}
		if (t == 20 && prey != null) {
			for (ServerPlayer player : company()) {
				SpellEngine.impulse(player, Vec3.ZERO);
				SpellEngine.stagger(player, 24);
				SpellEngine.setRooted(player, 24);
			}
			show(FX_STILL, middle(), new Vec3(26, 0, ring()));
			MagusSounds.play(level, middle(), MagusSounds.HOUR_STOP, 4, 0.5F);
		}
		if (t == 30 && prey != null) {
			// You can hear it walking round.
			show(FX_POP, position(), Vec3.ZERO);
			jump(prey.position().subtract(Vec3.directionFromRotation(0, prey.getYRot()).scale(7)));
			face(prey.position(), 360);
			show(FX_POP, position(), Vec3.ZERO);
			mark(prey.position(), 40, 5.2, "risen_still", 15, 7, new Vec3(0, 0.7, 0));
		}
		if (t == 74 && prey != null) {
			face(aimed(), 360);
			claws(0.4F);
		}
	}

	private void split(ServerLevel level, int t) {
		if (copies.isEmpty()) {
			say("alone");
			begin(Act.REEL);
			return;
		}
		if (t % 190 == 0 && t < 600) {
			shuffle();
		}
		int every = phase() == 2 ? 34 : 27;
		if (t > 26 && t % every == 0) {
			AeonCopyEntity next = copies.get(turnOf++ % copies.size());
			next.strike();
			aeon(level, next.aeon(), next.position());
			if (turnOf % 4 == 0) {
				// It joins in now and then. It wouldn't be fair, otherwise.
				aeon(level, copies.get(random.nextInt(copies.size())).aeon(), position());
			}
		}
		if (t == Act.SPLIT.ticks - 1) {
			say("unfound");
			for (AeonCopyEntity copy : copies) {
				aeon(level, copy.aeon(), copy.position());
			}
		}
	}

	private void lights(ServerLevel level, int t) {
		Vec3 to = middle().add(0, 0, -6).subtract(position()).multiply(1, 0, 1);
		if (to.length() > 0.4) {
			glide(to.normalize().scale(Math.min(0.4, to.length())));
		}
		face(aimed(), 6);
		switch (t) {
			case 8 -> say("out1");
			case 50 -> {
				show(FX_OUT, middle(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.LIGHTS_OFF, 6, 1);
				for (ServerPlayer player : company()) {
					Seals.all(player, 20 * 60);
					SpellEngine.state(player).mana = 0;
					SpellEngine.state(player).dirty = true;
					player.setHealth(Math.min(player.getHealth(), player.getMaxHealth() * 0.3F));
				}
				say("out2");
			}
			case ON -> {
				// One for each of them. Somebody kept count.
				show(FX_LIT, middle(), new Vec3(130, 0, 0));
				MagusSounds.play(level, middle(), MagusSounds.LIGHTS_ON, 6, 1);
				tell("lit1");
			}
			case ON + 70 -> say("lit2");
			case ON + 130 -> tell("lit3");
			case ON + 160 -> {
				for (ServerPlayer player : company()) {
					Seals.free(player);
					CasterState state = SpellEngine.state(player);
					Arrays.fill(state.cooldowns, 0);
					state.mana = state.maxMana;
					state.manaRegen = 2;
					state.power = 1.6F;
					state.dirty = true;
					player.setHealth(player.getMaxHealth());
				}
				show(FX_LIT, middle(), new Vec3(0, 1, 0));
				MagusSounds.play(level, middle(), MagusSounds.LIGHTS_ON, 5, 1.4F);
				tell("lit4");
			}
			case 329 -> phase(4);
			default -> {
			}
		}
	}

	/** Something that nobody in particular is saying. */
	private void tell(String line) {
		for (ServerPlayer player : company()) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.noctharoth_risen." + line).withColor(0xFFF4D0));
		}
	}

	private void finish(ServerLevel level, int t) {
		switch (t) {
			case 30 -> say("end1");
			case 100 -> say("end2");
			case 176 -> say("end3");
			case 256 -> say("end4");
			case 320 -> {
				show(FX_GONE, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.RISEN_GONE, 6, 1);
				for (ServerPlayer player : company()) {
					player.sendSystemMessage(Component.translatable("message.projectmagus.noctharoth_risen.reward").withColor(0xE8ECFF));
				}
				for (ServerPlayer player : rewarded()) {
					reward(player);
				}
			}
			default -> {
			}
		}
		if (t >= Act.GONE.ticks) {
			discard();
		}
	}

	private void reward(ServerPlayer player) {
		boolean first = Stair.climb(player);
		if (first || random.nextFloat() < 0.15F) {
			Realms.give(player, new ItemStack(MagusItems.LAST_LIGHT));
		}
		Realms.give(player, new ItemStack(Items.NETHER_STAR, 3));
		var relics = new ArrayList<>(MagusItems.RELICS.values());
		Realms.give(player, new ItemStack(relics.get(random.nextInt(relics.size()))));
		Pages.award(player, Pages.From.STAIR);
		Pages.award(player, Pages.From.STAIR);
		flopfleee.projectmagus.magic.Mastery.earn(player, 400);
	}

	@Override
	protected boolean holdsAnyone() {
		return act() != Act.GONE;
	}

	@Override
	protected Act ending() {
		return Act.GONE;
	}
}
