package flopfleee.projectmagus.gloam;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.gear.Charm;
import flopfleee.projectmagus.gear.Essence;
import flopfleee.projectmagus.gear.Made;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import flopfleee.projectmagus.ritual.MagusBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * What is on the loom, or in the basin. Weaving is all in the timing: a light goes back and forth along the thread, and the
 * shuttle wants to go through when it is over the mark. Then the moon does the rest, so long as somebody takes it out in time.
 */
public class LoomEntity extends BlockEntity {
	public static final int FLAX = 6, PASSES = 8;
	/** How bright it should be when it comes out, out of a hundred. */
	public static final float BRIGHT_LOW = 86, BRIGHT_HIGH = 100, SPOILT = 125;
	/** How long that takes. */
	private static final float SOAK = 20 * 6;

	// The loom.
	public boolean strung;
	public Essence essence;
	public boolean amulet;
	public int level_;
	private float was;
	public int passes;
	private float score;
	public float mark = 0.5F;
	public long since;
	public float last = -1;
	public long thrown = -100;
	// The basin.
	public Charm soaking;
	public long sunk;

	public LoomEntity(BlockPos pos, BlockState state) {
		super(MagusBlocks.LOOM_ENTITY, pos, state);
	}

	public boolean loom() {
		return ((GloamStation) getBlockState().getBlock()).loom;
	}

	/** How far along the thread the light is, from 0 to 1. It gets quicker. */
	public float light(float partial) {
		float round = 46 - 2.4F * passes;
		float t = (level.getGameTime() - since + partial) / round % 2;
		return t < 1 ? t : 2 - t;
	}

	public float bright(float partial) {
		return (level.getGameTime() - sunk + partial) / SOAK * 100;
	}

	private void changed() {
		setChanged();
		if (level instanceof ServerLevel server) {
			server.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
		}
	}

	private void sound(SoundEvent sound, float volume, float pitch) {
		if (level instanceof ServerLevel server) {
			MagusSounds.play(server, Vec3.atCenterOf(getBlockPos()), sound, volume, pitch);
		}
	}

	private void show(int what, Vec3 more) {
		if (level instanceof ServerLevel server) {
			MagusNetworking.effect(server, FxKind.GLOAM, null, Vec3.atBottomCenterOf(getBlockPos()).add(0, loom() ? 1.2 : 0.7, 0), more, what);
		}
	}

	private static InteractionResult say(Player player, String hint, Object... with) {
		player.sendOverlayMessage(Component.translatable("hint.projectmagus.loom." + hint, with).withColor(0xC8C0FF));
		return InteractionResult.SUCCESS;
	}

	private static int count(Player player, net.minecraft.world.item.Item item) {
		return player.getInventory().countItem(item);
	}

	private static void take(Player player, net.minecraft.world.item.Item item, int count) {
		if (!player.hasInfiniteMaterials()) {
			player.getInventory().clearOrCountMatchingItems(s -> s.is(item), false, count, player.inventoryMenu.getCraftSlots());
		}
	}

	InteractionResult use(Player player, ItemStack held) {
		if (!(player instanceof ServerPlayer)) {
			return InteractionResult.SUCCESS;
		}
		return loom() ? weave(player, held) : soak(player, held);
	}

	private InteractionResult weave(Player player, ItemStack held) {
		if (!strung) {
			if (!held.is(MagusItems.MOONFLAX) || held.getCount() < FLAX && !player.hasInfiniteMaterials()) {
				return say(player, "string", FLAX);
			}
			held.consume(FLAX, player);
			strung = true;
			sound(MagusSounds.LOOM_STRING, 1.2F, 1);
			changed();
			return say(player, amulet ? "amulet" : "ring");
		}
		if (essence == null) {
			Charm old = Charm.of(held);
			if (old != null && old.set()) {
				return again(player, held, old);
			}
			for (Essence each : Essence.values()) {
				if (each != Essence.KIND && held.is(MagusItems.ESSENCES.get(each))) {
					held.consume(1, player);
					essence = each;
					level_ = 0;
					was = 0;
					return start(player);
				}
			}
			if (held.isEmpty()) {
				amulet = !amulet;
				sound(MagusSounds.LOOM_SHUTTLE, 0.7F, 1.5F);
				changed();
				return say(player, amulet ? "amulet" : "ring");
			}
			return say(player, "essence");
		}
		if (level.getGameTime() - thrown < 7) {
			return InteractionResult.SUCCESS;
		}
		float how = Mth.clamp(1.12F - Math.abs(light(0) - mark) / 0.2F, 0, 1);
		last = how;
		thrown = level.getGameTime();
		score += how;
		passes++;
		sound(MagusSounds.LOOM_SHUTTLE, 1.2F, how > 0.8F ? 1.25F : how > 0.3F ? 1 : 0.75F);
		show(how > 0.8F ? 1 : 2, new Vec3((mark - 0.5) * 2.2, how, essence.colour));
		if (passes >= PASSES) {
			float quality = score / PASSES * 70;
			if (level_ > 0) {
				quality = Math.max(quality, Math.min(70, was * 0.7F)); // it never comes out worse than it went in
			}
			ItemStack done = new ItemStack(MagusItems.CHARMS.get(essence)[amulet ? 1 : 0]);
			done.set(Charm.TYPE, new Charm(essence, amulet, level_, quality, false));
			player.getInventory().placeItemBackInInventory(done, net.minecraft.util.Prediction.SERVER_ONLY);
			strung = false;
			essence = null;
			passes = 0;
			score = 0;
			last = -1;
			sound(MagusSounds.VOW_BELL, 1, 1.3F);
			changed();
			return say(player, "off");
		}
		next();
		changed();
		return say(player, how > 0.8F ? "perfect" : how > 0.3F ? "good" : "poor", PASSES - passes);
	}

