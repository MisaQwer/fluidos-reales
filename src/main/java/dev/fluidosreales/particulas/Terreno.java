package dev.fluidosreales.particulas;

/** Lo que la simulación necesita saber del mundo. No depende de Minecraft. */
public interface Terreno {
    /**
     * Caja sólida del bloque en coordenadas locales 0..1
     * (minX, minY, minZ, maxX, maxY, maxZ), o null si está libre.
     */
    double[] caja(int x, int y, int z);

    /** El bloque se traga las partículas (por ejemplo, agua normal del mundo). */
    boolean absorbe(int x, int y, int z);
}
