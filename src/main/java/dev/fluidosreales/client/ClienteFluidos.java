package dev.fluidosreales.client;

import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLScancode;

import dev.fluidosreales.Config;
import dev.fluidosreales.particulas.Malla;
import dev.fluidosreales.particulas.Simulacion;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

/** Parte del juego: entrada, hilo de simulación y entrega de la malla al dibujo. */
public final class ClienteFluidos implements ClientModInitializer {
    private KeyMapping teclaAgua, teclaLava, teclaLimpiar;
    private final Random azar = new Random();
    private final Salpicaduras salpicaduras = new Salpicaduras();
    private final ExecutorService hilo = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Fluidos Reales");
        t.setDaemon(true);
        return t;
    });

    private Simulacion sim;
    private Future<Resultado> pendiente;
    private Resultado actual;
    private ClientLevel nivel;
    private int cubetaAgua, cubetaLava; // ticks que sigue saliendo el chorro de la cubeta

    @Override
    public void onInitializeClient() {
        teclaAgua = tecla("agua", SDLScancode.SDL_SCANCODE_G);
        teclaLava = tecla("lava", SDLScancode.SDL_SCANCODE_H);
        teclaLimpiar = tecla("limpiar", SDLScancode.SDL_SCANCODE_J);

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> Dibujo.dibujar(context, actual));

        // Las cubetas vierten partículas. Agachado, funcionan como siempre.
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!level.isClientSide() || !Config.get().cubetasConParticulas || player.isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() == Items.WATER_BUCKET) {
                cubetaAgua = 5;
                return InteractionResult.FAIL;
            }
            if (stack.getItem() == Items.LAVA_BUCKET) {
                cubetaLava = 5;
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    private static KeyMapping tecla(String nombre, int codigo) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.fluidosreales." + nombre,
                InputConstants.Type.KEYBOARD, codigo, KeyMapping.Category.MISC));
    }

    private void tick(Minecraft mc) {
        if (mc.level != nivel) {
            nivel = mc.level;
            reiniciar();
        }
        Player jugador = mc.player;
        if (nivel == null || jugador == null || mc.isPaused()) return;

        // Si el hilo sigue ocupado, el juego no espera
        if (pendiente != null) {
            if (!pendiente.isDone()) return;
            recoger();
        }

        if (sim == null) sim = new Simulacion(Config.get().maxParticulas);
        while (teclaLimpiar.consumeClick()) {
            sim.vaciar();
            actual = null;
        }
        if (teclaAgua.isDown() || cubetaAgua > 0) verter(jugador, Simulacion.AGUA);
        if (teclaLava.isDown() || cubetaLava > 0) verter(jugador, Simulacion.LAVA);
        cubetaAgua--;
        cubetaLava--;
        if (Config.get().salpicaduras) salpicaduras.tick(nivel, jugador, sim, azar);

        sim.quitarLejos(jugador.getX(), jugador.getY(), jugador.getZ(), 64);
        if (sim.n == 0) {
            actual = null;
            return;
        }

        Foto foto = Foto.capturar(nivel, sim);
        Vec3 v = jugador.getDeltaMovement();
        double[] cuerpo = jugador.isSpectator() ? null : new double[] {
                jugador.getX(), jugador.getY(), jugador.getZ(), 0.45, 1.8, v.x, v.y, v.z};
        double ox = Math.floor(jugador.getX()), oy = Math.floor(jugador.getY()), oz = Math.floor(jugador.getZ());
        double suelo = nivel.getMinY() - 2;
        Simulacion s = sim;
        pendiente = hilo.submit(() -> {
            s.paso(foto, cuerpo, suelo);
            return new Resultado(ox, oy, oz,
                    Malla.construir(s, Simulacion.AGUA, ox, oy, oz),
                    Malla.construir(s, Simulacion.LAVA, ox, oy, oz),
                    java.util.Arrays.copyOf(s.vapor, s.numVapor));
        });
    }

    private void recoger() {
        try {
            Resultado r = pendiente.get();
            r.iluminar(nivel);
            actual = r;
            for (int i = 0; i + 2 < r.vapor.length; i += 9) {
                nivel.addParticle(ParticleTypes.CLOUD, r.vapor[i], r.vapor[i + 1], r.vapor[i + 2], 0, 0.06, 0);
            }
        } catch (Exception e) {
            System.err.println("[Fluidos Reales] Error en la simulacion: " + e);
            reiniciar();
        }
        pendiente = null;
    }

    private void verter(Player jugador, byte tipo) {
        Vec3 ojos = jugador.getEyePosition();
        Vec3 mira = jugador.getLookAngle();
        // El chorro sale de la mano derecha y apunta hacia la mira, así no tapa la vista
        double giro = Math.toRadians(jugador.getYRot());
        Vec3 derecha = new Vec3(-Math.cos(giro), 0, -Math.sin(giro));
        Vec3 boca = ojos.add(mira.scale(1.1)).add(derecha.scale(0.45)).add(0, -0.35, 0);

        // Si hay un bloque en medio, el chorro nace antes de tocarlo
        Vec3 hacia = boca.subtract(ojos);
        double largo = hacia.length();
        Vec3 paso = hacia.scale(1 / largo);
        HitResult choque = nivel.clip(new ClipContext(ojos, ojos.add(paso.scale(largo + 0.6)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, jugador));
        if (choque.getType() != HitResult.Type.MISS) {
            double sitio = Math.max(0, ojos.distanceTo(choque.getLocation()) - 0.6);
            boca = ojos.add(paso.scale(Math.min(sitio, largo)));
        }

        boolean esLava = tipo == Simulacion.LAVA;
        double velocidad = esLava ? 0.3 : 0.4;
        int porTick = esLava ? 5 : 8; // lo que cabe en el chorro sin apretarse
        Vec3 v = ojos.add(mira.scale(6)).subtract(boca).normalize().scale(velocidad);
        sim.emitir(tipo, boca.x, boca.y, boca.z, v.x, v.y, v.z, porTick, azar);
    }

    private void reiniciar() {
        if (pendiente != null) pendiente.cancel(false);
        pendiente = null;
        sim = null; // una simulación nueva: el hilo viejo puede terminar con la suya
        salpicaduras.reiniciar();
        actual = null;
    }
}
