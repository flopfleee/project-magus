package flopfleee.projectmagus.gloam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.gear.Essence;
import flopfleee.projectmagus.item.MagusItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/** What the seers want doing. They ask quietly, and they pay. */
public record Bounty(int what, int done) {
	/** What to go after, how many, and what there is for it. */
	public enum Want {
		HOUNDS(5, Essence.HOUND, 2), MARES(2, Essence.MARE, 2), MOTHS(3, Essence.MOTH, 2), HART(1, Essence.HART, 2), HUNTSMAN(1, null, 0);

		public final int many;
		final Essence pay;
		final int count;

		Want(int many, Essence pay, int count) {
			this.many = many;
			this.pay = pay;
			this.count = count;
		}

		EntityType<?> type() {
			return switch (this) {
				case HOUNDS -> MagusEntities.DUSK_HOUND;
				case MARES -> MagusEntities.NIGHTMARE;
				case MOTHS -> MagusEntities.MOON_MOTH;
				case HART -> MagusEntities.DUSK_HART;
				case HUNTSMAN -> MagusEntities.HUNTSMAN;
			};
		}

		Component title() {
			return Component.translatable("bounty.projectmagus." + name().toLowerCase(java.util.Locale.ROOT));
		}
	}

	private static final Codec<Bounty> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("what").forGetter(Bounty::what), Codec.INT.fieldOf("done").forGetter(Bounty::done)).apply(i, Bounty::new));
	private static final AttachmentType<Bounty> HELD = AttachmentRegistry.<Bounty>builder().persistent(CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("bounty"));

	static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
			if (source.getEntity() instanceof ServerPlayer player && player.getAttached(HELD) instanceof Bounty bounty && dead.getType() == bounty.want().type() && bounty.done < bounty.want().many) {
				Bounty now = new Bounty(bounty.what, bounty.done + 1);
				player.setAttached(HELD, now);
				player.sendOverlayMessage(Component.translatable(now.done >= now.want().many ? "hint.projectmagus.bounty.done" : "hint.projectmagus.bounty.more", now.want().title(), now.done, now.want().many).withColor(0xC8C0FF));
			}
		});
	}

	public Want want() {
		return Want.values()[what];
	}

	public static Bounty of(ServerPlayer player) {
		return player.getAttached(HELD);
	}

	/** Somebody has come to talk to a seer. */
	public static void talk(ServerPlayer player) {
		Bounty bounty = of(player);
		if (bounty == null) {
			int what = player.getRandom().nextInt(Want.values().length);
			bounty = new Bounty(what, 0);
			player.setAttached(HELD, bounty);
			player.sendSystemMessage(Component.translatable("message.projectmagus.bounty.ask." + bounty.want().name().toLowerCase(java.util.Locale.ROOT)).withColor(0xC8C0FF));
			player.sendSystemMessage(Component.translatable("message.projectmagus.bounty.terms", bounty.want().title(), bounty.want().many).withColor(0x8C84B8));
			return;
		}
		if (bounty.done < bounty.want().many) {
			player.sendSystemMessage(Component.translatable("message.projectmagus.bounty.still", bounty.want().title(), bounty.done, bounty.want().many).withColor(0xC8C0FF));
			return;
		}
		player.removeAttached(HELD);
		Want want = bounty.want();
		give(player, new ItemStack(MagusItems.MOONFLAX, 6));
		if (want.pay != null) {
			give(player, new ItemStack(MagusItems.ESSENCES.get(want.pay), want.count));
		} else {
			for (Essence each : new Essence[]{Essence.HART, Essence.HOUND, Essence.MOTH, Essence.MARE}) {
				give(player, new ItemStack(MagusItems.ESSENCES.get(each)));
			}
		}
		if (player.getRandom().nextFloat() < 0.5F) {
			give(player, new ItemStack(MagusItems.PRESSED_PAGE));
		}
		flopfleee.projectmagus.magic.Mastery.earn(player, 30);
		MagusSounds.play(player.level(), player.position(), MagusSounds.LEARN, 0.8F, 1.1F);
		player.sendSystemMessage(Component.translatable("message.projectmagus.bounty.paid").withColor(0xC8C0FF));
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
	}
}
