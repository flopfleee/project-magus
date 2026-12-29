package flopfleee.projectmagus.client.fx;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One configurable particle used by every spell. Build it with {@link #of} and finish with {@link #spawn}. */
public class MagusParticle extends SingleQuadParticle {
	private static final Map<SimpleParticleType, SpriteSet> SPRITES = new HashMap<>();

	private float startSize = 0.15F;
	private float endSize = 0;
	private float startAlpha = 1;
	private float spin;
	private boolean glow = true;
	private int endColour = -1;
	private float r0, g0, b0;
	private Vec3 attractor;
	private float attraction;

	private MagusParticle(ClientLevel level, Vec3 pos, TextureAtlasSprite sprite) {
		super(level, pos.x, pos.y, pos.z, sprite);
		this.hasPhysics = false;
		this.friction = 0.94F;
		this.gravity = 0;
		this.lifetime = 14;
	}

	public static void register(SimpleParticleType type) {
		ParticleProviderRegistry.getInstance().register(type, sprites -> {
			SPRITES.put(type, sprites);
			return (options, level, x, y, z, dx, dy, dz, random) -> {
				MagusParticle particle = new MagusParticle(level, new Vec3(x, y, z), sprites.get(random));
				particle.setParticleSpeed(dx, dy, dz);
				return particle;
			};
		});
	}

	public static MagusParticle of(SimpleParticleType type, Vec3 pos) {
		Minecraft minecraft = Minecraft.getInstance();
		return new MagusParticle(minecraft.level, pos, SPRITES.get(type).get(minecraft.level.getRandom()));
	}

	public MagusParticle speed(Vec3 velocity) {
		setParticleSpeed(velocity.x, velocity.y, velocity.z);
		return this;
	}

	public MagusParticle tint(int rgb) {
		this.r0 = (rgb >> 16 & 255) / 255F;
		this.g0 = (rgb >> 8 & 255) / 255F;
		this.b0 = (rgb & 255) / 255F;
		setColor(r0, g0, b0);
		return this;
	}

	public MagusParticle tint(int from, int to) {
		this.endColour = to;
		return tint(from);
	}

	public MagusParticle size(float from, float to) {
		this.startSize = from;
		this.endSize = to;
		this.quadSize = from;
		return this;
	}

	public MagusParticle life(int ticks) {
		this.lifetime = Math.max(1, ticks);
		return this;
	}

	public MagusParticle alpha(float alpha) {
		this.startAlpha = alpha;
		this.alpha = alpha;
		return this;
	}

	public MagusParticle gravity(float gravity) {
		this.gravity = gravity;
		return this;
	}

	public MagusParticle drag(float friction) {
		this.friction = friction;
		return this;
	}

	public MagusParticle spin(float perTick) {
		this.spin = perTick;
		this.roll = this.random.nextFloat() * Mth.TWO_PI;
		this.oRoll = this.roll;
		return this;
	}

	/** Ordinary blending and world lighting, for solid things such as bone and smoke. */
	public MagusParticle solid() {
		this.glow = false;
		return this;
	}

	public MagusParticle bounce() {
		this.hasPhysics = true;
		return this;
	}

	public MagusParticle pulledTo(Vec3 point, float strength) {
		this.attractor = point;
		this.attraction = strength;
		return this;
	}

	public void spawn() {
		Minecraft.getInstance().particleEngine.add(this);
	}

	@Override
	public void tick() {
		if (this.attractor != null) {
			Vec3 pull = this.attractor.subtract(this.x, this.y, this.z);
			if (pull.lengthSqr() > 0.01) {
				pull = pull.normalize().scale(this.attraction);
				this.xd += pull.x;
				this.yd += pull.y;
				this.zd += pull.z;
			}
		}
		super.tick();
		this.oRoll = this.roll;
		this.roll += this.spin;
		float t = (float) this.age / this.lifetime;
		this.alpha = this.startAlpha * Mth.clamp((1 - t) * 2.2F, 0, 1);
		if (this.endColour >= 0) {
			// Cool down quickly from white-hot, so it is the spell's own colour that you mostly see.
			t = Mth.clamp(t * 2.6F, 0, 1);
			setColor(Mth.lerp(t, r0, (endColour >> 16 & 255) / 255F), Mth.lerp(t, g0, (endColour >> 8 & 255) / 255F), Mth.lerp(t, b0, (endColour & 255) / 255F));
		}
	}

	@Override
	public float getQuadSize(float partial) {
		return Mth.lerp(Mth.clamp((this.age + partial) / this.lifetime, 0, 1), this.startSize, this.endSize);
	}

	@Override
	protected int getLightCoords(float partial) {
		return this.glow ? Draw.FULL_BRIGHT : super.getLightCoords(partial);
	}

	@Override
	protected Layer getLayer() {
		return this.glow ? MagusRenderTypes.GLOW_LAYER : Layer.TRANSLUCENT;
	}
}
