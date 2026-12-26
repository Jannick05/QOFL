package qofl.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import qofl.Perspective;

@Mixin(Camera.class)
abstract class CameraMixin {
	@ModifyExpressionValue(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
	private float qofl$yaw(float original) {
		return Perspective.active ? Perspective.yaw : original;
	}

	@ModifyExpressionValue(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
	private float qofl$pitch(float original) {
		return Perspective.active ? Perspective.pitch : original;
	}
}
