package dev.fluidosreales.client;

import java.util.HashMap;
import java.util.HashSet;

import dev.fluidosreales.particulas.Simulacion;
import dev.fluidosreales.particulas.Terreno;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Copia de los bloques cercanos a las partículas. Se toma en el hilo del juego
 * para que el hilo de simulación no toque el mundo.
 */
final class Foto implements Terreno {
    private static final double[] LIBRE = new double[0];
    private static final double[] AGUA_DEL_MUNDO = new double[0];
    private static final double[] LLENO = {0, 0, 0, 1, 1, 1};

    private final HashMap<Long, double[]> cajas = new HashMap<>();

    static Foto capturar(Level level, Simulacion s) {
        Foto f = new Foto();
        HashSet<Long> centros = new HashSet<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < s.n; i++) {
            int x = (int) Math.floor(s.x[i]), y = (int) Math.floor(s.y[i]), z = (int) Math.floor(s.z[i]);
            if (!centros.add(clave(x, y, z))) continue;
            for (int a = -1; a <= 1; a++) {
                for (int b = -2; b <= 1; b++) {
                    for (int c = -1; c <= 1; c++) {
                        long k = clave(x + a, y + b, z + c);
                        if (!f.cajas.containsKey(k)) f.cajas.put(k, leer(level, pos.set(x + a, y + b, z + c)));
                    }
                }
            }
        }
        return f;
    }

    private static double[] leer(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return LLENO;
        BlockState estado = level.getBlockState(pos);
        Block bloque = estado.getBlock();
        if (bloque == Blocks.WATER || bloque == Blocks.LAVA) {
            // Las gotas atraviesan las cascadas; el resto del agua las absorbe
            return Salpicaduras.cayendo(estado.getFluidState()) ? LIBRE : AGUA_DEL_MUNDO;
        }
        if (estado.isAir()) return LIBRE;
        VoxelShape forma = estado.getCollisionShape(level, pos);
        if (forma.isEmpty()) return LIBRE;
        AABB c = forma.bounds();
        return new double[] {c.minX, c.minY, c.minZ, c.maxX, Math.min(1, c.maxY), c.maxZ};
    }

    private static long clave(int x, int y, int z) {
        return ((x & 0x3FFFFFFL) << 38) | ((z & 0x3FFFFFFL) << 12) | (y & 0xFFFL);
    }

    @Override
    public double[] caja(int x, int y, int z) {
        double[] c = cajas.get(clave(x, y, z));
        return c == null || c.length == 0 ? null : c;
    }

    @Override
    public boolean absorbe(int x, int y, int z) {
        return cajas.get(clave(x, y, z)) == AGUA_DEL_MUNDO;
    }
}
