package dev.fluidosreales.client;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import dev.fluidosreales.Config;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;

/**
 * Se pone entre el dibujo de líquidos del juego y la malla del chunk: parte cada
 * cara en cuatro (para que las olas tengan forma) y la marca para el shader.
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
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                float s0 = i * 0.5f, s1 = s0 + 0.5f, t0 = j * 0.5f, t1 = t0 + 0.5f;
                BakedQuad trozo = new BakedQuad(
                        punto(cara, s0, t0), punto(cara, s0, t1), punto(cara, s1, t1), punto(cara, s1, t0),
                        uv(cara, s0, t0), uv(cara, s0, t1), uv(cara, s1, t1), uv(cara, s1, t0),
                        cara.direction(), cara.materialInfo());
                salida.put(capa, x, y, z, trozo, color, brillo, luz | marca);
            }
        }
    }

    // Las esquinas 0, 1, 2 y 3 están en (0,0), (0,1), (1,1) y (1,0)
    private static Vector3fc punto(BakedQuad c, float s, float t) {
        Vector3f arriba = new Vector3f(c.position0()).lerp(c.position3(), s);
        Vector3f abajo = new Vector3f(c.position1()).lerp(c.position2(), s);
        return arriba.lerp(abajo, t);
    }

    private static long uv(BakedQuad c, float s, float t) {
        float u = mezclar(mezclar(UVPair.unpackU(c.packedUV0()), UVPair.unpackU(c.packedUV3()), s),
                mezclar(UVPair.unpackU(c.packedUV1()), UVPair.unpackU(c.packedUV2()), s), t);
        float v = mezclar(mezclar(UVPair.unpackV(c.packedUV0()), UVPair.unpackV(c.packedUV3()), s),
                mezclar(UVPair.unpackV(c.packedUV1()), UVPair.unpackV(c.packedUV2()), s), t);
        return UVPair.pack(u, v);
    }

    private static float mezclar(float a, float b, float f) {
        return a + (b - a) * f;
    }
}
