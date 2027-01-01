package dev.fluidosreales.client;

import dev.fluidosreales.Config;

import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;

/**
 * Se pone entre el dibujo de líquidos del juego y la malla del chunk y marca las
 * caras de agua y lava para el shader. No añade geometría, así que no pesa.
 */
public final class Olas implements FluidRenderer.Output {
    // La marca va en los dos bits bajos de la luz (bloque y cielo), que aquí no se usan
    private static final int MARCA_AGUA = 0x00010001;
    private static final int MARCA_LAVA = 0x00020002;

    private final FluidRenderer.Output salida;
    private final int marca;

    private Olas(FluidRenderer.Output salida, int marca) {
        this.salida = salida;
        this.marca = marca;
    }

    public static FluidRenderer.Output envolver(FluidRenderer.Output salida, FluidState estado) {
        if (salida instanceof Olas || !Config.get().aspectoMundo) return salida;
        if (estado.is(FluidTags.WATER)) return new Olas(salida, MARCA_AGUA);
        if (estado.is(FluidTags.LAVA)) return new Olas(salida, MARCA_LAVA);
        return salida;
    }

    @Override
    public void put(ChunkSectionLayer capa, float x, float y, float z, BakedQuad cara,
                    int color, int brillo, int luz) {
        salida.put(capa, x, y, z, cara, color, brillo, luz | marca);
    }
}
