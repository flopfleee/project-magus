package flopfleee.projectmagus.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ProjectMagus;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;

/**
 * A ring or an amulet, off Vayle's loom.
 *
 * @param quality out of a hundred. Until the moon has been on it, only out of seventy
 * @param set whether the moon has been on it
 */
public record Charm(Essence essence, boolean amulet, int level, float quality, boolean set) {
	public static final Codec<Charm> CODEC = RecordCodecBuilder.create(i -> i.group(
			Essence.CODEC.fieldOf("essence").forGetter(Charm::essence),
			Codec.BOOL.optionalFieldOf("amulet", false).forGetter(Charm::amulet),
			Codec.INT.optionalFieldOf("level", 0).forGetter(Charm::level),
			Codec.FLOAT.optionalFieldOf("quality", 50F).forGetter(Charm::quality),
			Codec.BOOL.optionalFieldOf("set", true).forGetter(Charm::set)
	).apply(i, Charm::new));
	public static final DataComponentType<Charm> TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ProjectMagus.id("charm"),
			DataComponentType.<Charm>builder().persistent(CODEC).networkSynchronized(ByteBufCodecs.fromCodec(CODEC)).build());

	static void init() {
	}

	public static Charm of(ItemStack stack) {
		return stack.get(TYPE);
	}

	public Made.Grade grade() {
		return Made.Grade.of(quality);
	}

	/** An amulet gives half as much, because of the other thing that it does. */
	public float worth() {
		return grade().worth * (1 + 0.2F * level) * (amulet ? 0.5F : 1);
	}

	public Gear.Stats stats() {
		float w = worth();
		return new Gear.Stats(essence.power * w, essence.ward * w, essence.mana * w, essence.haste * w, essence.poise * w, 1);
	}
}
