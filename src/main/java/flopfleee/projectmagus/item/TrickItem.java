package flopfleee.projectmagus.item;

import flopfleee.projectmagus.MagusSounds;
import flopfleee.projectmagus.entity.WhaleEntity;
import flopfleee.projectmagus.gloam.Gloam;
import flopfleee.projectmagus.net.FxKind;
import flopfleee.projectmagus.net.MagusNetworking;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Things that get used up, and aren't for eating. */
public class TrickItem extends Item {
	public enum Trick {
		/** Gone before anybody has finished coughing. */
		SMOKE(20 * 20),
		/** On your hands, and then on theirs. */
		OIL(20 * 5),
		/** So bright that something comes to have a look. */
		FLARE(20 * 10);

		final int wait;

		Trick(int wait) {
			this.wait = wait;
		}
	}

	public final Trick trick;

	public TrickItem(Trick trick, Properties properties) {
		super(properties);
		this.trick = trick;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (trick == Trick.FLARE && !Gloam.here(level)) {
			player.sendOverlayMessage(Component.translatable("hint.projectmagus.flare.nowhere").withColor(0xB8A8E8));
			return InteractionResult.FAIL;
		}
		if (player instanceof ServerPlayer user) {
			ServerLevel server = user.level();
			switch (trick) {
				case SMOKE -> {
					MagusNetworking.effect(server, FxKind.GLOAM, user, user.position(), Vec3.ZERO, 45);
					MagusSounds.play(server, user.position(), MagusSounds.HUSH_WHISPER, 1.4F, 0.7F);
					user.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 70, 0, false, false));
					user.addEffect(new MobEffectInstance(MobEffects.SPEED, 70, 1, false, false));
					for (Mob mob : server.getEntitiesOfClass(Mob.class, user.getBoundingBox().inflate(24), m -> m.getTarget() == user)) {
						mob.setTarget(null);
						mob.getNavigation().stop();
					}
				}
				case OIL -> {
					user.addEffect(new MobEffectInstance(Meal.OILED, 20 * 45, 0, false, false, true));
					MagusSounds.play(server, user.position(), MagusSounds.FORGE_POUR, 0.7F, 1.6F);
				}
				case FLARE -> {
					if (!WhaleEntity.call(server, user)) {
						user.sendOverlayMessage(Component.translatable("hint.projectmagus.flare.already").withColor(0xB8A8E8));
						return InteractionResult.FAIL;
					}
					MagusNetworking.effect(server, FxKind.GLOAM, user, user.getEyePosition(), Vec3.ZERO, 46);
					MagusSounds.play(server, user.position(), MagusSounds.LANTERN_LIT, 2, 1.3F);
				}
			}
			user.getCooldowns().addCooldown(stack, trick.wait);
			stack.consume(1, user);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		Lore.add(lines, Component.translatable(getDescriptionId() + ".tooltip"), ChatFormatting.GRAY);
	}
}
