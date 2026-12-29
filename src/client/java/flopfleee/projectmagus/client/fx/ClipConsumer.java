package flopfleee.projectmagus.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Passes on only the part of each quad that is above, or below, a level height. Call {@link #finish()} at the end. */
final class ClipConsumer implements VertexConsumer {
	private static final int COLOUR = 1;
	private static final int UV = 2;
	private static final int OVERLAY = 4;
	private static final int LIGHT = 8;
	private static final int NORMAL = 16;

	private static final class Vertex {
		float x, y, z, u, v, nx, ny, nz;
		int colour, overlayU, overlayV, lightU, lightV, set;

		static Vertex between(Vertex a, Vertex b, float t) {
			Vertex c = new Vertex();
			c.x = Mth.lerp(t, a.x, b.x);
			c.y = Mth.lerp(t, a.y, b.y);
			c.z = Mth.lerp(t, a.z, b.z);
			c.u = Mth.lerp(t, a.u, b.u);
			c.v = Mth.lerp(t, a.v, b.v);
			c.nx = a.nx;
			c.ny = a.ny;
			c.nz = a.nz;
			c.colour = ARGB.srgbLerp(t, a.colour, b.colour);
			c.overlayU = a.overlayU;
			c.overlayV = a.overlayV;
			c.lightU = a.lightU;
			c.lightV = a.lightV;
			c.set = a.set;
			return c;
		}
	}

	private final VertexConsumer out;
	private final float height;
	private final boolean keepBelow;
	private final Vertex[] quad = {new Vertex(), new Vertex(), new Vertex(), new Vertex()};
	private int count;

	ClipConsumer(VertexConsumer out, float height, boolean keepBelow) {
		this.out = out;
		this.height = height;
		this.keepBelow = keepBelow;
	}

	private boolean keeps(Vertex vertex) {
		return this.keepBelow == vertex.y <= this.height;
	}

	void finish() {
		if (this.count < 4) {
			return;
		}
		this.count = 0;
		Vertex[] kept = new Vertex[6];
		int n = 0;
		for (int i = 0; i < 4; i++) {
			Vertex a = this.quad[i];
			Vertex b = this.quad[(i + 1) % 4];
			if (keeps(a)) {
				kept[n++] = a;
			}
			if (keeps(a) != keeps(b)) {
				kept[n++] = Vertex.between(a, b, (this.height - a.y) / (b.y - a.y));
			}
		}
		for (int i = 1; i + 1 < n; i += 2) {
			emit(kept[0]);
			emit(kept[i]);
			emit(kept[i + 1]);
			emit(kept[Math.min(i + 2, n - 1)]);
		}
	}

	private void emit(Vertex v) {
		this.out.addVertex(v.x, v.y, v.z);
		if ((v.set & COLOUR) != 0) {
			this.out.setColor(v.colour);
		}
		if ((v.set & UV) != 0) {
			this.out.setUv(v.u, v.v);
		}
		if ((v.set & OVERLAY) != 0) {
			this.out.setUv1(v.overlayU, v.overlayV);
		}
		if ((v.set & LIGHT) != 0) {
			this.out.setUv2(v.lightU, v.lightV);
		}
		if ((v.set & NORMAL) != 0) {
			this.out.setNormal(v.nx, v.ny, v.nz);
		}
	}

	private Vertex current() {
		return this.quad[this.count - 1];
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		finish();
		Vertex v = this.quad[this.count++];
		v.x = x;
		v.y = y;
		v.z = z;
		v.set = 0;
		return this;
	}

	@Override
	public VertexConsumer setColor(int r, int g, int b, int a) {
		return setColor(ARGB.color(a, r, g, b));
	}

	@Override
	public VertexConsumer setColor(int colour) {
		current().colour = colour;
		current().set |= COLOUR;
		return this;
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		current().u = u;
		current().v = v;
		current().set |= UV;
		return this;
	}

	@Override
	public VertexConsumer setUv1(int u, int v) {
		current().overlayU = u;
		current().overlayV = v;
		current().set |= OVERLAY;
		return this;
	}

	@Override
	public VertexConsumer setUv2(int u, int v) {
		current().lightU = u;
		current().lightV = v;
		current().set |= LIGHT;
		return this;
	}

	@Override
	public VertexConsumer setUv3(float u, float v) {
		return this;
	}

	@Override
	public VertexConsumer setNormal(float x, float y, float z) {
		current().nx = x;
		current().ny = y;
		current().nz = z;
		current().set |= NORMAL;
		return this;
	}

	@Override
	public VertexConsumer setLineWidth(float width) {
		return this;
	}
}
