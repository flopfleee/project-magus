package flopfleee.projectmagus.client.fx;

import com.mojang.math.Axis;
import flopfleee.projectmagus.MagusParticles;
import flopfleee.projectmagus.entity.PropEntity;
import flopfleee.projectmagus.magic.Props;
import flopfleee.projectmagus.magic.Spell;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import static flopfleee.projectmagus.client.fx.FxWorld.RANDOM;
import static flopfleee.projectmagus.client.fx.FxWorld.add;
import static flopfleee.projectmagus.client.fx.FxWorld.blastRing;
import static flopfleee.projectmagus.client.fx.FxWorld.flare;
import static flopfleee.projectmagus.client.fx.FxWorld.onRing;
import static flopfleee.projectmagus.client.fx.FxWorld.scatter;
import static flopfleee.projectmagus.client.fx.FxWorld.shockwave;

/** Effects for the spells that use something up. */
public final class PropFx {
	/** Someone in the middle of using an object. The body they do it with is drawn by PropLayer. */
	public static final class Use {
		public final Spell spell;
		public final ItemStack item;
		public final long since;
		public boolean soul;
		/** How many more ticks than usual it goes on for. */
		public int longer;
		Vec3 from;

		Use(Spell spell, ItemStack item, long since) {
			this.spell = spell;
			this.item = item;
			this.since = since;
		}

		public float age(float partial) {
			return Minecraft.getInstance().level.getGameTime() - since + partial;
		}
	}

	private static final Map<Integer, Use> USING = new HashMap<>();

	/** When the fire reaches the hand, the mouth, and the eyes; and when the head comes down. All in ticks. */
	public static final int IN_HAND = 7;
	public static final int IN_MOUTH = 19;
	public static final int EYES = 27;

	private PropFx() {
	}

	public static Use using(int entity) {
		Use use = USING.get(entity);
		if (use == null || Minecraft.getInstance().level == null) {
			return null;
		}
		if (use.age(0) > use.spell.totalTicks() + use.longer || use.age(0) < 0) {
			USING.remove(entity);
			return null;
		}
		return use;
	}

	public static void begin(Entity caster, Spell spell) {
		USING.remove(caster.getId());
		if (Props.isObjectSpell(spell)) {
			List<Props.Need> needs = Props.of(spell);
			Use use = new Use(spell, needs.isEmpty() ? ItemStack.EMPTY : needs.getFirst().shown(), caster.level().getGameTime());
			use.longer = longer(caster, spell);
			USING.put(caster.getId(), use);
		}
	}

	/** How much longer than usual somebody's cast lasts. */
	public static int longer(Entity caster, Spell spell) {
		return caster instanceof LivingEntity mage && !flopfleee.projectmagus.client.arena.Fight2D.active() ? flopfleee.projectmagus.magic.Damnation.longer(mage, spell) : 0;
	}

	public static void stop(int entity) {
		USING.remove(entity);
	}

	static int hot(boolean soul) {
		return soul ? 0xD8F6FF : 0xFFE9A0;
	}

	static int flame(boolean soul) {
		return soul ? 0x2A9CFF : 0xFF4A10;
	}

