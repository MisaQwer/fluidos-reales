package dev.fluidosreales;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    private static Config instancia;

    public final boolean aguaRealista;
    public final boolean lavaRealista;
    public final int celdasPorTick;
    public final double evaporacion;
    public final int maxParticulas;
    public final boolean cubetasConParticulas;
    public final boolean aspectoMundo;
    public final boolean salpicaduras;

    private Config(Properties p) {
        aguaRealista = Boolean.parseBoolean(p.getProperty("aguaRealista", "false"));
        lavaRealista = Boolean.parseBoolean(p.getProperty("lavaRealista", "false"));
        celdasPorTick = Math.max(16, (int) numero(p, "celdasPorTick", 128));
        evaporacion = Math.min(1.0, Math.max(0.0, numero(p, "evaporacion", 0.1)));
        maxParticulas = Math.max(500, Math.min(12000, (int) numero(p, "maxParticulas", 3000)));
        cubetasConParticulas = Boolean.parseBoolean(p.getProperty("cubetasConParticulas", "true"));
        aspectoMundo = Boolean.parseBoolean(p.getProperty("aspectoMundo", "true"));
        salpicaduras = Boolean.parseBoolean(p.getProperty("salpicaduras", "true"));
    }

    private static double numero(Properties p, String clave, double porDefecto) {
        try {
            return Double.parseDouble(p.getProperty(clave, "").trim());
        } catch (NumberFormatException e) {
            return porDefecto;
        }
    }

    public static synchronized Config get() {
        if (instancia != null) return instancia;
        Path archivo = FabricLoader.getInstance().getConfigDir().resolve("fluidosreales.properties");
        Properties p = new Properties();
        try {
            if (Files.exists(archivo)) {
                try (var entrada = Files.newBufferedReader(archivo)) {
                    p.load(entrada);
                }
            } else {
                Files.writeString(archivo, """
                        # Fluidos Reales. Reinicia el juego despues de cambiar algo.
                        # Particulas (agua y lava que salpican)
                        cubetasConParticulas=true
                        # Todo el agua y la lava del mundo con olas y brillo
                        aspectoMundo=true
                        # Gotas en las cascadas y al caer al agua
                        salpicaduras=true
                        # Bajalo a 1500 si tienes tirones
                        maxParticulas=3000
                        # Modo por bloques: cambia el agua y la lava normales del mundo
                        aguaRealista=false
                        lavaRealista=false
                        # Bajalo a 64 si tienes tirones
                        celdasPorTick=128
                        # 0 = los charcos finos nunca se secan
                        evaporacion=0.1
                        """);
            }
        } catch (IOException e) {
            System.err.println("[Fluidos Reales] No se pudo usar la configuracion: " + e.getMessage());
        }
        instancia = new Config(p);
        return instancia;
    }
}
