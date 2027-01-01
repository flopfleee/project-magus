package flopfleee.projectmagus.gear;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EquipmentSlot;

/** The five things a mage wears, and what it takes to make one. */
public enum Piece implements StringRepresentable {
	HELMET(EquipmentSlot.HEAD, 5, 8, 0, 0.02F, 10, 0, 0),
	CHESTPLATE(EquipmentSlot.CHEST, 8, 12, 0.02F, 0.04F, 0, 0, 0),
	LEGGINGS(EquipmentSlot.LEGS, 7, 10, 0, 0.03F, 0, 0, 0.05F),
	BOOTS(EquipmentSlot.FEET, 4, 7, 0, 0, 0, 0.03F, 0.05F),
	/** Goes in the off hand, and does nothing for anybody who isn't a mage. */
	GAUNTLET(EquipmentSlot.OFFHAND, 3, 7, 0.05F, 0, 0, 0.02F, 0);

	public static final Piece[] ALL = values();
	public static final Codec<Piece> CODEC = StringRepresentable.fromEnum(Piece::values);

	public final EquipmentSlot slot;
	/** Lumps of metal. */
	public final int metal;
	/** Good blows with a hammer. */
	public final int blows;
	final float power;
	final float ward;
	final float mana;
	final float haste;
	final float poise;

	Piece(EquipmentSlot slot, int metal, int blows, float power, float ward, float mana, float haste, float poise) {
		this.slot = slot;
		this.metal = metal;
		this.blows = blows;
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

	public Component title() {
		return Component.translatable("piece.projectmagus." + id());
	}
}
