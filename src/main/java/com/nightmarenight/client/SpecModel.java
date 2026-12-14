package com.nightmarenight.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Builds a model from assets/nightmarenight/models_spec/&lt;id&gt;.json
 * (parts listed parents-first, boxes in model pixels, feet at y = 24).
 */
public final class SpecModel {
    private SpecModel() {}

    private static float f(JsonArray a, int i) {
        return a.get(i).getAsFloat();
    }

    public static LayerDefinition layer(String id) {
        String path = "/assets/nightmarenight/models_spec/" + id + ".json";
        try (InputStream in = SpecModel.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing model spec " + path);
            JsonObject spec = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();

            MeshDefinition mesh = new MeshDefinition();
            Map<String, PartDefinition> parts = new HashMap<>();
            parts.put("root", mesh.getRoot());

            for (JsonElement pe : spec.getAsJsonArray("parts")) {
                JsonObject p = pe.getAsJsonObject();
                String name = p.get("name").getAsString();
                String parent = p.has("parent") && !p.get("parent").isJsonNull() ? p.get("parent").getAsString() : "root";
                JsonArray pivot = p.getAsJsonArray("pivot");
                JsonArray rot = p.has("rot") ? p.getAsJsonArray("rot") : null;

                CubeListBuilder cubes = CubeListBuilder.create();
                for (JsonElement be : p.getAsJsonArray("boxes")) {
                    JsonObject b = be.getAsJsonObject();
                    JsonArray uv = b.getAsJsonArray("uv");
                    JsonArray from = b.getAsJsonArray("from");
                    JsonArray size = b.getAsJsonArray("size");
                    float grow = b.has("grow") ? b.get("grow").getAsFloat() : 0f;
                    cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt())
                            .addBox(f(from, 0), f(from, 1), f(from, 2), f(size, 0), f(size, 1), f(size, 2),
                                    new CubeDeformation(grow));
                }

                float rx = rot == null ? 0f : (float) Math.toRadians(f(rot, 0));
                float ry = rot == null ? 0f : (float) Math.toRadians(f(rot, 1));
                float rz = rot == null ? 0f : (float) Math.toRadians(f(rot, 2));
                PartPose pose = PartPose.offsetAndRotation(f(pivot, 0), f(pivot, 1), f(pivot, 2), rx, ry, rz);

                PartDefinition def = parts.get(parent).addOrReplaceChild(name, cubes, pose);
                parts.put(name, def);
            }
            return LayerDefinition.create(mesh, spec.get("texW").getAsInt(), spec.get("texH").getAsInt());
        } catch (Exception e) {
            throw new RuntimeException("Could not build model " + id, e);
        }
    }
}
