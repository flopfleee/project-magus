package flopfleee.projectmagus.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ProjectMagus;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;

/** How well a piece was made, out of a hundred, and how many times it has been back to the forge since. */
public record Made(Piece piece, int level, float quality) {
	public static final int MOST = 5;
	public static final Codec<Made> CODEC = RecordCodecBuilder.create(i -> i.group(
			Piece.CODEC.fieldOf("piece").forGetter(Made::piece),
			Codec.INT.optionalFieldOf("level", 0).forGetter(Made::level),
			Codec.FLOAT.optionalFieldOf("quality", 50F).forGetter(Made::quality)
	).apply(i, Made::new));
	public static final DataComponentType<Made> TYPE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, ProjectMagus.id("made"),
			DataComponentType.<Made>builder().persistent(CODEC).networkSynchronized(ByteBufCodecs.fromCodec(CODEC)).build());

	public enum Grade {
		ROUGH(0, 0.8F, 0xA89A8C), SOUND(50, 1, 0xE0E4EA), FINE(75, 1.15F, 0x7CC8FF), MASTERWORK(92, 1.3F, 0xFFB040);

		public final float from;
		public final float worth;
		public final int colour;

		Grade(float from, float worth, int colour) {
			this.from = from;
			this.worth = worth;
			this.colour = colour;
		}

		public static Grade of(float quality) {
			Grade best = ROUGH;
			for (Grade grade : values()) {
				if (quality >= grade.from) {
					best = grade;
				}
			}
			return best;
		}

		public Component title() {
			return Component.translatable("grade.projectmagus." + name().toLowerCase(java.util.Locale.ROOT)).withColor(colour);
		}
	}

	static void init() {
	}

	public static Made of(ItemStack stack) {
		return stack.get(TYPE);
	}

	public Grade grade() {
		return Grade.of(quality);
	}

	/** What everything it gives is multiplied by. */
	public float worth() {
		return grade().worth * (1 + 0.2F * level);
	}
}
