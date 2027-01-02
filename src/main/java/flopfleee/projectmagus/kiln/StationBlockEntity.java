package flopfleee.projectmagus.kiln;

import static flopfleee.projectmagus.kiln.StationBlock.Kind;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Made;
import flopfleee.projectmagus.gear.Piece;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** What is going on at one of the {@link StationBlock stations}, which is kept here so that everybody standing round can see it. */
public class StationBlockEntity extends BlockEntity {
	public static final int FULL = 16;
	/** How far apart two pumps of the bellows should be. */
	public static final int BREATH_LOW = 13, BREATH_HIGH = 27;
	/** How full a mould should be, out of a hundred. */
	public static final float BRIM_LOW = 92, BRIM_HIGH = 102, SPILLS = 112, SHORT = 84;
	/** How high the top of the anvil is. */
	public static final float FACE = 12 / 16F;
	private static final int SETS = 90;
	private static final int BURN = 20 * 75;

	// The crucible.
	public float metal;
	public float heat = Work.ROOM;
	public float melted;
	public int fuel;
	private float burnt;
	/** How far over it is, and when somebody last had hold of the wheel. */
	public float tilt;
	public float tiltBefore;
	public long turned = -100;
	private java.util.UUID turner;
	// The bellows.
	public long pumped = -100;
	// The mould.
	public Piece piece = Piece.HELMET;
	public boolean packed;
	public float fill;
	public float poured;
	public int setting;
	private int since;
	private float score;
	private java.util.UUID pourer;
	private long touched = -100;
	// The anvil.
	public Work work;
	public float spotX;
	public float spotZ;
	public float last = -1;
	public long struckAt = -100;

	private boolean changed;
	public int age;

	public StationBlockEntity(BlockPos pos, BlockState state) {
		super(MagusBlocks.STATION_ENTITY, pos, state);
	}

	public Kind kind() {
		return ((StationBlock) getBlockState().getBlock()).kind;
	}

	private Vec3 top() {
		return Vec3.atBottomCenterOf(getBlockPos()).add(0, 1, 0);
	}

	private void changed() {
		changed = true;
		setChanged();
	}

	private void sound(SoundEvent sound, float volume, float pitch) {
		if (level instanceof ServerLevel server) {
			MagusSounds.play(server, top(), sound, volume, pitch);
		}
	}

	private void show(int what, Vec3 more) {
		if (level instanceof ServerLevel server) {
			MagusNetworking.effect(server, FxKind.KILN, null, top(), more, what);
		}
	}

	private static InteractionResult say(Player player, String hint, Object... with) {
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.forge." + hint, with).withStyle(ChatFormatting.GOLD));
		return InteractionResult.SUCCESS;
	}

	public boolean ready() {
		return setting >= SETS;
	}

	public float set() {
		return Math.min(1, (float) setting / SETS);
	}

	// ------------------------------------------------------------------ as time goes by

	void tick() {
		age++;
		if (level.isClientSide()) {
			if (kind() == Kind.CRUCIBLE) {
				warm(); // so that it doesn't go up in steps
				tip();
			}
			return;
		}
		switch (kind()) {
			case CRUCIBLE -> {
				boolean idle = fuel <= 0 && heat < 25 && metal == 0;
				warm();
				tip();
				if (tilt > LIP) {
					run();
				}
				if (heat > Work.BURNS) {
					burnt = Math.min(1, burnt + 0.008F);
					if (age % 8 == 0) {
						show(2, new Vec3(1, 0, 0));
					}
				}
				if (!idle && age % 10 == 0) {
					changed();
				}
			}
			case MOULD -> {
				if (fill > 0 && setting == 0 && ++since > 14) {
					settle();
				} else if (setting > 0 && setting < SETS) {
					setting++;
					if (setting % 10 == 0 || ready()) {
						changed();
					}
				}
			}
			default -> {
			}
		}
		if (changed) {
			changed = false;
			level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
		}
	}

	/** How far over it has to be before anything comes out. */
	public static final float LIP = 0.35F;

	/** It goes over as long as somebody is turning the wheel, and comes back by itself. */
	private void tip() {
		tiltBefore = tilt;
		tilt = Mth.clamp(tilt + (level.getGameTime() - turned <= 5 ? 0.03F : -0.16F), 0, 1);
	}

