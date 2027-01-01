package dev.fluidosreales.particulas;

import java.util.Arrays;
import java.util.Random;

/**
 * Fluido de partículas con "relajación de doble densidad" (Clavet et al., 2005).
 * Las coordenadas son bloques; las velocidades se guardan en bloques por subpaso.
 */
public final class Simulacion {
    public static final byte AGUA = 0;
    public static final byte LAVA = 1;

    public static final int SUBPASOS = 3;
    private static final double RADIO = 0.45;
    private static final double REPOSO = 1.5;
    private static final double RIGIDEZ = 0.35;
    private static final double RIGIDEZ_CERCA = 0.45;
    private static final double GRAVEDAD = 20.0 / (20.0 * 20.0 * SUBPASOS * SUBPASOS);
    private static final double RADIO_CHOQUE = 0.08;
    private static final double MAX_PASO = 0.18;
    private static final int MAX_VECINOS = 40;
    private static final double BOQUILLA = 0.3;

    public final int capacidad;
    public int n;
    public final double[] x, y, z, vx, vy, vz;
    public final byte[] tipo;
    private final int[] quieta;

    private final double[] px, py, pz;
    private final boolean[] muerta;
    private final int[] vecinos;
    private final int[] cuantos;

    // Rejilla espacial (tabla hash de direccionamiento abierto)
    private final long[] clave;
    private final int[] primero;
    private final int[] siguiente;
    private final int mascara;

    /** Puntos donde el agua tocó la lava en el último paso (x, y, z). */
    public final double[] vapor = new double[96];
    public int numVapor;

    public Simulacion(int capacidad) {
        this.capacidad = capacidad;
        x = new double[capacidad];
        y = new double[capacidad];
        z = new double[capacidad];
        vx = new double[capacidad];
        vy = new double[capacidad];
        vz = new double[capacidad];
        px = new double[capacidad];
        py = new double[capacidad];
        pz = new double[capacidad];
        tipo = new byte[capacidad];
        quieta = new int[capacidad];
        muerta = new boolean[capacidad];
        vecinos = new int[capacidad * MAX_VECINOS];
        cuantos = new int[capacidad];
        siguiente = new int[capacidad];
        int tam = Integer.highestOneBit(capacidad * 2 - 1) << 1;
        clave = new long[tam];
        primero = new int[tam];
        mascara = tam - 1;
    }

    public void vaciar() {
        n = 0;
        numVapor = 0;
    }

    /** Borra las partículas que quedaron lejos del jugador. */
    public void quitarLejos(double cx, double cy, double cz, double radio) {
        int w = 0;
        for (int i = 0; i < n; i++) {
            double ax = x[i] - cx, ay = y[i] - cy, az = z[i] - cz;
            if (ax * ax + ay * ay + az * az > radio * radio) continue;
            x[w] = x[i];
            y[w] = y[i];
            z[w] = z[i];
            vx[w] = vx[i];
            vy[w] = vy[i];
            vz[w] = vz[i];
            tipo[w] = tipo[i];
            quieta[w] = quieta[i];
            w++;
        }
        n = w;
    }

