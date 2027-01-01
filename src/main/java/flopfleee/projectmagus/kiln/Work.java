package flopfleee.projectmagus.kiln;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.gear.Piece;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;

/**
 * Something hot, in somebody's tongs or on an anvil. It cools down by itself, so what is kept is how hot it was and when.
 *
 * @param piece what it is going to be, or null for a crucible of metal that could still be anything
 * @param metal lumps of it, when it is a crucible
 * @param score what the smelting and the pouring were worth, out of 45
 * @param struck how many blows it has had that counted
 * @param good how good they were, added up
 * @param level how many times it has been finished before
 * @param was how good it was the last time
 */
public record Work(Piece piece, float metal, float heat, long at, float score, int struck, float good, int level, float was) {
	public static final float ROOM = 20;
	/** Hot enough to run, and where it is at its best. */
	public static final float MELTS = 1350, RUNS = 1420, POUR_LOW = 1500, POUR_HIGH = 1600, BURNS = 1680;
	/** Soft enough to hit. */
	public static final float COLD = 620, SOFT = 700, TOO_HOT = 1100;
	/** Just off cherry red. */
	public static final float QUENCH_LOW = 760, QUENCH_HIGH = 860;

	public static final Codec<Work> CODEC = RecordCodecBuilder.create(i -> i.group(
			Piece.CODEC.optionalFieldOf("piece").forGetter(w -> java.util.Optional.ofNullable(w.piece)),
			Codec.FLOAT.optionalFieldOf("metal", 0F).forGetter(Work::metal),
			Codec.FLOAT.fieldOf("heat").forGetter(Work::heat),
			Codec.LONG.fieldOf("at").forGetter(Work::at),
			Codec.FLOAT.optionalFieldOf("score", 0F).forGetter(Work::score),
			Codec.INT.optionalFieldOf("struck", 0).forGetter(Work::struck),
			Codec.FLOAT.optionalFieldOf("good", 0F).forGetter(Work::good),
			Codec.INT.optionalFieldOf("level", 0).forGetter(Work::level),
			Codec.FLOAT.optionalFieldOf("was", 0F).forGetter(Work::was)
	).apply(i, (piece, metal, heat, at, score, struck, good, level, was) -> new Work(piece.orElse(null), metal, heat, at, score, struck, good, level, was)));
	public static final DataComponentType<Work> TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ProjectMagus.id("work"),
			DataComponentType.<Work>builder().persistent(CODEC).networkSynchronized(ByteBufCodecs.fromCodec(CODEC)).build());

	static void init() {
	}

	public static Work of(ItemStack stack) {
		return stack.get(TYPE);
	}

	public boolean molten() {
		return piece == null;
	}

	/** How hot it is by now. */
	public float heat(Level level) {
		float time = Math.max(0, level.getGameTime() - at);
		return ROOM + (heat - ROOM) * (float) Math.exp(-time * (molten() ? 0.0005F : 0.0011F));
	}

	public int blows() {
		return level == 0 ? piece.blows : 4 + level;
	}

	public boolean shaped() {
		return piece != null && struck >= blows();
	}

	private static final float[] TALL = {8, 3, 2, 6, 3};

	/** How far along it is, from a thick plate to whatever it was meant to be. */
	public float done() {
		return blows() == 0 ? 1 : Math.min(1, (float) struck / blows());
	}

	/** How tall it is going to be, and how tall it is by now, both in blocks. */
	public float stature() {
		return TALL[piece.ordinal()] / 16;
	}

	public float tall() {
		// No higher than the block that the anvil is in, or nobody could aim at it.
		return Mth.lerp(done() * done(), 3 / 16F, Math.min(stature(), 3.9F / 16));
	}

	public Work heated(Level level, float to) {
		return new Work(piece, metal, to, level.getGameTime(), score, struck, good, this.level, was);
	}

	public Work poured(Level level, float less) {
		return new Work(piece, metal - less, heat, at, score, struck, good, this.level, was);
	}

	public Work hit(float how) {
		return new Work(piece, metal, heat, at, score, struck + 1, good + how, level, was);
	}

	public Work spoilt(float by) {
		return new Work(piece, metal, heat, at, Math.max(0, score - by), struck, good, level, was);
	}

	/** What it is worth once it has gone in the water. @param quench from 0 to 1 */
	public float finished(float quench) {
		float hammered = struck == 0 ? 0 : good / struck;
		float now = level == 0 ? score + 40 * hammered + 15 * quench : (40 * hammered + 15 * quench) / 55 * 100;
		// Going back to the forge can only ever do it good.
		return Mth.clamp(level == 0 ? now : Math.max(was, (was + now) / 2), 0, 100);
	}

	/** From black to white. */
	public static int glow(float heat) {
		return heat < 480 ? 0 : heat < 740 ? 1 : heat < 960 ? 2 : heat < 1250 ? 3 : 4;
	}

	/** Puts it in the tongs, and makes them look like it. */
	public static void load(ItemStack tongs, Work work, Level level) {
		if (work == null) {
			tongs.remove(TYPE);
			tongs.remove(DataComponents.CUSTOM_MODEL_DATA);
			return;
		}
		tongs.set(TYPE, work);
		look(tongs, work, level);
	}

	static void look(ItemStack tongs, Work work, Level level) {
		float model = 1 + (work.piece == null ? 0 : 1 + work.piece.ordinal()) * 5 + glow(work.heat(level));
		CustomModelData now = tongs.get(DataComponents.CUSTOM_MODEL_DATA);
		if (now == null || now.floats().isEmpty() || now.floats().getFirst() != model) {
			tongs.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(model), List.of(), List.of(), List.of()));
		}
	}
}
