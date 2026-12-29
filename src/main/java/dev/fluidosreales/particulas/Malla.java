package dev.fluidosreales.particulas;

import java.util.HashMap;

/** Superficie lisa alrededor de las partículas (método "surface nets"). */
public final class Malla {
    private static final double PASO = 0.2;   // separación de la rejilla, en bloques
    private static final double NUCLEO = 0.4; // alcance de cada partícula
    private static final float ISO = 0.5f;

    public int nv, nq;
    public float[] pos = new float[3 * 1024];
    public float[] vel = new float[3 * 1024]; // bloques por tick
    public float[] nor;
    public int[] quad = new int[4 * 1024];

    private static final class Ladrillo {
        final float[] d = new float[512], vx = new float[512], vy = new float[512], vz = new float[512];
        final int[] vertice = new int[512]; // índice + 1 del vértice de cada celda
        final int bx, by, bz;

        Ladrillo(int bx, int by, int bz) {
            this.bx = bx;
            this.by = by;
            this.bz = bz;
        }
    }

    private final HashMap<Long, Ladrillo> ladrillos = new HashMap<>();
    // Pequeña caché para no buscar una y otra vez los mismos ladrillos
    private final long[] claveCache = new long[64];
    private final Ladrillo[] cache = new Ladrillo[64];

    private Malla() {
    }

    /** Coordenadas de salida relativas a (ox, oy, oz). */
    public static Malla construir(Simulacion s, byte tipo, double ox, double oy, double oz) {
        Malla m = new Malla();
        for (int i = 0; i < s.n; i++) {
            if (s.tipo[i] != tipo) continue;
            m.salpicar(s.x[i] - ox, s.y[i] - oy, s.z[i] - oz,
                    (float) (s.vx[i] * Simulacion.SUBPASOS),
                    (float) (s.vy[i] * Simulacion.SUBPASOS),
                    (float) (s.vz[i] * Simulacion.SUBPASOS));
        }
        m.extraer();
        m.suavizar();
        m.normales();
        return m;
    }

    private static long clave(int a, int b, int c) {
        return ((a & 0x1FFFFFL) << 42) | ((b & 0x1FFFFFL) << 21) | (c & 0x1FFFFFL);
    }

    private Ladrillo ladrillo(int bx, int by, int bz, boolean crear) {
        int h = (bx & 3) | ((by & 3) << 2) | ((bz & 3) << 4);
        long k = clave(bx, by, bz);
        Ladrillo l = cache[h];
        if (l != null && claveCache[h] == k) return l;
        l = ladrillos.get(k);
        if (l == null && crear) {
            l = new Ladrillo(bx, by, bz);
            ladrillos.put(k, l);
        }
        if (l != null) {
            cache[h] = l;
            claveCache[h] = k;
        }
        return l;
    }

    private void salpicar(double x, double y, double z, float vx, float vy, float vz) {
        double r = NUCLEO / PASO;
        double gx = x / PASO, gy = y / PASO, gz = z / PASO;
        // Un nodo extra por abajo para que no falten caras
        int x0 = (int) Math.ceil(gx - r) - 1, x1 = (int) Math.floor(gx + r);
        int y0 = (int) Math.ceil(gy - r) - 1, y1 = (int) Math.floor(gy + r);
        int z0 = (int) Math.ceil(gz - r) - 1, z1 = (int) Math.floor(gz + r);
        float inv = (float) (1 / (r * r));
        for (int i = x0; i <= x1; i++) {
            float dx = (float) (i - gx);
            for (int j = y0; j <= y1; j++) {
                float dy = (float) (j - gy);
                for (int k = z0; k <= z1; k++) {
                    float dz = (float) (k - gz);
                    Ladrillo l = ladrillo(i >> 3, j >> 3, k >> 3, true);
                    float q = 1 - (dx * dx + dy * dy + dz * dz) * inv;
                    if (q <= 0) continue;
                    float w = q * q * q;
                    int n = ((i & 7) << 6) | ((j & 7) << 3) | (k & 7);
                    l.d[n] += w;
                    l.vx[n] += w * vx;
                    l.vy[n] += w * vy;
                    l.vz[n] += w * vz;
                }
            }
        }
    }

    private float densidad(int i, int j, int k) {
        Ladrillo l = ladrillo(i >> 3, j >> 3, k >> 3, false);
        return l == null ? 0 : l.d[((i & 7) << 6) | ((j & 7) << 3) | (k & 7)];
    }

    private void extraer() {
        for (Ladrillo l : ladrillos.values().toArray(new Ladrillo[0])) {
            for (int n = 0; n < 512; n++) {
                int i = (l.bx << 3) + (n >> 6), j = (l.by << 3) + ((n >> 3) & 7), k = (l.bz << 3) + (n & 7);
                boolean a = l.d[n] > ISO;
                boolean bx = (n >> 6) < 7 ? l.d[n + 64] > ISO : densidad(i + 1, j, k) > ISO;
                boolean by = ((n >> 3) & 7) < 7 ? l.d[n + 8] > ISO : densidad(i, j + 1, k) > ISO;
                boolean bz = (n & 7) < 7 ? l.d[n + 1] > ISO : densidad(i, j, k + 1) > ISO;
                if (a != bx) {
                    cara(a, vertice(i, j - 1, k - 1), vertice(i, j, k - 1), vertice(i, j, k), vertice(i, j - 1, k));
                }
                if (a != by) {
                    cara(a, vertice(i - 1, j, k - 1), vertice(i - 1, j, k), vertice(i, j, k), vertice(i, j, k - 1));
                }
                if (a != bz) {
                    cara(a, vertice(i - 1, j - 1, k), vertice(i, j - 1, k), vertice(i, j, k), vertice(i - 1, j, k));
                }
            }
        }
    }

