package com.zerovisual.util;

import com.zerovisual.emote.EmotePose;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;

/** The lower halves of a player's arms and legs, hinged at elbows and knees. */
public final class EmoteRig16 {
	private final ModelPartSlicer16.Joint rightArm, leftArm, rightLeg, leftLeg;
	private final ModelPartSlicer16.Joint rightSleeve, leftSleeve, rightPants, leftPants;

	public EmoteRig16(BipedEntityModel<?> model) {
		rightArm = ModelPartSlicer16.split(model.rightArm, 4);
		leftArm = ModelPartSlicer16.split(model.leftArm, 4);
		rightLeg = ModelPartSlicer16.split(model.rightLeg, 6);
		leftLeg = ModelPartSlicer16.split(model.leftLeg, 6);
		if (model instanceof PlayerEntityModel<?> player) {
			rightSleeve = ModelPartSlicer16.split(player.rightSleeve, 4);
			leftSleeve = ModelPartSlicer16.split(player.leftSleeve, 4);
			rightPants = ModelPartSlicer16.split(player.rightPants, 6);
			leftPants = ModelPartSlicer16.split(player.leftPants, 6);
		} else {
			rightSleeve = leftSleeve = rightPants = leftPants = null;
		}
	}

	public void rest() {
		bend(rightArm, rightSleeve, 0);
		bend(leftArm, leftSleeve, 0);
		bend(rightLeg, rightPants, 0);
		bend(leftLeg, leftPants, 0);
	}

	public void apply(EmotePose pose, float weight) {
		bend(rightArm, rightSleeve, pose.rElbow * weight);
		bend(leftArm, leftSleeve, pose.lElbow * weight);
		bend(rightLeg, rightPants, pose.rKnee * weight);
		bend(leftLeg, leftPants, pose.lKnee * weight);
	}

	private static void bend(ModelPartSlicer16.Joint main, ModelPartSlicer16.Joint wear, float angle) {
		if (main != null) main.bend(angle);
		if (wear != null) wear.bend(angle);
	}
}