	/** Whether what is in it can go anywhere. */
	public boolean pouring() {
		StationBlockEntity mould = near(Kind.MOULD);
		return tilt > LIP && metal > 0.02F && melted >= 1 && mould != null && mould.packed && mould.setting == 0 && mould.fill < SPILLS;
	}

	/** Over the lip, and into the mould. */
	private void run() {
		StationBlockEntity mould = near(Kind.MOULD);
		if (!pouring() || heat < Work.RUNS - 60) {
			return;
		}
		float flow = 0.25F + 0.95F * (tilt - LIP) / (1 - LIP);
		float used = Math.min(metal, flow * mould.piece.metal / 100);
		flow = used * 100 / mould.piece.metal;
		if (mould.fill == 0) {
			float off = heat < Work.POUR_LOW ? Work.POUR_LOW - heat : Math.max(0, heat - Work.POUR_HIGH);
			mould.score = 20 * Math.max(0, 1 - off / 180) * (1 - burnt);
		}
		metal -= used;
		mould.poured = (mould.poured * mould.fill + heat * flow) / (mould.fill + flow);
		mould.fill += flow;
		mould.since = 0;
		mould.pourer = turner;
		if (mould.fill >= SPILLS) {
			turned = -100;
			mould.show(4, new Vec3(1, 0, 0));
			mould.sound(MagusSounds.FORGE_QUENCH, 0.8F, 1.6F);
		}
		if (age % 8 == 0) {
			mould.sound(MagusSounds.FORGE_POUR, 1.3F, 0.85F + mould.fill * 0.003F);
			mould.show(4, Vec3.ZERO);
		}
		mould.changed();
		changed();
	}

	/** The one of those that goes with this. */
	public StationBlockEntity near(Kind kind) {
		Direction way = getBlockState().getValue(StationBlock.FACING);
		if (mates == null) {
			mates = new java.util.EnumMap<>(Kind.class);
		}
		StationBlockEntity known = mates.get(kind);
		if (known != null && !known.isRemoved() && level.getBlockEntity(known.getBlockPos()) == known) {
			return known;
		}
		StationBlockEntity best = null;
		for (BlockPos at : BlockPos.betweenClosed(getBlockPos().offset(-12, -2, -12), getBlockPos().offset(12, 2, 12))) {
			if (level.getBlockEntity(at) instanceof StationBlockEntity station && station.kind() == kind && station.getBlockState().getValue(StationBlock.FACING) == way
					&& (best == null || at.distSqr(getBlockPos()) < best.getBlockPos().distSqr(getBlockPos()))) {
				best = station;
			}
		}
		if (best != null) {
			mates.put(kind, best);
		}
		return best;
	}

	private java.util.EnumMap<Kind, StationBlockEntity> mates;

	private void warm() {
		if (fuel > 0) {
			fuel--;
			heat += (1180 - heat) * (heat < 1180 ? 0.004F : 0.0015F);
		} else {
			heat += (Work.ROOM - heat) * 0.0016F;
		}
		if (metal > 0) {
			melted = Mth.clamp(melted + (heat > Work.MELTS ? 0.012F : -0.006F), 0, 1);
		}
	}

	// ------------------------------------------------------------------ being used

	InteractionResult use(Player player, ItemStack stack, Vec3 at) {
		Work carried = stack.is(MagusItems.TONGS) ? Work.of(stack) : null;
		if (level.isClientSide()) {
			// Only these go on for as long as the button is down.
			if (carried != null && kind() == Kind.HEARTH) {
				player.startUsingItem(InteractionHand.MAIN_HAND);
				return InteractionResult.CONSUME;
			}
			return InteractionResult.SUCCESS;
		}
		return switch (kind()) {
			case CRUCIBLE -> crucible(player, stack, carried);
			case WHEEL -> wheel(player);
			case BELLOWS -> bellows(player);
			case MOULD -> mould(player, stack, carried);
			case HEARTH -> hearth(player, stack, carried);
			case ANVIL -> anvil(player, stack, carried, at);
			case TROUGH -> trough(player, stack, carried);
			case RACK -> rack(player);
			case DOOR -> {
				Kiln.leave((ServerPlayer) player);
				yield InteractionResult.SUCCESS;
			}
		};
	}

