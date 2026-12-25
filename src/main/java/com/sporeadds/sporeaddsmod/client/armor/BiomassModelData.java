package com.sporeadds.sporeaddsmod.client.armor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sporeadds.sporeaddsmod.armor.BiomassSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.EquipmentSlot;

import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One armor set's model (assets/sporeadd/armor_models/&lt;set&gt;.json): boxes per piece and body part, each with the
 * break stage it falls off at and its idle animation, plus where drops fall from.
 */
record BiomassModelData(int textureWidth, int textureHeight, boolean glow,
                        Map<EquipmentSlot, Map<String, List<Node>>> pieces, Map<EquipmentSlot, List<Drip>> drips) {

    record Anim(String type, float amp, float speed, float phase) {
    }

    /** cube: u, v, x, y, z, width, height, depth, inflate (null for a pivot). fall: hidden from this stage (0 = never). */
    record Node(String name, float[] pivot, float[] rotation, float[] cube, int fall, Anim anim, List<Node> children) {
    }

    record Drip(String bone, float x, float y, float z) {
    }

    private static final Map<String, EquipmentSlot> PIECES = Map.of("helmet", EquipmentSlot.HEAD, "chestplate", EquipmentSlot.CHEST,
            "leggings", EquipmentSlot.LEGS, "boots", EquipmentSlot.FEET);

    static Optional<BiomassModelData> load(ResourceManager manager, BiomassSet set) {
        ResourceLocation path = ResourceLocation.fromNamespaceAndPath("sporeadd", "armor_models/" + set.id() + ".json");
        Optional<Resource> resource = manager.getResource(path);
        if (resource.isEmpty()) {
            return Optional.empty();
        }
        try (Reader reader = resource.get().openAsReader()) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray texture = json.getAsJsonArray("texture");
            Map<EquipmentSlot, Map<String, List<Node>>> pieces = new EnumMap<>(EquipmentSlot.class);
            for (Map.Entry<String, JsonElement> piece : json.getAsJsonObject("pieces").entrySet()) {
                Map<String, List<Node>> bones = new LinkedHashMap<>();
                for (Map.Entry<String, JsonElement> bone : piece.getValue().getAsJsonObject().entrySet()) {
                    bones.put(bone.getKey(), nodes(bone.getValue().getAsJsonArray()));
                }
                pieces.put(PIECES.get(piece.getKey()), bones);
            }
            Map<EquipmentSlot, List<Drip>> drips = new EnumMap<>(EquipmentSlot.class);
            for (Map.Entry<String, JsonElement> piece : json.getAsJsonObject("drips").entrySet()) {
                List<Drip> points = new ArrayList<>();
                for (JsonElement element : piece.getValue().getAsJsonArray()) {
                    JsonArray point = element.getAsJsonArray();
                    points.add(new Drip(point.get(0).getAsString(), point.get(1).getAsFloat(), point.get(2).getAsFloat(), point.get(3).getAsFloat()));
                }
                drips.put(PIECES.get(piece.getKey()), points);
            }
            return Optional.of(new BiomassModelData(texture.get(0).getAsInt(), texture.get(1).getAsInt(),
                    json.get("glow").getAsBoolean(), pieces, drips));
        } catch (Exception e) {
            com.mojang.logging.LogUtils.getLogger().error("SporeAdds: could not read armor model {}", path, e);
            return Optional.empty();
        }
    }

    private static List<Node> nodes(JsonArray array) {
        List<Node> out = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            JsonObject node = element.getAsJsonObject();
            Anim anim = null;
            if (node.has("a")) {
                JsonArray a = node.getAsJsonArray("a");
                anim = new Anim(a.get(0).getAsString(), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.get(3).getAsFloat());
            }
            out.add(new Node(node.get("n").getAsString(), floats(node.getAsJsonArray("p")), floats(node.getAsJsonArray("r")),
                    node.has("c") ? floats(node.getAsJsonArray("c")) : null, node.has("f") ? node.get("f").getAsInt() : 0,
                    anim, node.has("k") ? nodes(node.getAsJsonArray("k")) : List.of()));
        }
        return out;
    }

    private static float[] floats(JsonArray array) {
        float[] out = new float[array.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = array.get(i).getAsFloat();
        }
        return out;
    }
}
