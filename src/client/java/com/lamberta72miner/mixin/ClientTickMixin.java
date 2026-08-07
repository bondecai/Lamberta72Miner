package com.lamberta72miner.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class ClientTickMixin {
	@Inject(at = @At("HEAD"), method = "tick")
	private void onTick(CallbackInfo info) {
		// Reserved for future use. Main tick logic is handled via Fabric's ClientTickEvents API.
	}
}
