package dev.fluidosreales.client;

import java.util.HashMap;

import dev.fluidosreales.particulas.Malla;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;

/** Lo que sale de un paso de simulación, listo para dibujar. */
final class Resultado {
    final double ox, oy, oz;
    final Malla agua, lava;
    final double[] vapor;
    final long nacido = System.nanoTime();
    int[] luzAgua = new int[0];

    Resultado(double ox, double oy, double oz, Malla agua, Malla lava, double[] vapor) {
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.agua = agua;
        this.lava = lava;
        this.vapor = vapor;
    }

    /** Luz del mundo para cada vértice del agua (se llama en el hilo del juego). */
    void iluminar(Level level) {
        HashMap<Long, Integer> cache = new HashMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        luzAgua = new int[agua.nv];
        for (int v = 0; v < agua.nv; v++) {
            int x = (int) Math.floor(ox + agua.pos[3 * v] + agua.nor[3 * v] * 0.15);
            int y = (int) Math.floor(oy + agua.pos[3 * v + 1] + agua.nor[3 * v + 1] * 0.15);
            int z = (int) Math.floor(oz + agua.pos[3 * v + 2] + agua.nor[3 * v + 2] * 0.15);
            pos.set(x, y, z);
            luzAgua[v] = cache.computeIfAbsent(pos.asLong(), k ->
                    (level.getBrightness(LightLayer.BLOCK, pos) << 4) | (level.getBrightness(LightLayer.SKY, pos) << 20));
        }
    }
}