	private InteractionResult rack(Player player) {
		boolean any = false;
		for (var item : new net.minecraft.world.item.Item[]{MagusItems.TONGS, MagusItems.SMITHS_HAMMER}) {
			if (player.getInventory().countItem(item) == 0) {
				player.getInventory().placeItemBackInInventory(new ItemStack(item), net.minecraft.util.Prediction.SERVER_ONLY);
				any = true;
			}
		}
		sound(MagusSounds.FORGE_TAKE, 1, 1);
		return say(player, any ? "rack" : "rack.have");
	}

	private InteractionResult crucible(Player player, ItemStack stack, Work carried) {
		if (stack.is(MagusItems.RAW_KILNSTEEL)) {
			if (metal >= FULL) {
				return say(player, "full");
			}
			int room = player.isShiftKeyDown() ? 1 : Math.min(stack.getCount(), FULL - (int) metal);
			stack.consume(room, player);
			melted = metal == 0 ? 0 : melted * metal / (metal + room);
			metal += room;
			heat = Math.max(Work.ROOM, heat - 12 * room);
			sound(MagusSounds.FORGE_TAKE, 1, 0.8F);
			changed();
			return say(player, "metal", (int) metal, FULL);
		}
		if (stack.is(MagusItems.EVEREMBER)) {
			if (fuel > BURN / 2) {
				return say(player, "lit");
			}
			stack.consume(1, player);
			fuel = BURN;
			sound(MagusSounds.FORGE_LIGHT, 1.4F, 1);
			show(2, Vec3.ZERO);
			changed();
			return say(player, "pump");
		}
		return say(player, metal <= 0 ? "empty" : fuel <= 0 ? "unlit" : melted < 1 ? "pump" : "turn");
	}

	/** Goes on for as long as they keep hold of it. */
	private InteractionResult wheel(Player player) {
		StationBlockEntity pot = near(Kind.CRUCIBLE);
		StationBlockEntity mould = near(Kind.MOULD);
		if (pot == null || mould == null) {
			return InteractionResult.PASS;
		}
		if (pot.metal <= 0) {
			return say(player, "empty");
		}
		if (pot.melted < 1) {
			return say(player, pot.heat < Work.MELTS ? "cold" : "melting");
		}
		if (pot.heat < Work.RUNS - 60) {
			return say(player, "thick");
		}
		if (mould.setting > 0) {
			return say(player, "setting");
		}
		if (!mould.packed) {
			return say(player, "sand");
		}
		if (mould.fill == 0 && pot.metal < mould.piece.metal - 0.01F) {
			return say(player, "short", mould.piece.metal);
		}
		if (mould.fill >= SPILLS) {
			return InteractionResult.SUCCESS;
		}
		if (level.getGameTime() - pot.turned > 10) {
			sound(MagusSounds.FORGE_TAKE, 1.3F, 0.6F);
		}
		pot.turned = level.getGameTime();
		pot.turner = player.getUUID();
		pot.changed();
		return InteractionResult.SUCCESS;
	}

	private InteractionResult bellows(Player player) {
		long now = level.getGameTime();
		long gap = now - pumped;
		if (gap < 5) {
			return InteractionResult.SUCCESS;
		}
		StationBlockEntity crucible = near(Kind.CRUCIBLE);
		pumped = now;
		boolean steady = gap >= BREATH_LOW && gap <= BREATH_HIGH;
		sound(MagusSounds.FORGE_BELLOWS, 1.3F, steady ? 1 : 1.25F);
		MagusNetworking.animate(player, "pump");
		changed();
		if (crucible == null || crucible.fuel <= 0) {
			return say(player, "unlit");
		}
		crucible.heat = Math.min(1900, crucible.heat + (steady ? 56 : gap < BREATH_LOW ? 12 : 38));
		crucible.changed();
		crucible.show(2, new Vec3(steady ? 2 : 0, 0, 0));
		if (gap < BREATH_LOW) {
			return say(player, "breathe");
		}
		return InteractionResult.SUCCESS;
	}

