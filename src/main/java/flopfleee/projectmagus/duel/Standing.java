package flopfleee.projectmagus.duel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.ProjectMagus;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.Entity;

/** What everybody can see of somebody's place on the {@link Ladder}. Not saved with them: the ladder is, with the world. */
public record Standing(int rating, int place) {
	private static final Codec<Standing> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("rating").forGetter(Standing::rating),
			Codec.INT.fieldOf("place").forGetter(Standing::place)).apply(i, Standing::new));

	private static final AttachmentType<Standing> TYPE = AttachmentRegistry.<Standing>builder()
			.copyOnDeath()
			.syncWith(ByteBufCodecs.fromCodecWithRegistries(CODEC), AttachmentSyncPredicate.all())
			.buildAndRegister(ProjectMagus.id("standing"));

	static void init() {
	}

	/** Null for anybody who has never fought a ranked match here. */
	public static Standing of(Entity entity) {
		return entity == null ? null : entity.getAttached(TYPE);
	}

	public static void set(Entity entity, Standing standing) {
		if (standing == null) {
			entity.removeAttached(TYPE);
		} else if (!standing.equals(of(entity))) {
			entity.setAttached(TYPE, standing);
		}
	}

	public Rank rank() {
		return Rank.at(rating);
	}
}