	private InteractionResult start(Player player) {
		passes = 0;
		score = 0;
		next();
		since = level.getGameTime();
		sound(MagusSounds.LOOM_STRING, 1.2F, 1.3F);
		changed();
		return say(player, "start");
	}

	private void next() {
		float old = mark;
		do {
			mark = 0.14F + 0.72F * level.getRandom().nextFloat();
		} while (Math.abs(mark - old) < 0.16F);
	}

	/** One that has been worn, going back on to be made better. */
	private InteractionResult again(Player player, ItemStack held, Charm old) {
		if (old.essence() == Essence.KIND) {
			return say(player, "kind");
		}
		if (old.level() > Made.MOST) {
			return say(player, "most");
		}
		boolean dream = old.level() == Made.MOST;
		var more = MagusItems.ESSENCES.get(old.essence());
		int cost = old.level() + 1;
		if (!player.hasInfiniteMaterials() && (count(player, more) < cost || dream && count(player, MagusItems.ESSENCES.get(Essence.KIND)) < 1)) {
			return dream && count(player, more) >= cost ? say(player, "dream") : say(player, "upgrade", cost, new ItemStack(more).getHoverName());
		}
		held.shrink(1);
		take(player, more, cost);
		if (dream) {
			take(player, MagusItems.ESSENCES.get(Essence.KIND), 1);
		}
		essence = old.essence();
		amulet = old.amulet();
		level_ = old.level() + 1;
		was = old.quality();
		return start(player);
	}

	private InteractionResult soak(Player player, ItemStack held) {
		if (soaking == null) {
			Charm charm = Charm.of(held);
			if (charm == null || charm.set()) {
				return say(player, "basin");
			}
			soaking = charm;
			sunk = level.getGameTime();
			held.shrink(1);
			sound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.8F);
			changed();
			return say(player, "soak");
		}
		float bright = bright(0);
		float how = bright < BRIGHT_LOW ? Mth.clamp(bright / BRIGHT_LOW, 0, 1) * 0.8F : bright <= BRIGHT_HIGH ? 1 : Mth.clamp(1 - (bright - BRIGHT_HIGH) / (SPOILT - BRIGHT_HIGH), 0, 0.8F);
		Charm done = new Charm(soaking.essence(), soaking.amulet(), soaking.level(), Math.min(100, soaking.quality() + 30 * how), true);
		ItemStack stack = new ItemStack(MagusItems.CHARMS.get(done.essence())[done.amulet() ? 1 : 0]);
		stack.set(Charm.TYPE, done);
		player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
		soaking = null;
		show(3, new Vec3(done.grade().ordinal(), 0, done.essence().colour));
		sound(MagusSounds.VOW_SWORN, 1.2F, 1.2F);
		changed();
		return say(player, how == 1 ? "done" : bright < BRIGHT_LOW ? "early" : "late", done.grade().title());
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putBoolean("strung", strung);
		out.putString("essence", essence == null ? "" : essence.id());
		out.putBoolean("amulet", amulet);
		out.putInt("level", level_);
		out.putFloat("was", was);
		out.putInt("passes", passes);
		out.putFloat("score", score);
		out.putFloat("mark", mark);
		out.putLong("since", since);
		out.putFloat("last", last);
		out.putLong("thrown", thrown);
		out.storeNullable("soaking", Charm.CODEC, soaking);
		out.putLong("sunk", sunk);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		strung = in.getBooleanOr("strung", false);
		String name = in.getStringOr("essence", "");
		essence = name.isEmpty() ? null : Essence.valueOf(name.toUpperCase(java.util.Locale.ROOT));
		amulet = in.getBooleanOr("amulet", false);
		level_ = in.getIntOr("level", 0);
		was = in.getFloatOr("was", 0);
		passes = in.getIntOr("passes", 0);
		score = in.getFloatOr("score", 0);
		mark = in.getFloatOr("mark", 0.5F);
		since = in.getLongOr("since", 0);
		last = in.getFloatOr("last", -1);
		thrown = in.getLongOr("thrown", -100);
		soaking = in.read("soaking", Charm.CODEC).orElse(null);
		sunk = in.getLongOr("sunk", 0);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		return saveCustomOnly(registries);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
