package flopfleee.projectmagus.client.fx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import flopfleee.projectmagus.ProjectMagus;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * Loads a model exported from Blockbench as Bedrock geometry (File > Export > Bedrock Geometry) from
 * assets/projectmagus/geo. Edit the .bbmodel, export over the .geo.json, and press F3+T in game to see it.
 */
public class GeoModel extends Model<Consumer<GeoModel>> {
	private static final Map<String, GeoModel> CACHE = new HashMap<>();
	private final Map<String, ModelPart> bones;

	private GeoModel(ModelPart root, Map<String, ModelPart> bones) {
		super(root, RenderTypes::entityCutout);
		this.bones = bones;
	}

	public static GeoModel get(String name) {
		return CACHE.computeIfAbsent(name, GeoModel::load);
	}

	public static void clearCache() {
		CACHE.clear();
	}

	public ModelPart bone(String name) {
		ModelPart part = bones.get(name);
		if (part == null) {
			throw new IllegalArgumentException("No bone called " + name);
		}
		return part;
	}

	@Override
	public void setupAnim(Consumer<GeoModel> pose) {
		super.setupAnim(pose);
		pose.accept(this);
	}

	private static GeoModel load(String name) {
		JsonObject geometry;
		try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(ProjectMagus.id("geo/" + name + ".geo.json"))) {
			geometry = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException("Could not read model " + name, e);
		}
		JsonObject description = geometry.getAsJsonObject("description");
		MeshDefinition mesh = new MeshDefinition();
		Map<String, PartDefinition> parts = new HashMap<>();
		Map<String, float[]> pivots = new HashMap<>();
		Map<String, String> parents = new HashMap<>();
		JsonArray bones = geometry.getAsJsonArray("bones");
		for (JsonElement element : bones) {
			JsonObject bone = element.getAsJsonObject();
			String id = bone.get("name").getAsString();
			String parent = bone.has("parent") ? bone.get("parent").getAsString() : null;
			float[] pivot = vector(bone, "pivot");
			float[] origin = parent == null ? new float[3] : pivots.get(parent);
			float[] turn = vector(bone, "rotation");
			CubeListBuilder cubes = CubeListBuilder.create();
			if (bone.has("cubes")) {
				for (JsonElement cubeElement : bone.getAsJsonArray("cubes")) {
					JsonObject cube = cubeElement.getAsJsonObject();
					float[] from = vector(cube, "origin");
					float[] size = vector(cube, "size");
					JsonArray uv = cube.getAsJsonArray("uv");
					float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0;
					cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt())
							.mirror(cube.has("mirror") && cube.get("mirror").getAsBoolean())
							// Blockbench measures up from the floor; Minecraft's models measure down.
							.addBox(from[0] - pivot[0], -(from[1] + size[1]) + pivot[1], from[2] - pivot[2], size[0], size[1], size[2], new CubeDeformation(inflate));
				}
			}
			PartDefinition holder = parent == null ? mesh.getRoot() : parts.get(parent);
			parts.put(id, holder.addOrReplaceChild(id, cubes, PartPose.offsetAndRotation(
					pivot[0] - origin[0], -(pivot[1] - origin[1]), pivot[2] - origin[2],
					turn[0] * Mth.DEG_TO_RAD, turn[1] * Mth.DEG_TO_RAD, turn[2] * Mth.DEG_TO_RAD)));
			pivots.put(id, pivot);
			parents.put(id, parent == null ? "" : parent);
		}
		ModelPart root = LayerDefinition.create(mesh, description.get("texture_width").getAsInt(), description.get("texture_height").getAsInt()).bakeRoot();
		Map<String, ModelPart> baked = new HashMap<>();
		for (JsonElement element : bones) {
			String id = element.getAsJsonObject().get("name").getAsString();
			String parent = parents.get(id);
			baked.put(id, (parent.isEmpty() ? root : baked.get(parent)).getChild(id));
		}
		return new GeoModel(root, baked);
	}

	private static float[] vector(JsonObject object, String key) {
		float[] out = new float[3];
		if (object.has(key)) {
			JsonArray array = object.getAsJsonArray(key);
			for (int i = 0; i < 3; i++) {
				out[i] = array.get(i).getAsFloat();
			}
		}
		return out;
	}
}
