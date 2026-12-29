package flopfleee.projectmagus.item;

import flopfleee.projectmagus.entity.MagusEntities;
import flopfleee.projectmagus.entity.TrainingDummy;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Stands a training dummy up, facing whoever placed it. */
public class DummyItem extends Item {
	public DummyItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (context.getClickedFace() == Direction.DOWN) {
			return InteractionResult.FAIL;
		}
		Vec3 at = Vec3.atBottomCenterOf(new BlockPlaceContext(context).getClickedPos());
		if (!context.getLevel().noCollision(null, MagusEntities.TRAINING_DUMMY.getDimensions().makeBoundingBox(at.x, at.y, at.z))) {
			return InteractionResult.FAIL;
		}
		if (context.getLevel() instanceof ServerLevel level) {
			place(level, at, context.getRotation() + 180);
		}
		context.getItemInHand().consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	public static TrainingDummy place(ServerLevel level, Vec3 at, float yaw) {
		TrainingDummy dummy = MagusEntities.TRAINING_DUMMY.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		dummy.snapTo(at.x, at.y, at.z, yaw, 0);
		dummy.setYHeadRot(yaw);
		dummy.setYBodyRot(yaw);
		level.addFreshEntity(dummy);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ARMOR_STAND_PLACE, SoundSource.BLOCKS, 0.75F, 0.8F);
		return dummy;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("item.projectmagus.training_dummy.tooltip").withStyle(ChatFormatting.GRAY));
	}
}
