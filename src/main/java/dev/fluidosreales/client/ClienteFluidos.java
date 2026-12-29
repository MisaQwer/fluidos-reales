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
        boolean esLava = tipo == Simulacion.LAVA;
        double velocidad = esLava ? 0.25 : 0.4;
        int porTick = esLava ? 5 : 8; // lo que cabe en el chorro sin apretarse
        sim.emitir(tipo, ojos.x + mira.x * 1.3, ojos.y + mira.y * 1.3 - 0.35, ojos.z + mira.z * 1.3,
                mira.x * velocidad, mira.y * velocidad, mira.z * velocidad, porTick, azar);
    }

    private void reiniciar() {
        if (pendiente != null) pendiente.cancel(false);
        pendiente = null;
        sim = null; // una simulación nueva: el hilo viejo puede terminar con la suya
        actual = null;
    }
}
