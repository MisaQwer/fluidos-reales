package dev.fluidosreales.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;

import dev.fluidosreales.particulas.Simulacion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;

/** Gotas de partículas al pie de las cascadas y cuando algo cae al agua. */
final class Salpicaduras {
    private static final int RADIO = 20, ALTURA = 12, MAX_CASCADAS = 24;
    private static final int MAX_AMBIENTE = 1500; // no quitar sitio a lo que vierte el jugador

    /** Antes del chapuzón: ¿estaba fuera del agua? y ¿a qué velocidad caía? */
    private HashMap<Integer, double[]> antes = new HashMap<>();

    private List<BlockPos> cascadas = new ArrayList<>();
    private List<BlockPos> buscando = new ArrayList<>();
    private int capa = -ALTURA;
    private BlockPos centro;

    void reiniciar() {
        antes.clear();
        cascadas = new ArrayList<>();
        buscando = new ArrayList<>();
        capa = -ALTURA;
        centro = null;
    }

    static boolean cayendo(FluidState f) {
        return !f.isEmpty() && !f.isSource() && f.getValue(BlockStateProperties.FALLING);
    }

    void tick(ClientLevel nivel, Player jugador, Simulacion sim, Random azar) {
        buscar(nivel, jugador);
        int tope = Math.min(MAX_AMBIENTE, sim.capacidad / 2);
        for (BlockPos pie : cascadas) {
            if (sim.n >= tope) break;
            FluidState f = nivel.getFluidState(pie);
            if (!cayendo(f)) continue; // la cascada ya no está
            boolean lava = f.is(FluidTags.LAVA);
            if (azar.nextFloat() > (lava ? 0.08f : 0.55f)) continue;
            gota(sim, azar, lava ? Simulacion.LAVA : Simulacion.AGUA,
                    pie.getX() + 0.5, pie.getY() + 0.2, pie.getZ() + 0.5, 0.55,
                    lava ? 0.05 : 0.09, lava ? 0.12 : 0.17);
        }
        chapuzones(nivel, jugador, sim, azar, tope);
    }

    /** Revisa una capa de bloques por tick: el pie de una cascada es agua que cae sobre algo. */
    private void buscar(ClientLevel nivel, Player jugador) {
        if (capa == -ALTURA) centro = jugador.blockPosition();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos bajo = new BlockPos.MutableBlockPos();
        for (int x = -RADIO; x <= RADIO; x++) {
            for (int z = -RADIO; z <= RADIO; z++) {
                pos.set(centro.getX() + x, centro.getY() + capa, centro.getZ() + z);
                if (!cayendo(nivel.getFluidState(pos))) continue;
                bajo.set(pos.getX(), pos.getY() - 1, pos.getZ());
                if (cayendo(nivel.getFluidState(bajo))) continue;
                buscando.add(pos.immutable());
            }
        }
        if (++capa > ALTURA) {
            capa = -ALTURA;
            BlockPos c = centro;
            buscando.sort((a, b) -> Double.compare(a.distSqr(c), b.distSqr(c)));
            cascadas = new ArrayList<>(buscando.subList(0, Math.min(MAX_CASCADAS, buscando.size())));
            buscando = new ArrayList<>();
        }
    }

    private void chapuzones(ClientLevel nivel, Player jugador, Simulacion sim, Random azar, int tope) {
        HashMap<Integer, double[]> ahora = new HashMap<>();
        for (Entity e : nivel.entitiesForRendering()) {
            if (e.distanceToSqr(jugador) > 32 * 32 || e.isSpectator()) continue;
            double caida = e.yOld - e.getY();
            boolean dentro = e.isInWater();
            ahora.put(e.getId(), new double[] {dentro ? 1 : 0, caida});
            double[] a = antes.get(e.getId());
            if (!dentro || a == null || a[0] != 0) continue;

            double fuerza = Math.max(caida, a[1]);
            if (fuerza < 0.15) continue;
            int gotas = (int) Math.min(90, fuerza * 90 * Math.max(0.6, e.getBbWidth()));
            BlockPos.MutableBlockPos sobre = new BlockPos.MutableBlockPos(e.getX(), e.getY(), e.getZ());
            for (int k = 0; k < 4 && nivel.getFluidState(sobre.above()).is(FluidTags.WATER); k++) {
                sobre.move(0, 1, 0);
            }
            double empuje = Math.min(1.0, fuerza);
            for (int i = 0; i < gotas && sim.n < tope; i++) {
                gota(sim, azar, Simulacion.AGUA, e.getX(), sobre.getY() + 1.02, e.getZ(),
                        0.3 + e.getBbWidth() * 0.6, 0.04 + 0.1 * empuje, 0.12 + 0.3 * empuje);
            }
        }
        antes = ahora;
    }

    /** Una gota en un anillo alrededor del punto, hacia fuera y hacia arriba. */
    private static void gota(Simulacion sim, Random azar, byte tipo, double x, double y, double z,
                             double radio, double fuera, double arriba) {
        double giro = azar.nextDouble() * Math.PI * 2;
        double c = Math.cos(giro), s = Math.sin(giro);
        double r = radio * (0.7 + 0.3 * azar.nextDouble());
        double v = fuera * (0.4 + 0.6 * azar.nextDouble());
        sim.gota(tipo, x + c * r, y + azar.nextDouble() * 0.1, z + s * r,
                c * v, arriba * (0.5 + 0.5 * azar.nextDouble()), s * v);
    }
}