    private void cara(boolean directa, int a, int b, int c, int d) {
        if (4 * nq + 4 > quad.length) quad = java.util.Arrays.copyOf(quad, quad.length * 2);
        int o = 4 * nq++;
        quad[o] = directa ? a : d;
        quad[o + 1] = directa ? b : c;
        quad[o + 2] = directa ? c : b;
        quad[o + 3] = directa ? d : a;
    }

    private int vertice(int i, int j, int k) {
        Ladrillo celda = ladrillo(i >> 3, j >> 3, k >> 3, true);
        int indice = ((i & 7) << 6) | ((j & 7) << 3) | (k & 7);
        if (celda.vertice[indice] != 0) return celda.vertice[indice] - 1;

        float[] d = new float[8];
        float sd = 0, svx = 0, svy = 0, svz = 0;
        for (int c = 0; c < 8; c++) {
            int a = i + (c >> 2), b = j + ((c >> 1) & 1), e = k + (c & 1);
            Ladrillo l = ladrillo(a >> 3, b >> 3, e >> 3, false);
            if (l == null) continue;
            int n = ((a & 7) << 6) | ((b & 7) << 3) | (e & 7);
            d[c] = l.d[n];
            sd += l.d[n];
            svx += l.vx[n];
            svy += l.vy[n];
            svz += l.vz[n];
        }
        // Promedio de los cruces de la superficie con las 12 aristas
        float ax = 0, ay = 0, az = 0;
        int cruces = 0;
        for (int c = 0; c < 8; c++) {
            for (int eje = 4; eje > 0; eje >>= 1) {
                if ((c & eje) != 0) continue;
                int o = c | eje;
                if ((d[c] > ISO) == (d[o] > ISO)) continue;
                float t = (ISO - d[c]) / (d[o] - d[c]);
                ax += (c >> 2) + (eje == 4 ? t : 0);
                ay += ((c >> 1) & 1) + (eje == 2 ? t : 0);
                az += (c & 1) + (eje == 1 ? t : 0);
                cruces++;
            }
        }
        if (cruces == 0) {
            ax = ay = az = 0.5f;
            cruces = 1;
        }
        if (3 * nv + 3 > pos.length) {
            pos = java.util.Arrays.copyOf(pos, pos.length * 2);
            vel = java.util.Arrays.copyOf(vel, vel.length * 2);
        }
        pos[3 * nv] = (float) ((i + ax / cruces) * PASO);
        pos[3 * nv + 1] = (float) ((j + ay / cruces) * PASO);
        pos[3 * nv + 2] = (float) ((k + az / cruces) * PASO);
        float inv = sd > 0 ? 1 / sd : 0;
        vel[3 * nv] = svx * inv;
        vel[3 * nv + 1] = svy * inv;
        vel[3 * nv + 2] = svz * inv;
        celda.vertice[indice] = nv + 1;
        return nv++;
    }

    private void suavizar() {
        float[] suma = new float[3 * nv];
        int[] veces = new int[nv];
        for (int q = 0; q < nq; q++) {
            for (int e = 0; e < 4; e++) {
                int a = quad[4 * q + e], b = quad[4 * q + ((e + 1) & 3)];
                for (int c = 0; c < 3; c++) {
                    suma[3 * a + c] += pos[3 * b + c];
                    suma[3 * b + c] += pos[3 * a + c];
                }
                veces[a]++;
                veces[b]++;
            }
        }
        for (int v = 0; v < nv; v++) {
            if (veces[v] == 0) continue;
            for (int c = 0; c < 3; c++) {
                pos[3 * v + c] = pos[3 * v + c] * 0.4f + suma[3 * v + c] / veces[v] * 0.6f;
            }
        }
    }

    private void normales() {
        nor = new float[3 * nv];
        for (int q = 0; q < nq; q++) {
            int a = quad[4 * q], b = quad[4 * q + 1], c = quad[4 * q + 2], d = quad[4 * q + 3];
            // Producto cruz de las diagonales
            float ux = pos[3 * c] - pos[3 * a], uy = pos[3 * c + 1] - pos[3 * a + 1], uz = pos[3 * c + 2] - pos[3 * a + 2];
            float vx = pos[3 * d] - pos[3 * b], vy = pos[3 * d + 1] - pos[3 * b + 1], vz = pos[3 * d + 2] - pos[3 * b + 2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            for (int v : new int[] {a, b, c, d}) {
                nor[3 * v] += nx;
                nor[3 * v + 1] += ny;
                nor[3 * v + 2] += nz;
            }
        }
        for (int v = 0; v < nv; v++) {
            float l = (float) Math.sqrt(nor[3 * v] * nor[3 * v] + nor[3 * v + 1] * nor[3 * v + 1]
                    + nor[3 * v + 2] * nor[3 * v + 2]);
            if (l < 1e-9f) {
                nor[3 * v + 1] = 1;
                continue;
            }
            nor[3 * v] /= l;
            nor[3 * v + 1] /= l;
            nor[3 * v + 2] /= l;
        }
    }
}
