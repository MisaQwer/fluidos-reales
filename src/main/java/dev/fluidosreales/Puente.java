package dev.fluidosreales;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;

/** Conecta el simulador con el mundo de Minecraft. */
public final class Puente implements Simulador.Mundo {
    private static long tickActual = -1;
    private static int usadas;

    private final ServerLevel level;
    private final BlockPos origen;
    private final Block liquido;

    private Puente(ServerLevel level, BlockPos origen, Block liquido) {
        this.level = level;
        this.origen = origen;
        this.liquido = liquido;
    }

    /** Devuelve true si el mod se encargó y vanilla no debe actuar. */
    public static boolean actualizar(Fluid fluido, ServerLevel level, BlockPos pos, BlockState estado) {
        Block bloque = estado.getBlock();
        boolean agua = bloque == Blocks.WATER;
        // Bloques inundados, algas, fluidos de otros mods: los maneja vanilla
        if (!agua && bloque != Blocks.LAVA) return false;

        Config c = Config.get();
        if (agua ? !c.aguaRealista : !c.lavaRealista) return false;

        // Límite de trabajo por tick para que no haya tirones
        long ahora = level.getGameTime();
        if (ahora != tickActual) {
            tickActual = ahora;
            usadas = 0;
        }
        if (++usadas > c.celdasPorTick) {
            level.scheduleTick(pos, fluido, 2);
            return true;
        }

        Simulador.Reglas reglas = agua
                ? new Simulador.Reglas(2, 32, c.evaporacion)
                : new Simulador.Reglas(3, 1, 0.0);
        Simulador.actualizar(new Puente(level, pos.immutable(), bloque), reglas, level.getRandom().nextInt(4));
        return true;
    }

    @Override
    public int leer(int dx, int dy, int dz) {
        BlockPos p = origen.offset(dx, dy, dz);
        if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) return Simulador.SOLIDO;
        BlockState s = level.getBlockState(p);
        Block b = s.getBlock();
        if (b == liquido) {
            int nivel = s.getValue(LiquidBlock.LEVEL);
            if (nivel == 0) return Simulador.FUENTE;
            return nivel < 8 ? 8 - nivel : Simulador.MAXIMO;
        }
        if (b == Blocks.WATER || b == Blocks.LAVA) return Simulador.OTRO_FLUIDO;
        if (s.isAir()) return 0;
        if (s.canBeReplaced() && s.getFluidState().isEmpty()) return 0;
        return Simulador.SOLIDO;
    }

    @Override
    public void escribir(int dx, int dy, int dz, int cantidad) {
        BlockPos p = origen.offset(dx, dy, dz);
        if (cantidad <= 0) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            return;
        }
        BlockState antes = level.getBlockState(p);
        // Hierba, flores, etc. sueltan su objeto
        if (antes.getBlock() != liquido && !antes.isAir()) level.destroyBlock(p, true);
        int nivel = 8 - Math.min(cantidad, Simulador.MAXIMO);
        level.setBlock(p, liquido.defaultBlockState().setValue(LiquidBlock.LEVEL, nivel), 3);
    }

    @Override
    public boolean esMasa(int dx, int dy, int dz) {
        BlockPos p = origen.offset(dx, dy, dz);
        if (!esFuente(p)) return false;
        int fuentes = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (esFuente(p.relative(d))) fuentes++;
        }
        return fuentes >= 2;
    }

    private boolean esFuente(BlockPos p) {
        // El borde de lo cargado cuenta como mar, para no vaciarlo
        if (!level.isLoaded(p)) return true;
        BlockState s = level.getBlockState(p);
        if (s.getBlock() == liquido) return s.getValue(LiquidBlock.LEVEL) == 0;
        return liquido == Blocks.WATER && s.getBlock() != Blocks.LAVA && !s.getFluidState().isEmpty();
    }

    @Override
    public void reaccionar() {
        BlockPos abajo = origen.below();
        Block nuevo;
        if (liquido == Blocks.LAVA) {
            nuevo = Blocks.STONE;
        } else {
            boolean fuente = level.getBlockState(abajo).getValue(LiquidBlock.LEVEL) == 0;
            nuevo = fuente ? Blocks.OBSIDIAN : Blocks.COBBLESTONE;
        }
        level.setBlock(abajo, nuevo.defaultBlockState(), 3);
        level.levelEvent(1501, abajo, 0);
    }

    @Override
    public boolean azar(double probabilidad) {
        return level.getRandom().nextDouble() < probabilidad;
    }
}