	private InteractionResult mould(Player player, ItemStack stack, Work carried) {
		// Holding the button down counts as one press, or it would go round and round.
		boolean holding = level.getGameTime() - touched <= 5;
		touched = level.getGameTime();
		if (holding) {
			return InteractionResult.SUCCESS;
		}
		if (ready()) {
			if (!stack.is(MagusItems.TONGS) || carried != null) {
				return say(player, "break");
			}
			Work.load(stack, new Work(piece, 985, level.getGameTime(), score, 0, 0, 0, 0), level);
			clear();
			sound(MagusSounds.FORGE_BREAK, 1.3F, 1);
			show(3, Vec3.ZERO);
			return say(player, "anvil");
		}
		if (setting > 0) {
			return say(player, "setting");
		}
		if (stack.is(MagusItems.CASTING_SAND) && !packed) {
			stack.consume(1, player);
			packed = true;
			sound(MagusSounds.FORGE_SAND, 1.2F, 1);
			changed();
			return say(player, "pour", piece.title(), piece.metal);
		}
		if (fill == 0) {
			// Changing your mind costs nothing until there is metal in it.
			piece = Piece.ALL[(piece.ordinal() + (player.isShiftKeyDown() ? Piece.ALL.length - 1 : 1)) % Piece.ALL.length];
			sound(MagusSounds.FORGE_TAKE, 0.7F, 1.4F);
			changed();
			return say(player, packed ? "pour" : "pattern", piece.title(), piece.metal);
		}
		return say(player, "pour", piece.title(), piece.metal);
	}

	private void clear() {
		packed = false;
		fill = 0;
		poured = 0;
		setting = 0;
		since = 0;
		score = 0;
		pourer = null;
		changed();
	}

	/** While somebody is holding their tongs in it. @return whether that is doing anything */
	boolean held(ServerPlayer player, ItemStack tongs, Work carried, int ticks) {
		if (kind() != Kind.HEARTH) {
			return false;
		}
		float now = carried.heat(level) + (carried.heat(level) < 700 ? 9 : 6);
		Work next = carried.heated(level, Math.min(1300, now));
		if (now > Work.TOO_HOT) {
			next = next.spoilt(0.3F);
			if (ticks % 6 == 0) {
				show(2, new Vec3(1, 0, 0));
				say(player, "burning");
			}
		}
		if (ticks % 2 == 0) {
			Work.load(tongs, next, level);
		}
		if (ticks % 14 == 1) {
			sound(MagusSounds.FORGE_HEARTH, 0.9F, 1);
		}
		return true;
	}

	/** Nobody has poured anything for a moment, so that is what it is going to be. */
	private void settle() {
		Player player = pourer == null ? null : level.getPlayerByUUID(pourer);
		StationBlockEntity pot = near(Kind.CRUCIBLE);
		if (pot != null) {
			// Whatever stuck to the sides isn't worth having.
			pot.metal = Math.round(pot.metal);
			if (pot.metal <= 0) {
				pot.metal = 0;
				pot.melted = 0;
				pot.burnt = 0;
			}
			pot.changed();
		}
		if (fill < SHORT) {
			if (player != null) {
				Kiln.giveMetal(player, piece.metal - 1);
				say(player, "miscast");
			}
			sound(MagusSounds.FORGE_BREAK, 1.2F, 0.7F);
			show(3, Vec3.ZERO);
			clear();
			return;
		}
		float off = fill < BRIM_LOW ? (BRIM_LOW - fill) / 12 : Math.max(0, (fill - BRIM_HIGH) / 12);
		float hot = Mth.clamp((poured - Work.RUNS + 40) / 90, 0, 1);
		score += 25 * (0.7F * Mth.clamp(1 - off, 0, 1) + 0.3F * hot);
		setting = 1;
		if (player != null) {
			say(player, off <= 0 ? "poured.well" : fill < BRIM_LOW ? "poured.short" : "poured.over");
		}
		changed();
	}

