package dev.fluidosreales.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.fluidosreales.particulas.Malla;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;

/** Dibuja la superficie del agua y la lava. */
final class Dibujo {
    private static final RenderType AGUA = RenderTypes.entityTranslucent(textura("agua"));
    private static final RenderType LAVA = RenderTypes.entityTranslucent(textura("lava"));
    private static final int LUZ_PLENA = 0xF000F0;

    private static Identifier textura(String nombre) {
        return Identifier.fromNamespaceAndPath("fluidosreales", "textures/fluido/" + nombre + ".png");
    }

    static void dibujar(LevelSubmitContext context, Resultado r) {
        if (r == null) return;
        Vec3 camara = context.levelState().cameraRenderState.pos;
        // Entre un tick y otro la superficie sigue su velocidad
        float avance = Math.min(1.2f, (System.nanoTime() - r.nacido) / 50_000_000f);
        float tiempo = (System.nanoTime() % 1_000_000_000_000L) / 1e9f;
        float cx = (float) (camara.x - r.ox), cy = (float) (camara.y - r.oy), cz = (float) (camara.z - r.oz);

        PoseStack pose = context.poseStack();
        pose.pushPose();
        pose.translate(r.ox - camara.x, r.oy - camara.y, r.oz - camara.z);
        if (r.agua.nq > 0) {
            context.submitNodeCollector().submitCustomGeometry(pose, AGUA,
                    (p, buffer) -> malla(p, buffer, r.agua, r.luzAgua, false, avance, tiempo, cx, cy, cz));
        }
        if (r.lava.nq > 0) {
            context.submitNodeCollector().submitCustomGeometry(pose, LAVA,
                    (p, buffer) -> malla(p, buffer, r.lava, null, true, avance, tiempo, cx, cy, cz));
        }
        pose.popPose();
    }

    private static void malla(PoseStack.Pose pose, VertexConsumer buffer, Malla m, int[] luz, boolean lava,
                              float avance, float tiempo,
                              float cx, float cy, float cz) {
        for (int q = 0; q < 4 * m.nq; q++) {
            int v = m.quad[q];
            float vx = m.vel[3 * v], vy = m.vel[3 * v + 1], vz = m.vel[3 * v + 2];
            float x = m.pos[3 * v] + vx * avance;
            float y = m.pos[3 * v + 1] + vy * avance;
            float z = m.pos[3 * v + 2] + vz * avance;
            float nx = m.nor[3 * v], ny = m.nor[3 * v + 1], nz = m.nor[3 * v + 2];
            float rapidez = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
            // La textura corre despacio y el agua tiene pequeñas ondas
            float corre = tiempo * (lava ? 0.12f : 0.35f);
            if (!lava) {
                float wx = (float) m.pos[3 * v], wz = (float) m.pos[3 * v + 2];
                nx += 0.07f * (float) Math.sin(wx * 4.1f + wz * 1.7f + tiempo * 2.3f);
                nz += 0.07f * (float) Math.sin(wz * 3.6f - wx * 1.3f + tiempo * 1.9f);
                float largoNormal = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                nx /= largoNormal;
                ny /= largoNormal;
                nz /= largoNormal;
            }

            int rojo, verde, azul, alfa, l;
            if (lava) {
                // Lenta = más costra; rápida = más brillante
                float calor = Math.min(1, 0.7f + rapidez * 2.5f);
                rojo = 255;
                verde = (int) (255 * calor);
                azul = (int) (255 * calor);
                alfa = 255;
                l = LUZ_PLENA;
            } else {
                float ex = cx - x, ey = cy - y, ez = cz - z;
                float largo = (float) Math.sqrt(ex * ex + ey * ey + ez * ez) + 1e-5f;
                ex /= largo;
                ey /= largo;
                ez /= largo;
                float frente = Math.abs(nx * ex + ny * ey + nz * ez);
                float fresnel = (1 - frente) * (1 - frente) * (1 - frente);
                // Reflejo de la luz del cielo (vector medio entre el sol y el ojo)
                float hx = ex + 0.35f, hy = ey + 0.85f, hz = ez + 0.4f;
                float h = (float) Math.sqrt(hx * hx + hy * hy + hz * hz) + 1e-5f;
                float brillo = Math.max(0, (nx * hx + ny * hy + nz * hz) / h);
                brillo *= brillo;
                brillo *= brillo;
                brillo *= brillo;
                brillo *= brillo;
                brillo *= brillo; // potencia 32
                l = v < luz.length ? luz[v] : LUZ_PLENA;
                brillo *= (l >>> 20) / 15f;
                float espuma = Math.max(0, Math.min(0.75f, (rapidez - 0.22f) * 2.5f));

                float claro = Math.min(1, fresnel + brillo);
                float blanco = Math.max(claro, espuma);
                rojo = (int) (55 + (225 - 55) * blanco);
                verde = (int) (120 + (240 - 120) * blanco);
                azul = (int) (230 + (255 - 230) * blanco);
                alfa = (int) Math.min(245, 155 + 90 * fresnel + 90 * brillo + 90 * espuma);
            }

            buffer.addVertex(pose, x, y, z)
                    .setColor(rojo, verde, azul, alfa)
                    .setUv(espejo(x + z * 0.3f + y * 0.2f + corre), espejo(z + y * 0.8f + corre * 0.7f))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(l)
                    .setNormal(pose, nx, ny, nz);
        }
    }

    /** Repite la textura en espejo para que no se vean cortes (siempre entre 0 y 1). */
    private static float espejo(float t) {
        float f = t * 0.125f;
        f -= (float) Math.floor(f);
        return Math.abs(f * 2 - 1);
    }
}
