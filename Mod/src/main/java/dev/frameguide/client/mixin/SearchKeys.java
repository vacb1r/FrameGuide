package dev.frameguide.client.mixin;

import dev.frameguide.client.FrameClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class SearchKeys {
    // Use the event's own modifier flags even if Shift is released before the next tick.
    @Inject(method="keyPress",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/KeyMapping;click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V",
            shift=At.Shift.AFTER))
    private void frameguide$afterKey(long window,int action,KeyEvent event,CallbackInfo ci){
        FrameClient.gameKey(action,event);
    }
}