	private InteractionResult hearth(Player player, ItemStack stack, Work carried) {
		if (carried != null) {
			player.startUsingItem(InteractionHand.MAIN_HAND);
			return InteractionResult.CONSUME;
		}
		Made made = Made.of(stack);
		if (made == null) {
			return say(player, "hearth");
		}
		if (stack.getItem() instanceof flopfleee.projectmagus.gear.WearItem) {
			return say(player, "found");
		}
		if (stack.is(MagusItems.FIRST_HAND)) {
			return say(player, "firsthand");
		}
		if (made.level() > Made.MOST) {
			return say(player, "most");
		}
		// The last one takes more than metal.
		boolean heart = made.level() == Made.MOST;
		if (heart && !player.hasInfiniteMaterials() && player.getInventory().countItem(MagusItems.FIRST_HEART) < 1) {
			return say(player, "heart");
		}
		int cost = made.level() + 1;
		var bag = player.getInventory();
		if (!player.hasInfiniteMaterials() && (bag.countItem(MagusItems.RAW_KILNSTEEL) < cost * 2 || bag.countItem(MagusItems.EVEREMBER) < cost)) {
			return say(player, "upgrade", cost * 2, cost);
		}
		ItemStack tongs = ItemStack.EMPTY;
		for (int i = 0; i < bag.getContainerSize(); i++) {
			if (bag.getItem(i).is(MagusItems.TONGS) && Work.of(bag.getItem(i)) == null) {
				tongs = bag.getItem(i);
			}
		}
		if (tongs.isEmpty()) {
			return say(player, "needtongs");
		}
		if (!player.hasInfiniteMaterials()) {
			bag.clearOrCountMatchingItems(s -> s.is(MagusItems.RAW_KILNSTEEL), false, cost * 2, player.inventoryMenu.getCraftSlots());
			bag.clearOrCountMatchingItems(s -> s.is(MagusItems.EVEREMBER), false, cost, player.inventoryMenu.getCraftSlots());
			if (heart) {
				bag.clearOrCountMatchingItems(s -> s.is(MagusItems.FIRST_HEART), false, 1, player.inventoryMenu.getCraftSlots());
			}
		}
		Work.load(tongs, new Work(made.piece(), 300, level.getGameTime(), 0, 0, 0, made.level() + 1, made.quality()), level);
		stack.shrink(1);
		sound(MagusSounds.FORGE_LIGHT, 1.2F, 1);
		show(2, Vec3.ZERO);
		return say(player, "upgrading", made.level() + 1);
	}

	private void spot() {
		float a = level.getRandom().nextFloat() * Mth.TWO_PI;
		float r = 0.04F + 0.19F * level.getRandom().nextFloat();
		spotX = Mth.cos(a) * r * 1.15F;
		spotZ = Mth.sin(a) * r * 0.85F;
	}

