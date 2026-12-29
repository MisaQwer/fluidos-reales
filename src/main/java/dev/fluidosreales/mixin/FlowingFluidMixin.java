package dev.fluidosreales.mixin;

import dev.fluidosreales.Puente;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FlowingFluid.class)
public abstract class FlowingFluidMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void fluidosreales$tick(ServerLevel level, BlockPos pos, BlockState blockState,
                                    FluidState fluidState, CallbackInfo ci) {
        if (Puente.actualizar((Fluid) (Object) this, level, pos, blockState)) {
            ci.cancel();
        }
    }
}
