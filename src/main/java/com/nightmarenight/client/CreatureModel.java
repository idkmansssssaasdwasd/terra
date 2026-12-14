package com.nightmarenight.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * One generic model for every creature. It animates whichever of these root parts exist:
 * head, right_arm, left_arm, right_leg, left_leg, leg_fr, leg_fl, leg_br, leg_bl, right_wing, left_wing, tail.
 */
public class CreatureModel extends EntityModel<CreatureRenderState> {
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart legFr;
    private final ModelPart legFl;
    private final ModelPart legBr;
    private final ModelPart legBl;
    private final ModelPart rightWing;
    private final ModelPart leftWing;
    private final ModelPart tail;

    public CreatureModel(ModelPart root) {
        super(root);
        this.head = part(root, "head");
        this.rightArm = part(root, "right_arm");
        this.leftArm = part(root, "left_arm");
        this.rightLeg = part(root, "right_leg");
        this.leftLeg = part(root, "left_leg");
        this.legFr = part(root, "leg_fr");
        this.legFl = part(root, "leg_fl");
        this.legBr = part(root, "leg_br");
        this.legBl = part(root, "leg_bl");
        this.rightWing = part(root, "right_wing");
        this.leftWing = part(root, "left_wing");
        this.tail = part(root, "tail");
    }

    private static ModelPart part(ModelPart root, String name) {
        return root.hasChild(name) ? root.getChild(name) : null;
    }

    @Override
    public void setupAnim(CreatureRenderState state) {
        super.setupAnim(state);

        float swing = state.walkAnimationPos;
        float amp = state.walkAnimationSpeed;
        float t = state.ageInTicks;
        float a = Mth.cos(swing * 0.6662f) * amp;
        float b = Mth.cos(swing * 0.6662f + Mth.PI) * amp;

        if (head != null) {
            head.xRot += state.xRot * Mth.DEG_TO_RAD;
            head.yRot += state.yRot * Mth.DEG_TO_RAD;
        }

        // two-legged
        if (rightArm != null) {
            rightArm.xRot += b * 1.2f;
            rightArm.zRot += Mth.cos(t * 0.09f) * 0.05f + 0.05f;
        }
        if (leftArm != null) {
            leftArm.xRot += a * 1.2f;
            leftArm.zRot -= Mth.cos(t * 0.09f) * 0.05f + 0.05f;
        }
        if (rightLeg != null) rightLeg.xRot += a * 1.4f;
        if (leftLeg != null) leftLeg.xRot += b * 1.4f;

        // four-legged (diagonal pairs)
        if (legFr != null) legFr.xRot += a * 1.4f;
        if (legBl != null) legBl.xRot += a * 1.4f;
        if (legFl != null) legFl.xRot += b * 1.4f;
        if (legBr != null) legBr.xRot += b * 1.4f;

        // wings flap, tail sways
        float flap = Mth.sin(t * 0.3f) * 0.6f;
        if (rightWing != null) rightWing.zRot += -0.35f - flap;
        if (leftWing != null) leftWing.zRot += 0.35f + flap;
        if (tail != null) tail.yRot += Mth.sin(t * 0.1f + swing * 0.3f) * 0.4f;
    }
}
