package com.sporeadds.sporeaddsmod.client.armor;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * One piece of one Biomass Armor set as a humanoid model: its boxes hang from the vanilla body parts, so they follow
 * every pose, and on top of that they breathe, beat, sway and fall off as the armor breaks (see {@link #animate}).
 */
final class BiomassArmorModel extends HumanoidModel<LivingEntity> {
    /** Ticks a piece that grows back takes to reach its full size. */
    private static final float REGROW_TICKS = 14.0F;

    private record Tracked(ModelPart part, PartPose pose, int fall, BiomassModelData.Anim anim) {
    }

    private record Path(List<String> names, int fall, BiomassModelData.Anim anim) {
    }

    /** What each wearer showed last, so pieces that come back can grow instead of popping in. */
    private static final Map<LivingEntity, float[]> REGROWTH = new WeakHashMap<>(); // stage, stage it grew from, since

    private final List<Tracked> tracked;

    private BiomassArmorModel(ModelPart root, List<Path> paths) {
        super(root);
        this.tracked = new ArrayList<>(paths.size());
        for (Path path : paths) {
            ModelPart part = root;
            for (String name : path.names()) {
                part = part.getChild(name);
            }
            tracked.add(new Tracked(part, part.storePose(), path.fall(), path.anim()));
        }
    }

    static BiomassArmorModel create(BiomassModelData data, EquipmentSlot slot) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        Map<String, PartDefinition> bones = Map.of(
                "head", bone(root, "head", 0.0F, 0.0F),
                "body", bone(root, "body", 0.0F, 0.0F),
                "right_arm", bone(root, "right_arm", -5.0F, 2.0F),
                "left_arm", bone(root, "left_arm", 5.0F, 2.0F),
                "right_leg", bone(root, "right_leg", -1.9F, 12.0F),
                "left_leg", bone(root, "left_leg", 1.9F, 12.0F));
        bone(root, "hat", 0.0F, 0.0F);

        List<Path> paths = new ArrayList<>();
        data.pieces().getOrDefault(slot, Map.of()).forEach((bone, nodes) -> {
            PartDefinition parent = bones.get(bone);
            if (parent != null) {
                add(parent, List.of(bone), new Matrix3f(), nodes, paths);
            }
        });
        ModelPart baked = LayerDefinition.create(mesh, data.textureWidth(), data.textureHeight()).bakeRoot();
        return new BiomassArmorModel(baked, paths);
    }

    private static PartDefinition bone(PartDefinition root, String name, float x, float y) {
        return root.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, 0.0F));
    }

    private static void add(PartDefinition parent, List<String> parentPath, Matrix3f parentTurn, List<BiomassModelData.Node> nodes,
                            List<Path> paths) {
        for (int i = 0; i < nodes.size(); i++) {
            BiomassModelData.Node node = nodes.get(i);
            float[] p = node.pivot();
            float[] r = node.rotation();
            Matrix3f turn = new Matrix3f(parentTurn).rotateZ(r[2]).rotateY(r[1]).rotateX(r[0]); // as ModelPart turns it
            CubeListBuilder cubes = CubeListBuilder.create();
            if (node.cube() != null) {
                box(cubes, node.cube(), turn);
            }
            String name = node.name() + "#" + i; // unique among its siblings
            PartDefinition child = parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(p[0], p[1], p[2], r[0], r[1], r[2]));
            List<String> path = new ArrayList<>(parentPath);
            path.add(name);
            if (node.fall() != 0 || node.anim() != null) {
                paths.add(new Path(path, node.fall(), node.anim()));
            }
            add(child, path, turn, node.children(), paths);
        }
    }

    /**
     * One box: texture offset u, v, corner x, y, z, size w, h, d and inflation. A flat cut-out (a size of 0) gets only
     * one face: its two faces would share one plane, be lit differently and flicker against each other. The armor render
     * type draws that one face from both sides.
     */
    private static void box(CubeListBuilder cubes, float[] c, Matrix3f turn) {
        cubes.texOffs((int) c[0], (int) c[1]);
        Direction face = c[5] == 0.0F ? Direction.WEST : c[6] == 0.0F ? Direction.DOWN : c[7] == 0.0F ? Direction.NORTH : null;
        if (face == null) {
            cubes.addBox(c[2], c[3], c[4], c[5], c[6], c[7], new CubeDeformation(c[8]));
            return;
        }
        if (turn.transform(new Vector3f(face.step())).y > 0.0F) {
            face = face.getOpposite(); // the face that looks up is the better lit one (model space is y-down)
        }
        cubes.addBox(c[2], c[3], c[4], c[5], c[6], c[7], EnumSet.of(face));
    }

    /** Which body parts this slot's piece shows, the same as vanilla armor. */
    void showOnly(EquipmentSlot slot) {
        setAllVisible(false);
        switch (slot) {
            case HEAD -> {
                head.visible = true;
                hat.visible = true;
            }
            case CHEST -> {
                body.visible = true;
                rightArm.visible = true;
                leftArm.visible = true;
            }
            case LEGS -> {
                body.visible = true;
                rightLeg.visible = true;
                leftLeg.visible = true;
            }
            case FEET -> {
                rightLeg.visible = true;
                leftLeg.visible = true;
            }
            default -> {
            }
        }
    }

    /**
     * Poses the boxes for this wearer and frame: hides what has broken off at this stage, grows back what the armor has
     * regenerated and moves everything that moves on its own.
     */
    void animate(LivingEntity entity, int stage, float limbSwing, float limbSwingAmount, float age) {
        float[] state = REGROWTH.computeIfAbsent(entity, e -> new float[]{stage, stage, -1000.0F});
        if (stage != (int) state[0]) {
            state[1] = stage < state[0] ? state[0] : stage;
            state[2] = age;
            state[0] = stage;
        }
        float grow = Mth.clamp((age - state[2]) / REGROW_TICKS, 0.0F, 1.0F);
        int grewFrom = (int) state[1];

        float time = age + (entity.getId() % 97) * 1.37F;
        float walk = Math.min(1.0F, limbSwingAmount);
        boolean water = entity.isInWater();

        for (Tracked t : tracked) {
            ModelPart part = t.part();
            part.loadPose(t.pose());
            part.xScale = 1.0F;
            part.yScale = 1.0F;
            part.zScale = 1.0F;
            int fall = t.fall();
            part.visible = fall == 0 || stage < fall;
            if (!part.visible) {
                continue;
            }
            if (t.anim() != null) {
                move(part, t.anim(), time, limbSwing, walk, water, entity.getId());
            }
            if (fall != 0 && grow < 1.0F && fall <= grewFrom) {
                float size = 1.0F - (1.0F - grow) * (1.0F - grow) * 0.85F;
                part.xScale *= size;
                part.yScale *= size;
                part.zScale *= size;
            }
        }
    }

    private static void move(ModelPart part, BiomassModelData.Anim anim, float time, float limbSwing, float walk,
                             boolean water, int id) {
        float amp = anim.amp();
        float phase = anim.phase();
        float wave = time * anim.speed() + phase;
        switch (anim.type()) {
            case "blink" -> part.visible = blinking(time, id);
            case "beat" -> {
                float x = Mth.frac(wave / Mth.TWO_PI);
                float beat = bump(x, 0.10F, 0.055F) + 0.65F * bump(x, 0.30F, 0.065F);
                scale(part, 1.0F + amp * beat);
            }
            case "pulse" -> scale(part, 1.0F + amp * (0.5F + 0.5F * Mth.sin(wave)));
            case "wobble" -> {
                float jiggle = Mth.sin(wave) + Mth.cos(limbSwing * 1.3324F) * walk * 2.0F;
                part.xScale = 1.0F + amp * jiggle;
                part.zScale = 1.0F - amp * 0.6F * jiggle;
                part.yScale = 1.0F + amp * 0.5F * Mth.sin(wave * 1.7F);
            }
            case "peristalsis" -> {
                float squeeze = Math.max(0.0F, Mth.sin(wave));
                float s = 1.0F + amp * squeeze * squeeze;
                part.xScale = s;
                part.zScale = s;
            }
            case "swing" -> {
                part.xRot += amp * Mth.sin(wave) + walk * (0.3F + 0.3F * Mth.cos(limbSwing * 0.6662F + phase));
                part.zRot += amp * 0.5F * Mth.sin(wave * 1.31F + phase);
            }
            case "wave" -> {
                float strength = 1.0F + walk * 0.9F + (water ? 0.6F : 0.0F);
                part.xRot += amp * strength * Mth.sin(wave) + walk * 0.12F;
                part.zRot += amp * 0.7F * strength * Mth.sin(wave * 0.73F + 1.7F);
            }
            case "sway" -> {
                part.zRot += amp * Mth.sin(wave);
                part.xRot += amp * 0.6F * Mth.sin(wave * 0.8F + 1.6F);
            }
            case "flap" -> part.yRot += amp * (water ? 1.8F : 1.0F) * Mth.sin(wave);
            default -> {
            }
        }
    }

    /** Closed for four ticks every few seconds; now and then twice in a row. */
    private static boolean blinking(float time, int id) {
        int period = 74 + (id % 5) * 7;
        int tick = (int) time;
        int in = tick % period;
        return in < 4 || ((tick / period) % 3 == 2 && in >= 8 && in < 12);
    }

    private static float bump(float x, float centre, float width) {
        float d = (x - centre) / width;
        return (float) Math.exp(-d * d);
    }

    private static void scale(ModelPart part, float s) {
        part.xScale = s;
        part.yScale = s;
        part.zScale = s;
    }
}