    /**
     * Vierte un chorro. La velocidad va en bloques por tick.
     * Si no queda sitio, desaparecen las partículas más antiguas.
     */
    public void emitir(byte t, double ox, double oy, double oz,
                       double dx, double dy, double dz, int cantidad, Random azar) {
        cantidad = Math.min(cantidad, capacidad);
        int sobran = n + cantidad - capacidad;
        if (sobran > 0) quitarPrimeras(sobran);
        double largo = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double ux = 0, uy = -1, uz = 0;
        if (largo > 1e-6) {
            ux = dx / largo;
            uy = dy / largo;
            uz = dz / largo;
        }
        // Dos ejes perpendiculares al chorro
        double ax = -uz, ay = 0, az = ux;
        if (Math.abs(uy) > 0.9) {
            ax = 0;
            ay = uz;
            az = -uy;
        }
        double m = Math.sqrt(ax * ax + ay * ay + az * az);
        ax /= m;
        ay /= m;
        az /= m;
        double bx = uy * az - uz * ay, by = uz * ax - ux * az, bz = ux * ay - uy * ax;
        for (int k = 0; k < cantidad; k++) {
            // Repartidas por el chorro para que no nazcan apretadas
            double f = (k + 0.5) / cantidad;
            double radio = BOQUILLA * Math.sqrt((k % 5 + 0.5) / 5);
            double giro = k * 2.399963;
            double c = Math.cos(giro) * radio, q = Math.sin(giro) * radio;
            x[n] = ox + dx * f + ax * c + bx * q + (azar.nextDouble() - 0.5) * 0.04;
            y[n] = oy + dy * f + ay * c + by * q + (azar.nextDouble() - 0.5) * 0.04;
            z[n] = oz + dz * f + az * c + bz * q + (azar.nextDouble() - 0.5) * 0.04;
            vx[n] = dx / SUBPASOS;
            vy[n] = dy / SUBPASOS;
            vz[n] = dz / SUBPASOS;
            tipo[n] = t;
            quieta[n] = 0;
            n++;
        }
    }

    /** Una gota suelta (salpicaduras). Si no hay sitio no sale: no borra lo vertido. */
    public void gota(byte t, double gx, double gy, double gz, double dx, double dy, double dz) {
        if (n >= capacidad) return;
        x[n] = gx;
        y[n] = gy;
        z[n] = gz;
        vx[n] = dx / SUBPASOS;
        vy[n] = dy / SUBPASOS;
        vz[n] = dz / SUBPASOS;
        tipo[n] = t;
        quieta[n] = 0;
        n++;
    }

    private void quitarPrimeras(int k) {
        System.arraycopy(x, k, x, 0, n - k);
        System.arraycopy(y, k, y, 0, n - k);
        System.arraycopy(z, k, z, 0, n - k);
        System.arraycopy(vx, k, vx, 0, n - k);
        System.arraycopy(vy, k, vy, 0, n - k);
        System.arraycopy(vz, k, vz, 0, n - k);
        System.arraycopy(tipo, k, tipo, 0, n - k);
        System.arraycopy(quieta, k, quieta, 0, n - k);
        n -= k;
    }

    /**
     * Avanza un tick.
     *
     * @param cuerpo null, o {x, y, z de los pies, radio, altura, vx, vy, vz} del jugador
     * @param suelo  por debajo de esta altura las partículas se borran
     */
    public void paso(Terreno terreno, double[] cuerpo, double suelo) {
        numVapor = 0;
        for (int s = 0; s < SUBPASOS; s++) {
            for (int i = 0; i < n; i++) vy[i] -= GRAVEDAD;
            buscarVecinos();
            viscosidad();
            for (int i = 0; i < n; i++) {
                px[i] = x[i];
                py[i] = y[i];
                pz[i] = z[i];
                x[i] += vx[i];
                y[i] += vy[i];
                z[i] += vz[i];
            }
            relajar();
            if (cuerpo != null) empujar(cuerpo);
            for (int i = 0; i < n; i++) chocar(i, terreno);
        }
        limpiar(terreno, suelo);
    }

    private static long claveDe(int cx, int cy, int cz) {
        return ((cx & 0x1FFFFFL) << 42) | ((cy & 0x1FFFFFL) << 21) | (cz & 0x1FFFFFL);
    }

    private int hueco(long k) {
        int h = (int) ((k * 0x9E3779B97F4A7C15L) >>> 32) & mascara;
        while (primero[h] >= 0 && clave[h] != k) h = (h + 1) & mascara;
        return h;
    }

