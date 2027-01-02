package flopfleee.projectmagus.hour;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.ProjectMagus;
import flopfleee.projectmagus.entity.Courtier;
import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.gear.Suit;
import flopfleee.projectmagus.gear.WearItem;
import flopfleee.projectmagus.item.MagusItems;
import flopfleee.projectmagus.item.Meal;
import flopfleee.projectmagus.realm.Realms;
import java.util.Locale;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

/** Something that one of the court was in the middle of asking for. It only takes them a second. */
public record Favour(int what, int done) {
	public enum Want {
		/** They were late for something. */
		SECONDS(5), GUARDS(4), TOCKS(6), ECHOES(2), ARCHERS(3);

		public final int many;

		Want(int many) {
			this.many = many;
		}

		EntityType<?> type() {
			return switch (this) {
				case SECONDS -> null;
				case GUARDS -> MagusEntities.HOURGUARD;
				case TOCKS -> MagusEntities.TOCK;
				case ECHOES -> MagusEntities.ECHO;
				case ARCHERS -> MagusEntities.HOUR_ARCHER;
			};
		}

		String id() {
			return name().toLowerCase(Locale.ROOT);
		}

		Component title() {
			return Component.translatable("favour.projectmagus." + id());
		}
	}

	private static final Codec<Favour> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("what").forGetter(Favour::what), Codec.INT.fieldOf("done").forGetter(Favour::done)).apply(i, Favour::new));
	private static final AttachmentType<Favour> HELD = AttachmentRegistry.<Favour>builder().persistent(CODEC).copyOnDeath().buildAndRegister(ProjectMagus.id("favour"));

	static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register((dead, source) -> {
			if (source.getEntity() instanceof ServerPlayer player && of(player) instanceof Favour favour && favour.want().type() == dead.getType() && favour.done < favour.want().many) {
				Favour now = new Favour(favour.what, favour.done + 1);
				player.setAttached(HELD, now);
				player.sendOverlayMessage(Component.translatable(now.done >= now.want().many ? "hint.projectmagus.favour.done" : "hint.projectmagus.favour.more", now.want().title(), now.done, now.want().many).withColor(0xF0E0A8));
			}
		});
	}

	public Want want() {
		return Want.values()[what];
	}

	public static Favour of(ServerPlayer player) {
		return player.getAttached(HELD);
	}

	/** For tests. */
	public static void give(ServerPlayer player, Want want, int done) {
		player.setAttached(HELD, new Favour(want.ordinal(), done));
	}

	/** Somebody has come up to one of them, while they were able to answer. */
	public static void talk(ServerPlayer player, Courtier who) {
		Favour favour = of(player);
		if (favour == null) {
			favour = new Favour(player.getRandom().nextInt(Want.values().length), 0);
			player.setAttached(HELD, favour);
			who.say(player, "ask." + favour.want().id());
			player.sendSystemMessage(Component.translatable("message.projectmagus.favour.terms", favour.want().title(), favour.want().many).withColor(0xB0A888));
			return;
		}
		boolean ready = favour.want() == Want.SECONDS ? player.getInventory().countItem(MagusItems.SPARE_SECOND) >= favour.want().many : favour.done >= favour.want().many;
		if (!ready) {
			who.say(player, "still");
			player.sendSystemMessage(Component.translatable("message.projectmagus.favour.still", favour.want().title(), favour.want() == Want.SECONDS ? player.getInventory().countItem(MagusItems.SPARE_SECOND) : favour.done, favour.want().many).withColor(0xB0A888));
			return;
		}
		if (favour.want() == Want.SECONDS) {
			Realms.take(player, MagusItems.SPARE_SECOND, favour.want().many);
		}
		player.removeAttached(HELD);
		who.say(player, "thanks");
		if ((Hour.cogs(player) & Hour.BRASS) == 0 && player.getInventory().countItem(MagusItems.BRASS_COG) == 0) {
			Realms.give(player, new ItemStack(MagusItems.BRASS_COG));
			player.sendSystemMessage(Component.translatable("message.projectmagus.favour.cog").withColor(0xFFE8A0));
		}
		var random = player.getRandom();
		Realms.give(player, new ItemStack(MagusItems.MEALS.get(random.nextBoolean() ? Meal.BUN : Meal.BROTH), 2));
		Realms.give(player, new ItemStack(random.nextBoolean() ? MagusItems.MOONLIT_FLASK : MagusItems.DEEP_MENDING_FLASK, 2));
		if (random.nextFloat() < 0.35F) {
			Realms.give(player, WearItem.of(Suit.HOURGUARD, random));
		}
		if (random.nextFloat() < 0.5F) {
			Realms.give(player, new ItemStack(MagusItems.STILL_PAGE));
		}
		flopfleee.projectmagus.magic.Mastery.earn(player, 40);
		MagusSounds.play(player.level(), player.position(), MagusSounds.LEARN, 0.8F, 1.1F);
	}
}