	private InteractionResult anvil(Player player, ItemStack stack, Work carried, Vec3 at) {
		if (stack.is(MagusItems.TONGS)) {
			if (carried != null && work == null) {
				work = carried;
				Work.load(stack, null, level);
				spot();
				last = -1;
				sound(MagusSounds.FORGE_TAKE, 1.2F, 0.9F);
				changed();
				return say(player, work.shaped() ? "quench" : "hammer", work.blows() - work.struck());
			}
			if (carried == null && work != null) {
				Work.load(stack, work, level);
				work = null;
				changed();
				return say(player, Work.of(stack).shaped() ? "quench" : Work.of(stack).heat(level) < Work.SOFT ? "reheat" : "anvil");
			}
			return say(player, work == null ? "anvil.empty" : "anvil.taken");
		}
		if (work == null) {
			return say(player, "anvil.empty");
		}
		if (!stack.is(MagusItems.SMITHS_HAMMER)) {
			return say(player, "needhammer");
		}
		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.SUCCESS;
		}
		if (work.shaped()) {
			return say(player, "quench");
		}
		player.getCooldowns().addCooldown(stack, 9);
		MagusNetworking.animate(player, "hammer_fall");
		struckAt = level.getGameTime();
		float now = work.heat(level);
		if (now < Work.COLD) {
			last = 0;
			work = work.spoilt(1.5F);
			sound(MagusSounds.FORGE_CLANG, 1.4F, 1.7F);
			show(5, new Vec3(0, 0, 0));
			changed();
			return say(player, "reheat");
		}
		// Where they are really looking, on top of the work and not at the side of whatever is under it.
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1);
		double reach = look.y > -0.05 ? 0 : (eye.y - getBlockPos().getY() - FACE - work.tall()) / -look.y;
		if (reach > 0 && reach < 6) {
			at = eye.add(look.scale(reach));
		}
		double dx = at.x - (getBlockPos().getX() + 0.5) - spotX;
		double dz = at.z - (getBlockPos().getZ() + 0.5) - spotZ;
		float how = Mth.clamp(1.1F - (float) Math.sqrt(dx * dx + dz * dz) / 0.3F, 0, 1);
		if (now < Work.SOFT) {
			how *= 0.7F;
		}
		last = how;
		show(5, new Vec3(spotX, how, spotZ));
		sound(MagusSounds.FORGE_CLANG, 1.6F, how > 0.8F ? 1.12F : how > 0.35F ? 1 : 0.8F);
		if (how <= 0.05F) {
			changed();
			return say(player, "missed");
		}
		work = work.hit(how);
		spot();
		changed();
		if (work.shaped()) {
			sound(MagusSounds.VOW_BELL, 1, 0.9F);
			return say(player, "shaped");
		}
		return say(player, how > 0.8F ? "blow.perfect" : how > 0.4F ? "blow.good" : "blow.poor", work.blows() - work.struck());
	}

	private InteractionResult trough(Player player, ItemStack stack, Work carried) {
		if (carried == null) {
			return say(player, "trough");
		}
		if (!carried.shaped()) {
			return say(player, "unshaped", carried.blows() - carried.struck());
		}
		float now = carried.heat(level);
		if (now < 400) {
			return say(player, "reheat");
		}
		float off = now < Work.QUENCH_LOW ? Work.QUENCH_LOW - now : Math.max(0, now - Work.QUENCH_HIGH);
		float quality = carried.finished(Mth.clamp(1 - off / 220, 0, 1));
		Made made = new Made(carried.piece(), carried.level(), quality);
		ItemStack done = new ItemStack(MagusItems.KILNSTEEL.get(carried.piece()));
		done.set(Made.TYPE, made);
		Component name = done.getDisplayName();
		Work.load(stack, null, level);
		player.getInventory().placeItemBackInInventory(done, net.minecraft.util.Prediction.SERVER_ONLY);
		sound(MagusSounds.FORGE_QUENCH, 2, 1);
		show(6, new Vec3(made.grade().ordinal(), 0, 0));
		player.sendSystemMessage(Component.translatable(off <= 0 ? "message.projectmagus.forge.done" : now > Work.QUENCH_HIGH ? "message.projectmagus.forge.done.hot" : "message.projectmagus.forge.done.cold", name, Math.round(quality)));
		if (player instanceof ServerPlayer smith && made.grade() == Made.Grade.MASTERWORK) {
			sound(MagusSounds.VOW_SWORN, 1.4F, 1.1F);
			for (ServerPlayer other : smith.level().players()) {
				if (other != smith) {
					other.sendSystemMessage(Component.translatable("message.projectmagus.forge.masterwork", smith.getDisplayName(), name));
				}
			}
		}
		return InteractionResult.SUCCESS;
	}

	// ------------------------------------------------------------------ keeping it

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		metal = in.getFloatOr("metal", 0);
		heat = in.getFloatOr("heat", Work.ROOM);
		melted = in.getFloatOr("melted", 0);
		fuel = in.getIntOr("fuel", 0);
		burnt = in.getFloatOr("burnt", 0);
		tilt = in.getFloatOr("tilt", 0);
		turned = in.getLongOr("turned", -100);
		pumped = in.getLongOr("pumped", -100);
		piece = Piece.ALL[Mth.clamp(in.getIntOr("piece", 0), 0, Piece.ALL.length - 1)];
		packed = in.getBooleanOr("packed", false);
		fill = in.getFloatOr("fill", 0);
		poured = in.getFloatOr("poured", 0);
		setting = in.getIntOr("setting", 0);
		score = in.getFloatOr("score", 0);
		work = in.read("work", Work.CODEC).orElse(null);
		spotX = in.getFloatOr("spot_x", 0);
		spotZ = in.getFloatOr("spot_z", 0);
		last = in.getFloatOr("last", -1);
		struckAt = in.getLongOr("struck", -100);
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		switch (kind()) {
			case CRUCIBLE -> {
				out.putFloat("metal", metal);
				out.putFloat("heat", heat);
				out.putFloat("melted", melted);
				out.putInt("fuel", fuel);
				out.putFloat("burnt", burnt);
				out.putFloat("tilt", tilt);
				out.putLong("turned", turned);
			}
			case BELLOWS -> out.putLong("pumped", pumped);
			case MOULD -> {
				out.putInt("piece", piece.ordinal());
				out.putBoolean("packed", packed);
				out.putFloat("fill", fill);
				out.putFloat("poured", poured);
				out.putInt("setting", setting);
				out.putFloat("score", score);
			}
			case ANVIL -> {
				out.storeNullable("work", Work.CODEC, work);
				out.putFloat("spot_x", spotX);
				out.putFloat("spot_z", spotZ);
				out.putFloat("last", last);
				out.putLong("struck", struckAt);
			}
			default -> {
			}
		}
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveWithoutMetadata(registries);
	}
}
