package qofl.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import qofl.Perspective;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
	@WrapWithCondition(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
	private boolean qofl$turnCameraInstead(LocalPlayer player, double dx, double dy) {
		if (Perspective.active) Perspective.turn(dx, dy);
		return !Perspective.active;
	}
}
