package flopfleee.projectmagus.entity;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.crossing.Crossing;
import flopfleee.projectmagus.crossing.Roads;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.item.Arm;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.lore.Pages;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.realm.Realms;
import flopfleee.projectmagus.realm.Seals;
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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Azberith's man. He has read the third clause, and as far as he's concerned everybody's magic was left behind by somebody,
 * which makes it his employer's, and he has come for it. He is very polite. He takes your spells one at a time, and writes
 * each of them down.
 *
 * <p>Twice, he gets the contract out, and there's no hurting him while he's holding it up. But it wasn't left behind. It was
 * given, and every one of them signed something to say so. Put those in front of him and make him read them out.
 */
public class CollectorEntity extends RealmBoss<CollectorEntity.Act> {
	public enum Act {
		NONE(0),
		ARRIVE(110),
		/** Pens, in a fan, three times. */
		QUILLS(96),
		/** Something very heavy, on where you're standing. */
		STAMP(104),
		/** Two chains across the whole court, and then two more. */
		CHAINS(92),
		/** Every other slice of the floor is overdrawn. */
		AUDIT(120),
		/** Goes past you with the scythe out, and comes back. */
		REAP(104),
		BAILIFFS(54),
		/** He picks a spell and holds out his hand for it. Stop him, or block it. */
		REPOSSESS(70),
		/** A ring that closes in. It's what he calls interest. */
		INTEREST(110),
		/** He gets the paper out. */
		CONTRACT(1400),
		/** He's reading. He can't help it. */
		READ(120),
		GONE(230);

		final int ticks;

		Act(int ticks) {
			this.ticks = ticks;
		}
	}

	private static final List<Act> FIRST = List.of(Act.QUILLS, Act.STAMP, Act.CHAINS, Act.REAP, Act.REPOSSESS);
	private static final List<Act> SECOND = List.of(Act.QUILLS, Act.STAMP, Act.CHAINS, Act.AUDIT, Act.REAP, Act.BAILIFFS, Act.REPOSSESS);
	private static final List<Act> THIRD = List.of(Act.QUILLS, Act.STAMP, Act.AUDIT, Act.REAP, Act.INTEREST, Act.REPOSSESS, Act.CHAINS);

	/** What CROSSING is showing. */
	public static final int FX_MARK = 5, FX_SLAM = 6, FX_CHAIN_LINE = 7, FX_CHAIN = 8, FX_ARRIVE = 20, FX_STAMP = 21, FX_STAMPED = 22, FX_SLICES = 23, FX_ERUPT = 24, FX_REAP_LINE = 25, FX_REAP = 26, FX_REACH = 27, FX_TAKEN = 28, FX_RING = 29, FX_CONTRACT = 30, FX_READ = 31, FX_TORN = 32, FX_BLOCK = 33, FX_RETURN = 34, FX_VANISH = 35;
	public static final double PRESS = 3.4, RING_SPEED = 0.24, SCYTHE = 2.2;
	public static final int SLICES = 8, DEEDS = 3, RING_TICKS = 96;
	private static final float SECOND_AT = 0.68F, THIRD_AT = 0.34F;
	private static final EntityDataAccessor<Integer> READ = SynchedEntityData.defineId(CollectorEntity.class, EntityDataSerializers.INT);

	private record Press(Vec3 at, int when) {
	}

	private final List<Press> presses = new ArrayList<>();
	private final Map<UUID, Integer> carrying = new HashMap<>();
	private final Set<UUID> ringed = new HashSet<>();
	private int reads;
	private int turned;
	private int ringSince = -1;
	private boolean spokenFor;

	public CollectorEntity(EntityType<? extends CollectorEntity> type, Level level) {
		super(type, level, "collector", BossEvent.BossBarColor.RED, 0xFF8070);
	}

