package flopfleee.projectmagus.item;

import java.util.Locale;
import net.minecraft.world.item.Rarity;

/** Something to hit people with that does more than hit them. What it does is in {@link ArmItem}. */
public enum Arm {
	/** Looks like a walking stick until it doesn't. Every third hit goes straight through them. */
	SWORDSTICK(6, -2.2F, Rarity.RARE),
	/** Three cards, out and back. */
	MARKED_DECK(3, -2, Rarity.RARE),
	/** Everybody it hits has been stamped. The third stamp goes off. */
	BAILIFFS_STAMP(9, -3.1F, Rarity.RARE),
	/** His. It writes a line, and the line hurts. */
	AZBERITHS_QUILL(8, -2.6F, Rarity.EPIC),
	/** Every cut is made twice, once now and once in a second. */
	MINUTE_HAND(6, -2.1F, Rarity.RARE),
	/** Slow. The longer since it last moved, the harder it lands. */
	HOUR_HAND(11, -3.3F, Rarity.EPIC),
	/** Off the biggest guard that there ever was. Hold it up, and then don't. */
	PALACE_MAUL(12, -3.4F, Rarity.EPIC);

	public static final Arm[] ALL = values();
	/** On top of what the material does, which is three. */
	public final int damage;
	public final float speed;
	public final Rarity rarity;

	Arm(int damage, float speed, Rarity rarity) {
		this.damage = damage - 1;
		this.speed = speed;
		this.rarity = rarity;
	}

	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static Arm of(net.minecraft.world.item.ItemStack stack) {
		return stack.getItem() instanceof ArmItem item ? item.arm : null;
	}
}
