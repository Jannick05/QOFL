package qofl.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import qofl.Hearts;
import qofl.Qofl;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void qofl$readHealth(Avatar avatar, AvatarRenderState state, float delta, CallbackInfo ci) {
		state.setData(Qofl.HEALTH, avatar instanceof Player ? Hearts.of(avatar.getHealth(), avatar.getMaxHealth()) : null);
	}

	// Before popPose, so the offset for a below-name score still applies.
	@Inject(method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"))
	private void qofl$drawHealth(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		Component health = state.getData(Qofl.HEALTH);
		if (state.nameTag == null || state.nameTagAttachment == null || health == null) return;
		pose.pushPose();
		// Same placement as a vanilla name tag, then up above the name and down to 75% size.
		pose.translate(state.nameTagAttachment.x, state.nameTagAttachment.y + 0.5, state.nameTagAttachment.z);
		pose.mulPose(camera.orientation);
		pose.scale(0.025F, -0.025F, 0.025F);
		pose.translate(0, state.showExtraEars ? -12 : -2, 0);
		pose.scale(0.75F, 0.75F, 0.75F);
		FormattedCharSequence text = health.getVisualOrderText();
		float x = -Minecraft.getInstance().font.width(health) / 2.0F;
		// Like the name: faint through walls unless sneaking, but without a background.
		if (!state.isDiscrete) {
			collector.submitText(pose, x, -8, text, false, Font.DisplayMode.SEE_THROUGH, state.lightCoords, 0x80FFFFFF, 0, 0);
		}
		collector.submitText(pose, x, -8, text, false, Font.DisplayMode.NORMAL,
			state.isDiscrete ? state.lightCoords : LightTexture.lightCoordsWithEmission(state.lightCoords, 2),
			state.isDiscrete ? 0x80FFFFFF : 0xFFFFFFFF, 0, 0);
		pose.popPose();
	}
}