	public static AttributeSupplier.Builder attributes() {
		return RealmBoss.attributes(700, 4);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(READ, 0);
	}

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
		return Vec3.atBottomCenterOf(Roads.court());
	}

	@Override
	protected double ring() {
		return elsewhere != null ? room : Roads.RING;
	}

	@Override
	protected FxKind kind() {
		return FxKind.CROSSING;
	}

	/** How many deeds he has been made to read so far. For whoever is drawing him. */
	public int read() {
		return entityData.get(READ);
	}

	public void call(LivingEntity who) {
		Vec3 at = middle();
		snapTo(at.x, at.y, at.z - 9, 0, 0);
		setYHeadRot(0);
		setYBodyRot(0);
		prey = who;
		begin(Act.ARRIVE);
	}

	@Override
	protected boolean untouchable() {
		return act() == Act.ARRIVE || act() == Act.GONE || act() == Act.CONTRACT;
	}

	@Override
	protected float hurts(LivingEntity by) {
		return act() == Act.READ ? 1.7F : 1;
	}

	/** They have hit him while he has the contract up. It doesn't do anything, unless they're holding something worth reading. */
	@Override
	protected void glanced(LivingEntity by) {
		if (act() != Act.CONTRACT || !(by instanceof ServerPlayer player)) {
			return;
		}
		Integer deed = carrying.remove(player.getUUID());
		if (deed != null) {
			hand(player, deed);
			return;
		}
		if (tickCount % 5 == 0) {
			show(FX_BLOCK, chest(), Vec3.ZERO);
		}
		if (tickCount % 80 < 6) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.collector.contract").withColor(0xFFD0A0));
		}
	}

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer giver && act() == Act.CONTRACT && carrying.containsKey(player.getUUID())) {
			hand(giver, carrying.remove(player.getUUID()));
			return InteractionResult.SUCCESS;
		}
		return super.mobInteract(player, hand);
	}

	/** Somebody has picked one up. @return whether they had a hand free */
	boolean carry(ServerPlayer player, int deed) {
		if (carrying.containsKey(player.getUUID())) {
			return false;
		}
		carrying.put(player.getUUID(), deed);
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.collector.carry").withColor(0xFFE8B0));
		return true;
	}

	public boolean carrying(Player player) {
		return carrying.containsKey(player.getUUID());
	}

	private void hand(ServerPlayer player, int deed) {
		turned++;
		int all = read() + 1;
		entityData.set(READ, all);
		show(FX_READ, chest(), new Vec3(deed, 0, 0));
		MagusSounds.play((ServerLevel) level(), position(), MagusSounds.PAPER, 2.5F, 0.9F);
		say("deed." + deed);
		for (ServerPlayer each : company()) {
			if (Seals.free(each)) {
				each.sendOverlayMessage(Component.translatable("hint.projectmagus.unsealed").withColor(0xFFE8B0));
			}
		}
		if (turned >= DEEDS) {
			reads++;
			begin(Act.READ);
		}
	}

	@Override
	protected boolean allow(Act act) {
		return switch (act) {
			case BAILIFFS -> level().getEntitiesOfClass(RoadMob.class, getBoundingBox().inflate(40)).size() < 2;
			case REPOSSESS -> prey instanceof ServerPlayer player && Seals.count(player) < 3 || !(prey instanceof ServerPlayer);
			default -> true;
		};
	}

	@Override
	protected List<Act> choices() {
		return phase() == 1 ? FIRST : phase() == 2 ? SECOND : THIRD;
	}

	@Override
	protected double stand() {
		return 7;
	}

	@Override
	protected float pace() {
		return phase() == 3 ? 0.2F : 0.14F;
	}

	@Override
	protected int pause() {
		return phase() == 1 ? 26 : phase() == 2 ? 20 : 14;
	}

	@Override
	protected boolean turn() {
		float left = getHealth() / getMaxHealth();
		if (phase() == 1 && left <= SECOND_AT || phase() == 2 && left <= THIRD_AT) {
			phase(phase() + 1);
			begin(Act.CONTRACT);
			return true;
		}
		return false;
	}

	@Override
	protected void started(ServerLevel level, Act act) {
		switch (act) {
			case ARRIVE -> {
				show(FX_ARRIVE, position(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.QUILL_SCRATCH, 3, 0.7F);
			}
			case CONTRACT -> {
				turned = 0;
				carrying.clear();
				clear(level);
				say(reads == 0 ? "contract" : "contract.again");
				MagusSounds.play(level, position(), MagusSounds.PAPER, 4, 0.6F);
				show(FX_CONTRACT, position(), Vec3.ZERO);
			}
			case READ -> {
				show(FX_TORN, chest(), Vec3.ZERO);
				MagusSounds.play(level, position(), MagusSounds.COLLECTOR_HURT, 3, 1);
				say(reads == 1 ? "reads" : "reads.again");
			}
			case GONE -> {
				clear(level);
				MagusSounds.play(level, position(), MagusSounds.COLLECTOR_HURT, 4, 0.7F);
				for (ServerPlayer player : company()) {
					Seals.free(player);
				}
			}
			default -> {
			}
		}
	}

	@Override
	protected void clear(ServerLevel level) {
		presses.clear();
		ringSince = -1;
		AABB all = new AABB(middle(), middle()).inflate(ring() + 12, 20, ring() + 12);
		level.getEntitiesOfClass(RoadMob.class, all).forEach(net.minecraft.world.entity.Entity::discard);
		level.getEntitiesOfClass(DartEntity.class, all).forEach(net.minecraft.world.entity.Entity::discard);
		level.getEntitiesOfClass(DeedEntity.class, all).forEach(net.minecraft.world.entity.Entity::discard);
	}

	@Override
	protected void given(ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			Seals.free(player);
		}
		Crossing.gone(this);
		discard();
	}

	private void press(Vec3 at, int later) {
		Vec3 on = inside(new Vec3(at.x, middle().y, at.z));
		presses.add(new Press(on, tickCount + later));
		show(FX_STAMP, on, new Vec3(PRESS, later, 0));
	}

	@Override
	protected void always(ServerLevel level) {
		for (Press press : List.copyOf(presses)) {
			if (tickCount < press.when) {
				continue;
			}
			presses.remove(press);
			show(FX_STAMPED, press.at, new Vec3(PRESS, 0, 0));
			MagusSounds.play(level, press.at, MagusSounds.SEAL_SLAM, 2.5F, 0.8F);
			for (LivingEntity near : foes(press.at, PRESS)) {
				if (near.getY() < press.at.y + 2.5) {
					hit(near, "collector_stamp", 10, near.position().subtract(press.at).multiply(1, 0, 1).normalize().scale(0.5).add(0, 0.35, 0));
				}
			}
		}
		if (ringSince >= 0) {
			double r = ring() - 1 - (tickCount - ringSince) * RING_SPEED;
			if (r < 2.5) {
				ringSince = -1;
				return;
			}
			for (LivingEntity near : foes(middle(), ring() + 2)) {
				double d = near.position().subtract(middle()).horizontalDistance();
				if (Math.abs(d - r) < 0.55 && near.getY() < middle().y + 1.1 && ringed.add(near.getUUID())) {
					hit(near, "collector_interest", 8, near.position().subtract(middle()).multiply(1, 0, 1).normalize().scale(-0.35).add(0, 0.3, 0));
				}
			}
		}
	}

	private void slash(ServerLevel level, int in) {
		if (in == 0) {
			face(aimed(), 360);
			way = ahead();
			struck.clear();
			show(FX_REAP_LINE, position(), way.scale(18));
			MagusSounds.play(level, position(), MagusSounds.QUILL_SCRATCH, 1.6F, 1.2F);
		} else if (in == 15) {
			show(FX_REAP, position(), way.scale(18));
			MagusSounds.play(level, position(), MagusSounds.COLLECTOR_SWING, 2.5F, 1);
		}
		if (in >= 15 && in < 28) {
			glide(way.scale(1.4));
			for (LivingEntity near : foes(position(), SCYTHE)) {
				if (struck.add(near.getUUID())) {
					if (parried(near)) {
						return;
					}
					hit(near, "collector_scythe", 10, way.scale(0.4).add(0, 0.3, 0));
				}
			}
		}
	}

	@Override
	protected void run(ServerLevel level, Act act, int t) {
		switch (act) {
			case ARRIVE -> {
				if (t == 30) {
					say("arrive");
				}
				if (t == 74) {
					say("arrive.demand");
				}
			}
			case QUILLS -> {
				int in = t % 30;
				if (t > 90) {
					return;
				}
				Vec3 hand = position().add(0, 2.5, 0);
				if (in < 12) {
					face(aimed(), 20);
				}
				if (in == 12) {
					int many = phase() == 3 ? 7 : 5;
					Vec3 to = aimed().add(0, 0.9, 0);
					for (int i = 0; i < many; i++) {
						// They hang behind him in a row, and then they all go at once.
						double side = (i - (many - 1) / 2.0);
						Vec3 from = hand.add(ahead().cross(new Vec3(0, 1, 0)).scale(side * 0.9)).add(0, 0.7 - Math.abs(side) * 0.2, 0);
						DartEntity quill = new DartEntity(level, this, DartEntity.Look.QUILL, from, to.subtract(from).normalize().yRot((float) side * -0.07F), 1.5, 6, 1.3F).after(11);
						level.addFreshEntity(quill);
					}
					MagusSounds.play(level, hand, MagusSounds.QUILL_SCRATCH, 2, 1);
				}
			}
			case STAMP -> {
				if (prey != null && t >= 10 && t <= 70 && t % (phase() == 1 ? 24 : 16) == 10 % (phase() == 1 ? 24 : 16)) {
					press(prey.position().add(prey.getKnownMovement().multiply(1, 0, 1).scale(8)), 26);
				}
			}
			case CHAINS -> {
				if (t == 10 || t == 46) {
					double turn = Math.atan2(aimed().z - middle().z, aimed().x - middle().x) + (t == 10 ? 0 : 0.78);
					for (int i = 0; i < 2; i++) {
						Vec3 along = new Vec3(Math.cos(turn + i * Math.PI / 2), 0, Math.sin(turn + i * Math.PI / 2));
						show(FX_CHAIN_LINE, middle().add(along.scale(-ring())).add(0, 0.7, 0), along.scale(ring() * 2));
						lines.add(new Line(along, tickCount + 24));
					}
				}
				for (Line line : List.copyOf(lines)) {
					if (tickCount < line.when) {
						continue;
					}
					lines.remove(line);
					show(FX_CHAIN, middle().add(line.along.scale(-ring())).add(0, 0.7, 0), line.along.scale(ring() * 2));
					MagusSounds.play(level, middle(), MagusSounds.CHAIN_RATTLE, 3, 0.9F);
					struck.clear();
					for (LivingEntity near : foes(middle(), ring() + 1)) {
						Vec3 off = near.position().subtract(middle());
						if (Math.abs(off.x * line.along.z - off.z * line.along.x) < 1 && near.getY() < middle().y + 1.9 && struck.add(near.getUUID())) {
							hit(near, "collector_chain", 8, new Vec3(0, 0.2, 0));
							flopfleee.projectmagus.magic.SpellEngine.stagger(near, 14);
						}
					}
				}
			}
			case AUDIT -> {
				for (int round = 0; round < 3; round++) {
					int at = 8 + round * 36;
					if (t == at) {
						say("audit." + round);
						show(FX_SLICES, middle(), new Vec3(round % 2, 28, ring()));
						MagusSounds.play(level, middle(), MagusSounds.QUILL_SCRATCH, 3, 0.9F);
					}
					if (t == at + 28) {
						show(FX_ERUPT, middle(), new Vec3(round % 2, 0, ring()));
						MagusSounds.play(level, middle(), MagusSounds.SEAL_SLAM, 3, 0.7F);
						for (LivingEntity near : foes(middle(), ring() + 1)) {
							if (owed(near.position().subtract(middle()), round % 2) && near.getY() < middle().y + 2.2) {
								hit(near, "collector_audit", 11, new Vec3(0, 0.55, 0));
							}
						}
					}
				}
			}
			case REAP -> {
				if (t >= 6 && t < 102) {
					slash(level, (t - 6) % 32);
				}
			}
			case BAILIFFS -> {
				if (t == 26) {
					say("bailiffs");
					for (int i = -1; i <= 1; i += 2) {
						RoadMob man = MagusEntities.BAILIFF.create(level, EntitySpawnReason.MOB_SUMMONED);
						Vec3 at = inside(position().add(ahead().cross(new Vec3(0, 1, 0)).scale(i * 4)));
						man.snapTo(at.x, at.y, at.z, getYRot(), 0);
						man.setTarget(prey);
						level.addFreshEntity(man);
						show(4, at, Vec3.ZERO);
					}
				}
			}
			case REPOSSESS -> {
				face(aimed(), 10);
				if (t == 8 && prey != null) {
					say("repossess");
					show(FX_REACH, chest(), new Vec3(prey.getId(), 40, 0));
					MagusSounds.play(level, position(), MagusSounds.COLLECTOR_REACH, 2.5F, 1);
				}
				if (t == 48 && prey != null && prey.distanceTo(this) < 26 && !parried(prey) && hasLineOfSight(prey)) {
					hit(prey, "collector_reach", 5, Vec3.ZERO);
					show(FX_TAKEN, prey.getBoundingBox().getCenter(), chest().subtract(prey.getBoundingBox().getCenter()));
					if (prey instanceof ServerPlayer player) {
						Seals.take(player, 20 * 28);
					}
				}
			}
			case INTEREST -> {
				if (t == 8) {
					say("interest");
					ringSince = tickCount;
					ringed.clear();
					show(FX_RING, middle(), new Vec3(ring() - 1, 0, 0));
					MagusSounds.play(level, middle(), MagusSounds.COLLECTOR_REACH, 3, 0.7F);
				}
				if (t == 56) {
					ringSince = tickCount;
					ringed.clear();
					show(FX_RING, middle(), new Vec3(ring() - 1, 0, 0));
				}
			}
			case CONTRACT -> contract(level, t);
			case GONE -> finish(level, t);
			default -> {
			}
		}
	}

	private record Line(Vec3 along, int when) {
	}

	private final List<Line> lines = new ArrayList<>();

	/** Whether that is one of the slices that is in the red this time. */
	public static boolean owed(Vec3 off, int round) {
		return Math.floorMod((int) Math.floor((Math.atan2(off.z, off.x) + Math.PI) / (Math.PI * 2 / SLICES)), 2) == round;
	}

	private void contract(ServerLevel level, int t) {
		Vec3 to = middle().subtract(position()).multiply(1, 0, 1);
		if (to.length() > 0.3) {
			glide(to.normalize().scale(Math.min(0.3, to.length())));
		}
		face(aimed(), 6);
		if (t == 40) {
			double turn = random.nextDouble() * Math.PI * 2;
			for (int i = 0; i < DEEDS; i++) {
				double a = turn + Math.PI * 2 * i / DEEDS;
				Vec3 at = middle().add(Math.cos(a) * (ring() - 5), 1.1, Math.sin(a) * (ring() - 5));
				level.addFreshEntity(new DeedEntity(level, this, at, (reads > 0 ? DEEDS : 0) + i));
			}
			for (ServerPlayer player : company()) {
				player.sendSystemMessage(Component.translatable("message.projectmagus.collector.hint" + (reads == 0 ? "" : ".again")).withColor(0xFFE8B0));
			}
		}
		if (t == 40 && reads > 0 && level.getEntitiesOfClass(RoadMob.class, getBoundingBox().inflate(40)).isEmpty()) {
			RoadMob man = MagusEntities.BAILIFF.create(level, EntitySpawnReason.MOB_SUMMONED);
			man.snapTo(getX(), getY(), getZ() + 4, 0, 0);
			man.setTarget(prey);
			level.addFreshEntity(man);
		}
		// He isn't going to stand there and do nothing about it.
		if (t > 50 && prey != null && t % (reads == 0 ? 52 : 40) == 0) {
			press(prey.position().add(prey.getKnownMovement().multiply(1, 0, 1).scale(8)), 28);
		}
		if (t > 50 && t % 90 == 30) {
			double turn = Math.atan2(aimed().z - getZ(), aimed().x - getX());
			for (int i = 0; i < 6; i++) {
				double a = turn + Math.PI * 2 * i / 6;
				level.addFreshEntity(new DartEntity(level, this, DartEntity.Look.QUILL, position().add(0, 1.4, 0), new Vec3(Math.cos(a), 0, Math.sin(a)), 0.8, 5, 1.2F).after(14));
			}
		}
		if (t == Act.CONTRACT.ticks - 1) {
			// Nobody has shown him anything. He keeps what he has, and gets some of it back.
			heal(getMaxHealth() * 0.15F);
			say("patience");
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel server) {
			for (ServerPlayer player : server.players()) {
				Seals.free(player);
			}
		}
		super.remove(reason);
	}

	private void finish(ServerLevel level, int t) {
		if (t == 40) {
			say("end1");
		}
		if (t == 90) {
			say("end2");
		}
		if (t == 146) {
			say("end3");
		}
		if (t == 180) {
			show(FX_RETURN, chest(), Vec3.ZERO);
			MagusSounds.play(level, position(), MagusSounds.COLLECTOR_GONE, 4, 1);
			for (ServerPlayer player : rewarded()) {
				reward(player);
			}
		}
		if (t >= Act.GONE.ticks) {
			Crossing.beaten(this);
			discard();
		}
	}

	private void reward(ServerPlayer player) {
		Realms.give(player, new ItemStack(MagusItems.PENNY, 30 + random.nextInt(20)));
		boolean first = Crossing.seal(player);
		if (first) {
			Realms.give(player, new ItemStack(MagusItems.CROSSING_SEAL));
			player.sendSystemMessage(Component.translatable("message.projectmagus.collector.trusted").withColor(0xF0D8A0));
		}
		if (first || random.nextFloat() < 0.2F) {
			Realms.give(player, new ItemStack(MagusItems.WRENS_COIN));
		}
		if (!first && random.nextFloat() < 0.5F || first) {
			Realms.give(player, new ItemStack(MagusItems.ARMS.get(Arm.AZBERITHS_QUILL)));
		}
		Realms.give(player, WearItem.of(Suit.WAYFARER, random));
		Pages.award(player, Pages.From.LEDGER);
		flopfleee.projectmagus.magic.Mastery.earn(player, 190);
		player.sendSystemMessage(Component.translatable("message.projectmagus.collector.reward").withColor(0xFFE8B0));
	}

	@Override
	protected boolean holdsAnyone() {
		return act() != Act.GONE;
	}

	@Override
	protected Act ending() {
		return Act.GONE;
	}

	@Override
	public void scar(BlockPos pos, net.minecraft.world.level.block.state.BlockState before, net.minecraft.world.level.block.state.BlockState after) {
	}
}
