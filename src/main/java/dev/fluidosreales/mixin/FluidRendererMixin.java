package dev.fluidosreales.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.fluidosreales.client.Olas;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Todo el agua y la lava del mundo pasa por aquí al armar los chunks. */
@Mixin(FluidRenderer.class)
public abstract class FluidRendererMixin {
    @ModifyVariable(method = "tesselate", at = @At("HEAD"), argsOnly = true)
    private FluidRenderer.Output fluidosreales$olas(FluidRenderer.Output salida,
                                                    @Local(argsOnly = true) FluidState estado) {
        return Olas.envolver(salida, estado);
    }
}
