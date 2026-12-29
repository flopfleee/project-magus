package flopfleee.projectmagus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import flopfleee.projectmagus.client.fx.Draw;
import flopfleee.projectmagus.entity.MagicEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Shared plumbing for spell entities, so each renderer only has to describe its drawing. */
public abstract class MagicRenderer<T extends MagicEntity> extends EntityRenderer<T, MagicRenderer.State<T>> {
	public static class State<T extends MagicEntity> extends EntityRenderState {
		public T entity;
		/** How far between two ticks this frame is. */
		public float partial;
		/** Smooth age, and smooth time in the current stage, both in ticks. */
		public float age;
		public float stageAge;
		public int stage;
	}

	protected MagicRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	/**
	 * @param camera camera position relative to the entity
	 * @param facing rotation that turns a flat sprite towards the camera
	 */
	protected abstract void draw(State<T> state, PoseStack poses, SubmitNodeCollector out, Vec3 camera, Quaternionf facing);

	@Override
	public State<T> createRenderState() {
		return new State<>();
	}

	@Override
	public void extractRenderState(T entity, State<T> state, float partial) {
		super.extractRenderState(entity, state, partial);
		state.entity = entity;
		state.partial = partial;
		state.age = entity.tickCount + partial;
		state.stageAge = entity.stageTick + partial;
		state.stage = entity.stage();
	}

	@Override
	public void submit(State<T> state, PoseStack poses, SubmitNodeCollector out, CameraRenderState camera) {
		Draw.begin(new Vec3(state.x, state.y + state.boundingBoxHeight / 2, state.z), camera.pos);
		poses.pushPose();
		float size = state.entity.size();
		poses.scale(size, size, size);
		draw(state, poses, out, camera.pos.subtract(state.x, state.y, state.z), new Quaternionf(camera.orientation));
		poses.popPose();
	}

	@Override
	protected boolean affectedByCulling(T entity) {
		return false;
	}
}
