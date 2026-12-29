package dev.fluidosreales;

/**
 * Fluido con volumen finito. No depende de Minecraft, así se puede probar aparte.
 * Cada celda guarda de 1 a 7 niveles; 8 significa bloque fuente.
 */
public final class Simulador {
    public static final int SOLIDO = -1;
    public static final int OTRO_FLUIDO = -2;
    public static final int MAXIMO = 7;
    public static final int FUENTE = 8;

    private static final int[][] LADOS = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};

    /** Coordenadas relativas a la celda que se está actualizando. */
    public interface Mundo {
        int leer(int dx, int dy, int dz);

        void escribir(int dx, int dy, int dz, int cantidad);

        /** Fuente con al menos 2 fuentes al lado: mar, río o lago. */
        boolean esMasa(int dx, int dy, int dz);

        /** El fluido toca al otro fluido por debajo (piedra, obsidiana...). */
        void reaccionar();

        boolean azar(double probabilidad);
    }

    /**
     * @param diferenciaMinima desnivel necesario para pasar a un lado (más alto = más espeso)
     * @param pasoMaximo       niveles que se mueven como mucho por actualización
     * @param evaporacion      probabilidad de que un charco muy fino desaparezca
     */
    public record Reglas(int diferenciaMinima, int pasoMaximo, double evaporacion) {
    }

    public static void actualizar(Mundo m, Reglas r, int giro) {
        int aqui = m.leer(0, 0, 0);
        if (aqui <= 0) return;

        if (aqui == FUENTE && m.esMasa(0, 0, 0)) {
            alimentar(m, r, giro);
            return;
        }

        int abajo = m.leer(0, -1, 0);
        if (abajo == OTRO_FLUIDO) {
            m.reaccionar();
            m.escribir(0, 0, 0, Math.min(MAXIMO, aqui - 1));
            return;
        }
        // Lo que cae sobre el mar se une a él
        if (abajo == FUENTE && m.esMasa(0, -1, 0)) {
            m.escribir(0, 0, 0, 0);
            return;
        }
        // 1. Gravedad
        if (cabe(abajo)) {
            int pasa = Math.min(aqui, MAXIMO - abajo);
            m.escribir(0, -1, 0, abajo + pasa);
            m.escribir(0, 0, 0, aqui - pasa);
            return;
        }
        // 2. Buscar un borde por donde caer
        for (int i = 0; i < 4; i++) {
            int[] d = LADOS[(i + giro) & 3];
            if (m.leer(d[0], 0, d[1]) == 0 && cabe(m.leer(d[0], -1, d[1]))) {
                int pasa = Math.min(aqui, MAXIMO);
                m.escribir(d[0], 0, d[1], pasa);
                m.escribir(0, 0, 0, aqui - pasa);
                return;
            }
        }
        // 3. Nivelarse hacia los lados conservando el volumen
        int[] antes = new int[4];
        int[] lado = new int[4];
        for (int i = 0; i < 4; i++) {
            antes[i] = lado[i] = m.leer(LADOS[i][0], 0, LADOS[i][1]);
        }
        int queda = aqui;
        int movidos = 0;
        while (movidos < r.pasoMaximo()) {
            int menor = -1;
            for (int j = 0; j < 4; j++) {
                int i = (j + giro) & 3;
                if (lado[i] >= 0 && (menor < 0 || lado[i] < lado[menor])) menor = i;
            }
            if (menor < 0 || queda - lado[menor] < r.diferenciaMinima()) break;
            lado[menor]++;
            queda--;
            movidos++;
        }
        if (movidos > 0) {
            for (int i = 0; i < 4; i++) {
                if (lado[i] != antes[i]) m.escribir(LADOS[i][0], 0, LADOS[i][1], lado[i]);
            }
            m.escribir(0, 0, 0, queda);
            return;
        }
        // 4. Evaporación de charcos muy finos y aislados
        if (aqui == 1 && r.evaporacion() > 0 && m.leer(0, 1, 0) <= 0
                && lado[0] < 2 && lado[1] < 2 && lado[2] < 2 && lado[3] < 2
                && m.azar(r.evaporacion())) {
            m.escribir(0, 0, 0, 0);
        }
    }

    /** Las masas de agua no se gastan: llenan lo que tienen debajo y al lado. */
    private static void alimentar(Mundo m, Reglas r, int giro) {
        int abajo = m.leer(0, -1, 0);
        if (abajo == OTRO_FLUIDO) {
            m.reaccionar();
            return;
        }
        if (cabe(abajo)) m.escribir(0, -1, 0, Math.min(MAXIMO, abajo + r.pasoMaximo()));
        int tope = Math.min(MAXIMO, FUENTE - r.diferenciaMinima() + 1);
        for (int i = 0; i < 4; i++) {
            int[] d = LADOS[(i + giro) & 3];
            int n = m.leer(d[0], 0, d[1]);
            if (n < 0) continue;
            int nuevo = Math.min(tope, n + r.pasoMaximo());
            if (nuevo > n) m.escribir(d[0], 0, d[1], nuevo);
        }
    }

    private static boolean cabe(int cantidad) {
        return cantidad >= 0 && cantidad < MAXIMO;
    }
}