	static void play(Spell spell, Vec3 pos, Vec3 dir, Entity entity) {
		int colour = spell.colour;
		switch (spell) {
			case FIRE_EATER -> {
				boolean soul = dir.y > 0.5;
				if (dir.x < 1.5) {
					Use use = entity == null ? null : using(entity.getId());
					if (use != null) {
						use.soul = soul;
						use.from = pos;
					}
					return;
				}
				// Where it cut, a moment later.
				flare(pos, 9, 3.4F, flame(soul));
				shockwave(pos, 12, 3.6F, 1.6F, flame(soul));
				ScreenFx.shake(pos, 2.2F, 26);
				add(pos, 13, (poses, out, t, age, camera, facing) -> {
					poses.translate(0, -0.6, 0);
					float wide = 1.1F * Draw.easeOutBack(t * 4) * (1 - t * 0.6F);
					Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), wide, wide * 1.7F, 7.5F * Draw.easeOut(t * 1.6F), age * 0.2F, 3, Draw.alpha(flame(soul), 1 - t), Draw.alpha(flame(soul), 0));
					Draw.tube(poses, out, MagusRenderTypes.glow("fade_up"), wide * 0.5F, wide * 0.8F, 6 * Draw.easeOut(t * 1.6F), -age * 0.2F, 2, Draw.alpha(hot(soul), 1 - t), Draw.alpha(flame(soul), 0));
				});
				for (int i = 0; i < 22; i++) {
					MagusParticle.of(i % 4 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, pos.add(scatter(0.5))).speed(scatter(0.16).add(0, 0.22 + RANDOM.nextFloat() * 0.3, 0)).tint(hot(soul), flame(soul)).size(i % 4 == 0 ? 0.16F : 0.5F, 0).life(12 + RANDOM.nextInt(14)).gravity(0.5F).drag(0.93F).spawn();
				}
				for (int i = 0; i < 6; i++) {
					MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(0.6))).solid().speed(scatter(0.05).add(0, 0.1, 0)).tint(0x2A2220).size(0.7F, 1.7F).alpha(0.6F).life(26 + RANDOM.nextInt(16)).drag(0.94F).spin(0.05F).spawn();
				}
				ArcanaFx.debris(pos, 14, 1.8F);
			}
			case SALT_CIRCLE -> {
				if (dir.x > 1.5) { // scuffed
					grains(pos.subtract(0, 0.4, 0), 60, 0.22);
					return;
				}
				// A pane of something flashes up where it was hit.
				add(pos, 9, (poses, out, t, age, camera, facing) -> {
					poses.rotateDegrees(Axis.YP, (float) (Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG));
					Draw.panel(poses, out, MagusRenderTypes.glow("hex"), 1.5F, 1.5F, 0, Draw.alpha(0xFFFFFF, 0.9F * (1 - t)));
					Draw.panel(poses, out, MagusRenderTypes.glow("ring"), 1.9F * Draw.easeOut(t), 1.9F * Draw.easeOut(t), 0, Draw.alpha(0xBFC8FF, 1 - t));
				});
				grains(pos, 18, 0.12);
				ScreenFx.shake(pos, 0.7F, 10);
			}
			case BOTTLED_SPELL -> {
				Spell caught = Spell.byIndex((int) dir.x);
				int tint = caught == null ? colour : caught.colour;
				boolean in = dir.y > 0.5;
				flare(pos, 9, 2.4F, tint);
				ScreenFx.shake(pos, 1.0F, 12);
				for (int i = 0; i < 44; i++) {
					Vec3 out = scatter(1).normalize().scale(1.2 + RANDOM.nextFloat() * 1.8);
					MagusParticle.of(i % 3 == 0 ? MagusParticles.WISP : MagusParticles.STREAK, in ? pos.add(out) : pos).speed(out.scale(in ? -0.1 : 0.12)).pulledTo(pos, in ? 0.05F : 0).tint(0xFFFFFF, tint).size(i % 3 == 0 ? 0.3F : 0.16F, 0.02F).life(in ? 13 : 9 + RANDOM.nextInt(8)).drag(0.92F).spawn();
				}
				if (!in) {
					for (int i = 0; i < 14; i++) {
						MagusParticle.of(MagusParticles.SHARD, pos).solid().speed(scatter(0.18).add(0, 0.08, 0)).tint(0xCFEDE4).size(0.12F, 0.06F).life(22).gravity(1).spin(0.3F).spawn();
					}
				}
			}
			case LAST_CANDLE -> {
				if (dir.x > 1.5) { // blown out
					for (int i = 0; i < 12; i++) {
						MagusParticle.of(MagusParticles.SMOKE, pos.add(scatter(0.1))).solid().speed(scatter(0.02).add(0, 0.09, 0)).tint(0x8C8890).size(0.2F, 0.7F).alpha(0.7F).life(30).spin(0.04F).spawn();
					}
					return;
				}
				flare(pos, 8, 2.0F, colour);
				LivingEntity owner = entity instanceof PropEntity prop ? prop.getOwner() : null;
				if (owner != null) {
					// The hurt runs along a thread from one to the other.
					Vec3 heart = owner.getBoundingBox().getCenter().subtract(pos);
					add(pos, 10, (poses, out, t, age, camera, facing) -> Draw.ribbon(poses, out, MagusRenderTypes.glow("streak"), List.of(heart.scale(Mth.clamp(1 - t * 1.6F, 0, 1)), Vec3.ZERO), camera, 0.2F * (1 - t), 0.35F * (1 - t), Draw.alpha(0xFF6A3A, 1 - t), Draw.alpha(0xFFF0C0, 1 - t)));
					flare(pos.add(heart), 6, 1.4F, 0xFF8A4A);
				}
				for (int i = 0; i < 12; i++) {
					MagusParticle.of(MagusParticles.SPARK, pos).speed(scatter(0.07).add(0, 0.12, 0)).tint(0xFFF6D8, 0xFF8A2A).size(0.16F, 0).life(16 + RANDOM.nextInt(10)).gravity(0.4F).spawn();
				}
			}
			case WINGS_OF_WAX -> {
				flare(pos, 8, 2.2F, 0xFFC040);
				for (int i = 0; i < 40; i++) {
					boolean wax = i % 3 == 0;
					MagusParticle.of(wax ? MagusParticles.WISP : MagusParticles.SHARD, pos.add(scatter(0.7))).solid().speed(scatter(0.14).add(0, 0.05, 0)).tint(wax ? 0xF0C060 : 0xF8F4E8).size(0.17F, 0.1F).life(34 + RANDOM.nextInt(20)).gravity(wax ? 0.9F : 0.12F).drag(0.92F).spin(0.15F).spawn();
				}
			}
			case BAD_PENNY -> {
				boolean wall = dir.z < 0;
				float size = (float) Math.abs(dir.z);
				flare(pos, 7, wall ? 1.3F : 1.2F + 0.5F * size, colour);
				add(pos, 8, (poses, out, t, age, camera, facing) -> Draw.sprite(poses, out, MagusRenderTypes.glow("ring"), facing, Vec3.ZERO, (0.7F + 0.35F * size) * Draw.easeOut(t), 0, Draw.alpha(0xFFF0B0, 1 - t)));
				for (int i = 0; i < 8 + 5 * size; i++) {
					MagusParticle.of(MagusParticles.STREAK, pos).speed(scatter(0.24)).tint(0xFFFFFF, 0xFFB020).size(0.13F, 0.02F).life(7 + RANDOM.nextInt(6)).drag(0.88F).spawn();
				}
				ScreenFx.shake(pos, wall ? 0.3F : 0.6F * size, 12);
			}
			case SPILT_INK -> splash(pos, dir.normalize(), dir.length() > 1.5);
			default -> {
			}
		}
	}

	private static void grains(Vec3 at, int count, double speed) {
		for (int i = 0; i < count; i++) {
			MagusParticle.of(MagusParticles.SHARD, at.add(scatter(0.3))).solid().speed(scatter(speed).add(0, speed * 0.7, 0)).tint(0xFFFFFF).size(0.075F, 0.05F).life(18 + RANDOM.nextInt(16)).gravity(1.1F).spin(0.3F).spawn();
		}
	}

	private static void splash(Vec3 pos, Vec3 way, boolean glows) {
		int light = glows ? 0x5AF0D8 : 0x5A58B0;
		Vec3 across = way.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 up = across.cross(way);
		for (int i = 0; i < 90; i++) {
			Vec3 to = way.add(across.scale(RANDOM.triangle(0, 0.42))).add(up.scale(RANDOM.triangle(0.06, 0.26))).scale(0.5 + RANDOM.nextFloat() * 0.75);
			boolean drop = i % 3 != 0;
			MagusParticle.of(drop ? MagusParticles.WISP : MagusParticles.SMOKE, pos).solid().speed(to).tint(0x07060F).size(drop ? 0.2F : 0.4F, drop ? 0.12F : 0.9F).alpha(drop ? 1 : 0.75F).life(16 + RANDOM.nextInt(14)).gravity(drop ? 1.1F : 0.25F).drag(0.9F).spin(0.08F).spawn();
			if (i % 5 == 0) {
				MagusParticle.of(MagusParticles.SPARK, pos).speed(to.scale(0.95)).tint(0xFFFFFF, light).size(0.16F, 0).life(16).gravity(0.7F).drag(0.9F).spawn();
			}
		}
		// Blots, left on the ground for a while.
		for (int i = 0; i < 7; i++) {
			Vec3 spot = pos.add(way.multiply(1, 0, 1).normalize().scale(2 + i * 0.95)).add(across.scale(RANDOM.triangle(0, 0.4 * (i + 1))));
			Vec3 floor = floor(spot);
			float size = 0.55F + RANDOM.nextFloat() * 0.8F;
			float spin = RANDOM.nextInt(360);
			if (floor != null) {
				add(floor, 120, (poses, out, t, age, camera, facing) -> {
					float wide = size * Draw.easeOutBack((age - 6) / 5);
					if (age > 6) {
						Draw.disc(poses, out, MagusRenderTypes.haze("blot"), wide, spin, Draw.alpha(0x06050C, 0.95F * Mth.clamp((1 - t) * 4, 0, 1)));
						Draw.disc(poses, out, MagusRenderTypes.glow("blot"), wide, spin, Draw.alpha(light, (glows ? 0.6F : 0.16F) * Mth.clamp((1 - t) * 4, 0, 1)));
					}
				});
			}
		}
	}

	private static Vec3 floor(Vec3 at) {
		var level = Minecraft.getInstance().level;
		var hit = level.clip(new net.minecraft.world.level.ClipContext(at, at.subtract(0, 5, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, Minecraft.getInstance().player));
		return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? null : hit.getLocation().add(0, 0.03 + RANDOM.nextFloat() * 0.01, 0);
	}

	static void casting(Entity caster, Spell spell, int tick) {
		Vec3 feet = caster.position();
		Vec3 ahead = Vec3.directionFromRotation(0, caster.getYRot());
		Vec3 left = new Vec3(ahead.z, 0, -ahead.x);
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		switch (spell) {
			case FIRE_EATER -> eating(caster, feet, ahead, left, tick);
			case SALT_CIRCLE -> {
				// Poured out in one turn.
				for (int i = 0; i < 14 && tick < spell.windup; i++) {
					double angle = (tick + i / 14.0) / spell.windup * Mth.TWO_PI + Math.toRadians(caster.getYRot());
					MagusParticle.of(MagusParticles.SHARD, feet.add(onRing(angle, 1.2, 1))).solid().speed(onRing(angle, 0.12, 0)).tint(0xFFFFFF).size(0.07F, 0.05F).life(14).gravity(1.2F).spin(0.2F).spawn();
				}
			}
			case TRUE_NAME -> {
				Vec3 page = feet.add(0, 1.4, 0).add(ahead.scale(0.6)).add(left.scale(0.25));
				for (int i = 0; i < 2 && tick < spell.windup; i++) {
					MagusParticle.of(MagusParticles.RUNE, page).speed(scatter(0.04).add(0, 0.07, 0)).tint(0xFFFFFF, 0xE8B84A).size(0.11F, 0.03F).life(16).spin(0.06F).spawn();
				}
			}
			case LAST_CANDLE -> MagusParticle.of(MagusParticles.WISP, feet.add(0, 1.5, 0).add(ahead.scale(0.55)).add(left.scale(0.2)).add(scatter(0.05))).speed(new Vec3(0, 0.05, 0)).tint(0xFFF6D8, 0xFF8A2A).size(0.2F, 0).life(9).spawn();
			case WINGS_OF_WAX -> {
				for (int i = 0; i < 5; i++) {
					MagusParticle.of(MagusParticles.SHARD, feet.add(0, 1.2, 0).add(ahead.scale(-0.4)).add(scatter(0.6))).solid().speed(scatter(0.08)).tint(0xFBF7EC).size(0.16F, 0.08F).life(20).gravity(0.15F).spin(0.2F).spawn();
				}
			}
			case BAD_PENNY -> {
				if (tick < spell.windup) {
					// Flipped, and caught.
					Vec3 at = feet.add(0, 1.3 + Math.sin(Math.PI * tick / spell.windup) * 0.9, 0).add(ahead.scale(0.55)).add(left.scale(0.35));
					MagusParticle.of(MagusParticles.SPARK, at).speed(Vec3.ZERO).tint(0xFFFFFF, 0xFFC030).size(0.3F, 0).life(6).spawn();
				}
			}
			default -> {
			}
		}
	}

	private static void eating(Entity caster, Vec3 feet, Vec3 ahead, Vec3 left, int tick) {
		Use use = using(caster.getId());
		boolean soul = use != null && use.soul;
		Vec3 hand = feet.add(0, tick < IN_HAND ? 0.7 : 1.15, 0).add(ahead.scale(0.6)).add(left.scale(0.3));
		if (tick < IN_HAND + 2 && use != null && use.from != null) {
			// It comes when it is called.
			for (int i = 0; i < 9; i++) {
				Vec3 from = use.from.add(scatter(0.25));
				MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.WISP, from).speed(hand.subtract(from).scale(0.13).add(0, 0.05, 0)).pulledTo(hand, 0.04F).tint(hot(soul), flame(soul)).size(i % 3 == 0 ? 0.12F : 0.3F, 0.05F).life(9).spawn();
			}
			return;
		}
		if (tick < IN_MOUTH) {
			MagusParticle.of(MagusParticles.SPARK, hand.add(0, 0.2, 0).add(scatter(0.12))).speed(new Vec3(0, 0.07, 0)).tint(hot(soul), flame(soul)).size(0.1F, 0).life(12).spawn();
			return;
		}
		if (tick < Spell.FIRE_EATER.windup) {
			// Everything loose starts to lift, and the light goes towards them.
			float power = (float) (tick - IN_MOUTH) / (Spell.FIRE_EATER.windup - IN_MOUTH);
			Vec3 mouth = caster.getEyePosition().add(0, 0.1, 0);
			for (int i = 0; i < 2 + 6 * power; i++) {
				Vec3 from = mouth.add(scatter(1).normalize().scale(1.4 + RANDOM.nextFloat() * 1.8));
				MagusParticle.of(MagusParticles.STREAK, from).speed(mouth.subtract(from).scale(0.09)).pulledTo(mouth, 0.03F).tint(hot(soul), flame(soul)).size(0.11F, 0.02F).life(10).spawn();
			}
			double a = RANDOM.nextFloat() * Mth.TWO_PI;
			MagusParticle.of(MagusParticles.SHARD, feet.add(onRing(a, 0.6 + RANDOM.nextFloat() * 2, 0.05))).solid().speed(new Vec3(0, 0.05 + 0.08 * power, 0)).tint(0x5A5048).size(0.13F, 0.08F).life(18).gravity(-0.04F).spin(0.1F).spawn();
			ScreenFx.shake(feet, 0.25F + 0.7F * power, 14);
			if (caster == Minecraft.getInstance().player && tick > EYES) {
				ScreenFx.flash(feet, flame(soul), 0.1F + 0.3F * (tick - EYES) / (Spell.FIRE_EATER.windup - EYES), 8);
			}
		}
	}

	static void shed(PropEntity prop) {
		Spell spell = prop.spell();
		if (spell == null) {
			return;
		}
		Vec3 pos = prop.position();
		double a = RANDOM.nextFloat() * Mth.TWO_PI;
		if (spell == Spell.FIRE_EATER) {
			Vec3 end = prop.end();
			if (prop.stage() == PropEntity.LIVE) {
				blaze(prop, pos, end);
			}
			prop.endOld = end;
			return;
		}
		if (prop.stage() != PropEntity.LIVE) {
			return;
		}
		switch (spell) {
			case SALT_CIRCLE -> {
				if (RANDOM.nextInt(2) == 0) {
					MagusParticle.of(MagusParticles.SPARK, pos.add(onRing(a, PropEntity.SALT_RADIUS, 0.05))).speed(new Vec3(0, 0.05, 0)).tint(0xFFFFFF, 0xAEB8FF).size(0.1F, 0).life(22).spawn();
				}
			}
			case LAST_CANDLE -> {
				Vec3 wick = pos.add(0, 0.12 + 0.75 * prop.power() / PropEntity.WAX, 0);
				MagusParticle.of(MagusParticles.WISP, wick.add(scatter(0.03))).speed(new Vec3(0, 0.05, 0)).tint(0xFFF8E0, 0xFF8A20).size(0.24F, 0).life(9).spawn();
				if (RANDOM.nextInt(4) == 0) {
					MagusParticle.of(MagusParticles.SPARK, wick).speed(scatter(0.02).add(0, 0.05, 0)).tint(0xFFF0C0, 0xFF7A20).size(0.08F, 0).life(20).spawn();
				}
			}
			case WINGS_OF_WAX -> {
				if (RANDOM.nextInt(3) == 0) {
					MagusParticle.of(MagusParticles.SHARD, pos.add(scatter(0.9)).add(0, 1.2, 0)).solid().speed(scatter(0.03)).tint(0xFBF7EC).size(0.14F, 0.08F).life(36).gravity(0.12F).drag(0.93F).spin(0.12F).spawn();
				}
			}
			case BAD_PENNY -> MagusParticle.of(MagusParticles.SPARK, pos).speed(scatter(0.03)).tint(0xFFFFFF, 0xFFB020).size(0.15F, 0).life(9).spawn();
			default -> {
			}
		}
	}

	private static void blaze(PropEntity prop, Vec3 from, Vec3 to) {
		boolean soul = prop.isSoul();
		Vec3 along = to.subtract(from);
		double length = along.length();
		if (length < 1) {
			return;
		}
		Vec3 way = along.normalize();
		if (prop.tickCount == 1) {
			ScreenFx.flash(from, 0xFFFFFF, 0.7F, 34);
			ScreenFx.shake(from, 5.5F, 44);
			shockwave(from.subtract(0, 1.4, 0), 14, 6.5F, 1.8F, flame(soul));
			for (int i = 0; i < 4; i++) {
				blastRing(from.add(way.scale(1.2 + i * 1.5)), way, 10 + i * 2, 2.6F - i * 0.35F, flame(soul));
			}
		}
		ScreenFx.shake(from, 1.6F, 26);
		boolean mine = prop.getOwner() == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		if (prop.tickCount % 4 == 0 && !mine) {
			blastRing(from.add(way.scale(1)), way, 9, 1.5F, flame(soul));
		}
		for (int i = 0; i < 12; i++) {
			Vec3 at = from.add(way.scale(1.5 + RANDOM.nextFloat() * (length - 1.5)));
			MagusParticle.of(i % 3 == 0 ? MagusParticles.SPARK : MagusParticles.STREAK, at.add(scatter(0.15))).speed(way.scale(0.35).add(scatter(0.09))).tint(hot(soul), flame(soul)).size(0.17F, 0).life(9 + RANDOM.nextInt(9)).spawn();
		}
		// Molten bits thrown back from wherever it is going in.
		Vec3 last = from;
		var level = Minecraft.getInstance().level;
		for (double d = 1; d < length; d += 0.5) {
			Vec3 at = from.add(way.scale(d));
			if (!level.getBlockState(net.minecraft.core.BlockPos.containing(at)).getCollisionShape(level, net.minecraft.core.BlockPos.containing(at)).isEmpty()) {
				for (int i = 0; i < 9; i++) {
					MagusParticle.of(MagusParticles.SPARK, last).speed(scatter(0.24).add(0, 0.16, 0).add(way.scale(-0.1))).tint(0xFFFFFF, flame(soul)).size(0.17F, 0.02F).life(18 + RANDOM.nextInt(12)).gravity(1.1F).spawn();
				}
				break;
			}
			last = at;
		}
	}
}
