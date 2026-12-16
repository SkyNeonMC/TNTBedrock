package com.tntbedrock.mixin;

import com.tntbedrock.TntBedrockClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyHandlerMixin {
    @Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At("HEAD"), cancellable = true)
    private void tntbedrock$keyPress(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (action != 1 || event == null) {
            return;
        }
        com.tntbedrock.TntBedrockClient.LOG.info("mixin key action={} key={}", action, event.key());
        if (TntBedrockClient.handleKey(event)) {
            ci.cancel();
        }
    }
}