    private void buscarVecinos() {
        Arrays.fill(primero, -1);
        for (int i = 0; i < n; i++) {
            long k = claveDe(celda(x[i]), celda(y[i]), celda(z[i]));
            int h = hueco(k);
            clave[h] = k;
            siguiente[i] = primero[h];
            primero[h] = i;
        }
        double r2 = RADIO * RADIO;
        for (int i = 0; i < n; i++) {
            int cx = celda(x[i]), cy = celda(y[i]), cz = celda(z[i]);
            int c = 0;
            busqueda:
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    for (int d = -1; d <= 1; d++) {
                        for (int j = primero[hueco(claveDe(cx + a, cy + b, cz + d))]; j >= 0; j = siguiente[j]) {
                            if (j == i) continue;
                            double ex = x[j] - x[i], ey = y[j] - y[i], ez = z[j] - z[i];
                            if (ex * ex + ey * ey + ez * ez < r2) {
                                vecinos[i * MAX_VECINOS + c] = j;
                                if (++c == MAX_VECINOS) break busqueda;
                            }
                        }
                    }
                }
            }
            cuantos[i] = c;
        }
    }

    private static int celda(double v) {
        return (int) Math.floor(v / RADIO);
    }

    private void viscosidad() {
        for (int i = 0; i < n; i++) {
            boolean lava = tipo[i] == LAVA;
            double lineal = lava ? 0.45 : 0.02;
            double cuadratica = lava ? 0.6 : 0.12;
            for (int k = 0; k < cuantos[i]; k++) {
                int j = vecinos[i * MAX_VECINOS + k];
                if (j < i) continue;
                double ex = x[j] - x[i], ey = y[j] - y[i], ez = z[j] - z[i];
                double r = Math.sqrt(ex * ex + ey * ey + ez * ez);
                if (r >= RADIO || r < 1e-6) continue;
                ex /= r;
                ey /= r;
                ez /= r;
                double u = ((vx[i] - vx[j]) * ex + (vy[i] - vy[j]) * ey + (vz[i] - vz[j]) * ez) / RADIO;
                if (u <= 0) continue;
                double imp = (1 - r / RADIO) * (lineal * u + cuadratica * u * u) * RADIO;
                imp = Math.min(imp, u * RADIO) * 0.5;
                vx[i] -= imp * ex;
                vy[i] -= imp * ey;
                vz[i] -= imp * ez;
                vx[j] += imp * ex;
                vy[j] += imp * ey;
                vz[j] += imp * ez;
            }
        }
    }

    private void relajar() {
        for (int i = 0; i < n; i++) {
            double rho = 0, cerca = 0;
            int base = i * MAX_VECINOS;
            for (int k = 0; k < cuantos[i]; k++) {
                int j = vecinos[base + k];
                double ex = x[j] - x[i], ey = y[j] - y[i], ez = z[j] - z[i];
                double r2 = ex * ex + ey * ey + ez * ez;
                if (r2 >= RADIO * RADIO) continue;
                double t = 1 - Math.sqrt(r2) / RADIO;
                rho += t * t;
                cerca += t * t * t;
            }
            double p = RIGIDEZ * (rho - REPOSO);
            if (p < 0) p *= 0.15; // poca cohesión: el agua salpica
            double pc = RIGIDEZ_CERCA * cerca;
            double sx = 0, sy = 0, sz = 0;
            for (int k = 0; k < cuantos[i]; k++) {
                int j = vecinos[base + k];
                double ex = x[j] - x[i], ey = y[j] - y[i], ez = z[j] - z[i];
                double r2 = ex * ex + ey * ey + ez * ez;
                if (r2 >= RADIO * RADIO || r2 < 1e-12) continue;
                double r = Math.sqrt(r2);
                double t = 1 - r / RADIO;
                double d = (p * t + pc * t * t) * RADIO * 0.25;
                d = Math.max(-0.03, Math.min(0.03, d));
                double ax = d * ex / r, ay = d * ey / r, az = d * ez / r;
                x[j] += ax;
                y[j] += ay;
                z[j] += az;
                sx -= ax;
                sy -= ay;
                sz -= az;
            }
            x[i] += sx;
            y[i] += sy;
            z[i] += sz;
        }
    }

    private void empujar(double[] c) {
        double radio = c[3], alto = c[4];
        for (int i = 0; i < n; i++) {
            double ex = x[i] - c[0], ez = z[i] - c[2];
            double r2 = ex * ex + ez * ez;
            if (r2 >= radio * radio || y[i] < c[1] || y[i] > c[1] + alto) continue;
            double r = Math.sqrt(r2);
            if (r < 1e-6) {
                ex = 1;
                ez = 0;
                r = 1;
            }
            double fuera = (radio - r) * 0.4 / r;
            x[i] += ex * fuera + c[5] * 0.6 / SUBPASOS;
            z[i] += ez * fuera + c[7] * 0.6 / SUBPASOS;
            y[i] += Math.abs(c[6]) * 0.3 / SUBPASOS;
        }
    }

    private void chocar(int i, Terreno t) {
        double mx = limitar(x[i] - px[i]), my = limitar(y[i] - py[i]), mz = limitar(z[i] - pz[i]);
        double cx = px[i], cy = py[i], cz = pz[i];

        // Si quedó dentro de un bloque (lo acaban de poner), sale por arriba
        int bx = (int) Math.floor(cx), by = (int) Math.floor(cy), bz = (int) Math.floor(cz);
        double[] dentro = t.caja(bx, by, bz);
        if (dentro != null && cx > bx + dentro[0] && cx < bx + dentro[3] && cy > by + dentro[1]
                && cy < by + dentro[4] && cz > bz + dentro[2] && cz < bz + dentro[5]) {
            cy = by + dentro[4] + RADIO_CHOQUE;
        }

        // Camino rápido: no hay ningún bloque en el recorrido
        if (libre(t, cx, cy, cz, cx + mx, cy + my, cz + mz)) {
            vx[i] = mx;
            vy[i] = my;
            vz[i] = mz;
            if (tipo[i] == LAVA) {
                vx[i] *= 0.96;
                vy[i] *= 0.98;
                vz[i] *= 0.96;
            }
            x[i] = cx + mx;
            y[i] = cy + my;
            z[i] = cz + mz;
            return;
        }

        boolean tocaSuelo = false;
        double nuevo = resolver(t, 1, cy + my, cx, cy, cz, my);
        if (nuevo != cy + my && my < 0) tocaSuelo = true;
        cy = nuevo;
        double qx = resolver(t, 0, cx + mx, cx, cy, cz, mx);
        boolean paredX = qx != cx + mx;
        cx = qx;
        double qz = resolver(t, 2, cz + mz, cx, cy, cz, mz);
        boolean paredZ = qz != cz + mz;
        cz = qz;

        double roce = tipo[i] == LAVA ? 0.82 : 0.99;
        vx[i] = paredX ? 0 : limitar(cx - px[i]) * (tocaSuelo ? roce : 1);
        vy[i] = tocaSuelo ? 0 : limitar(cy - py[i]);
        vz[i] = paredZ ? 0 : limitar(cz - pz[i]) * (tocaSuelo ? roce : 1);
        if (tipo[i] == LAVA) {
            vx[i] *= 0.96;
            vy[i] *= 0.98;
            vz[i] *= 0.96;
        }
        x[i] = cx;
        y[i] = cy;
        z[i] = cz;
    }

    private static boolean libre(Terreno t, double ax, double ay, double az, double bx, double by, double bz) {
        double r = RADIO_CHOQUE;
        int x1 = (int) Math.floor(Math.max(ax, bx) + r);
        int y1 = (int) Math.floor(Math.max(ay, by) + r);
        int z1 = (int) Math.floor(Math.max(az, bz) + r);
        for (int i = (int) Math.floor(Math.min(ax, bx) - r); i <= x1; i++) {
            for (int j = (int) Math.floor(Math.min(ay, by) - r); j <= y1; j++) {
                for (int k = (int) Math.floor(Math.min(az, bz) - r); k <= z1; k++) {
                    if (t.caja(i, j, k) != null) return false;
                }
            }
        }
        return true;
    }

    private static double limitar(double v) {
        return Math.max(-MAX_PASO, Math.min(MAX_PASO, v));
    }

    /** Mueve un eje y lo recorta contra las cajas sólidas. */
    private static double resolver(Terreno t, int eje, double destino, double cx, double cy, double cz, double mov) {
        double nx = eje == 0 ? destino : cx;
        double ny = eje == 1 ? destino : cy;
        double nz = eje == 2 ? destino : cz;
        double r = RADIO_CHOQUE, e = 1e-9;
        int x0 = (int) Math.floor(nx - r), x1 = (int) Math.floor(nx + r);
        int y0 = (int) Math.floor(ny - r), y1 = (int) Math.floor(ny + r);
        int z0 = (int) Math.floor(nz - r), z1 = (int) Math.floor(nz + r);
        double res = destino;
        for (int bx = x0; bx <= x1; bx++) {
            for (int by = y0; by <= y1; by++) {
                for (int bz = z0; bz <= z1; bz++) {
                    double[] c = t.caja(bx, by, bz);
                    if (c == null) continue;
                    double ax = eje == 0 ? res : cx;
                    double ay = eje == 1 ? res : cy;
                    double az = eje == 2 ? res : cz;
                    if (ax + r <= bx + c[0] + e || ax - r >= bx + c[3] - e) continue;
                    if (ay + r <= by + c[1] + e || ay - r >= by + c[4] - e) continue;
                    if (az + r <= bz + c[2] + e || az - r >= bz + c[5] - e) continue;
                    int b = eje == 0 ? bx : eje == 1 ? by : bz;
                    double min = b + c[eje] - r, max = b + c[eje + 3] + r;
                    if (mov > 0) res = min;
                    else if (mov < 0) res = max;
                    else res = res - min < max - res ? min : max;
                }
            }
        }
        return res;
    }

    private void limpiar(Terreno t, double suelo) {
        Arrays.fill(muerta, 0, n, false);
        // Se reutilizan los vecinos del último subpaso
        for (int i = 0; i < n; i++) {
            if (y[i] < suelo || t.absorbe((int) Math.floor(x[i]), (int) Math.floor(y[i]), (int) Math.floor(z[i]))) {
                muerta[i] = true;
                continue;
            }
            // Gotas sueltas y quietas: se evaporan a los 4 segundos
            double v2 = vx[i] * vx[i] + vy[i] * vy[i] + vz[i] * vz[i];
            quieta[i] = cuantos[i] < 2 && v2 < 1e-4 ? quieta[i] + 1 : 0;
            if (quieta[i] > 80) muerta[i] = true;
            for (int k = 0; k < cuantos[i]; k++) {
                int j = vecinos[i * MAX_VECINOS + k];
                if (tipo[j] == tipo[i] || muerta[i] || muerta[j]) continue;
                double ex = x[j] - x[i], ey = y[j] - y[i], ez = z[j] - z[i];
                if (ex * ex + ey * ey + ez * ez > 0.09) continue;
                muerta[i] = true;
                muerta[j] = true;
                if (numVapor + 3 <= vapor.length) {
                    vapor[numVapor++] = x[i];
                    vapor[numVapor++] = y[i];
                    vapor[numVapor++] = z[i];
                }
            }
        }
        int w = 0;
        for (int i = 0; i < n; i++) {
            if (muerta[i]) continue;
            x[w] = x[i];
            y[w] = y[i];
            z[w] = z[i];
            vx[w] = vx[i];
            vy[w] = vy[i];
            vz[w] = vz[i];
            tipo[w] = tipo[i];
            quieta[w] = quieta[i];
            w++;
        }
        n = w;
    }
}
