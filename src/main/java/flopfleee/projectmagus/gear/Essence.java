package flopfleee.projectmagus.gear;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What a ring or an amulet has in it, which is always a bit of whatever you caught. */
public enum Essence implements StringRepresentable {
	/** Quick, and hard to knock over. */
	HART(0xE8D8B0, "hart_velvet", 0, 0, 0, 0.05F, 0.04F),
	HOUND(0xC86A5A, "hound_fang", 0.06F, 0, 0, 0, 0),
	MOTH(0xA8D8FF, "moth_silk", 0, 0, 14, 0, 0),
	MARE(0x9A7AE0, "mare_hair", 0, 0.05F, 0, 0, 0),
	/** There is only one of these, and nobody caught her. */
	KIND(0xFFD0F0, "dream_silk", 0.02F, 0.02F, 6, 0.02F, 0.02F);

	public static final Codec<Essence> CODEC = StringRepresentable.fromEnum(Essence::values);
	public final int colour;
	/** What it is when it isn't in anything yet. */
	public final String item;
	final float power, ward, mana, haste, poise;

	Essence(int colour, String item, float power, float ward, float mana, float haste, float poise) {
		this.colour = colour;
		this.item = item;
		this.power = power;
		this.ward = ward;
		this.mana = mana;
		this.haste = haste;
		this.poise = poise;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	@Override
	public String getSerializedName() {
		return id();
	}
}
