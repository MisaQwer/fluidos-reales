package dev.fluidosreales.prueba;

import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.sdl.SDLScancode;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Arranca el juego, vierte agua y lava y toma capturas. */
public class PruebaJuego implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext mundo = context.worldBuilder().create()) {
            var servidor = mundo.getServer();
            servidor.runCommand("time set noon");
            servidor.runCommand("gamemode creative @a");
            // Pileta de piedra frente al jugador y un pilar para mirar desde arriba
            servidor.runCommand("fill -4 -60 2 4 -59 2 minecraft:stone_bricks");
            servidor.runCommand("fill -4 -60 9 4 -59 9 minecraft:stone_bricks");
            servidor.runCommand("fill -4 -60 3 -4 -59 8 minecraft:stone_bricks");
            servidor.runCommand("fill 4 -60 3 4 -59 8 minecraft:stone_bricks");
            servidor.runCommand("fill 0 -60 0 0 -58 0 minecraft:stone_bricks");
            servidor.runCommand("tp @a 0.5 -57 0.5 0 36");
            mundo.getConnection().waitForChunksRender();
            context.waitTicks(20);

            context.getInput().holdKeyFor(SDLScancode.SDL_SCANCODE_G, 70);
            context.takeScreenshot("1-vertiendo");
            context.waitTicks(100);
            context.takeScreenshot("2-reposo");

            context.getInput().pressKey(SDLScancode.SDL_SCANCODE_J);
            context.waitTicks(5);
            context.getInput().holdKeyFor(SDLScancode.SDL_SCANCODE_H, 45);
            context.waitTicks(30);
            context.takeScreenshot("3-lava");

            // La cubeta vierte partículas y no coloca el bloque
            context.getInput().pressKey(SDLScancode.SDL_SCANCODE_J);
            servidor.runCommand("give @a minecraft:water_bucket");
            context.waitTicks(10);
            context.getInput().holdMouseFor(InputConstants.MOUSE_BUTTON_RIGHT, 30);
            context.waitTicks(10);
            context.takeScreenshot("4-cubeta");

            // Pegado a una pared alta, el agua se queda de este lado
            context.getInput().pressKey(SDLScancode.SDL_SCANCODE_J);
            servidor.runCommand("clear @a");
            servidor.runCommand("fill -3 -60 -5 3 -57 -5 minecraft:stone_bricks");
            servidor.runCommand("tp @a 0 -60 -6 0 10");
            context.waitTicks(20);
            context.getInput().holdKeyFor(SDLScancode.SDL_SCANCODE_G, 40);
            servidor.runCommand("tp @a 0 -57 -10 0 30");
            context.waitTicks(30);
            context.takeScreenshot("5-pared");

            // Agua y lava del mundo: lago, cascada y laguna de lava
            context.getInput().pressKey(SDLScancode.SDL_SCANCODE_J);
            servidor.runCommand("fill 100 -60 -12 100 -57 -12 minecraft:stone_bricks");
            servidor.runCommand("fill 86 -60 -12 86 -57 -12 minecraft:stone_bricks");
            servidor.runCommand("tp @a 100.5 -56 -11.5 0 25");
            mundo.getConnection().waitForChunksRender();
            servidor.runCommand("fill 90 -62 -8 110 -61 8 minecraft:water");
            servidor.runCommand("fill 84 -61 -8 88 -61 4 minecraft:lava");
            servidor.runCommand("fill 97 -61 9 103 -56 9 minecraft:stone_bricks");
            servidor.runCommand("setblock 100 -55 9 minecraft:water");
            context.waitTicks(140);
            mundo.getConnection().waitForChunksRender();
            context.takeScreenshot("6-lago");
            context.waitTicks(13);
            context.takeScreenshot("7-lago-despues");

            // Algo pesado cae al agua
            servidor.runCommand("summon minecraft:cow 100 -50 -3");
            context.waitTicks(20);
            context.takeScreenshot("8-chapuzon");
            context.waitTicks(5);
            context.takeScreenshot("9-chapuzon");

            servidor.runCommand("tp @a 86.5 -56 -11.5 0 35");
            context.waitTicks(30);
            mundo.getConnection().waitForChunksRender();
            context.takeScreenshot("a-lava-mundo");

            // De cerca: el pie de la cascada con sus gotas
            servidor.runCommand("fill 103 -62 3 103 -59 3 minecraft:stone_bricks");
            servidor.runCommand("tp @a 103.5 -58 3.5 35 28");
            context.waitTicks(60);
            mundo.getConnection().waitForChunksRender();
            context.takeScreenshot("b-cascada-cerca");

            // La superficie vista desde abajo (sin la vaca en medio)
            servidor.runCommand("kill @e[type=minecraft:cow]");
            servidor.runCommand("tp @a 100.5 -62 -2.5 0 -35");
            context.waitTicks(80);
            context.takeScreenshot("c-bajo-el-agua");
        }
    }
}
