package com.tosak.espaco.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.tosak.espaco.Espaco;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.Random;

/** A Terra em forma de cubo e as estrelas. */
public class Terra {
    private static final float[][] NORMAIS = {{0, 1, 0}, {0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}};

    /**
     * Desenha só as faces voltadas para quem olha. olho = posição do observador em relação ao
     * centro do cubo; null para a tela 2D (observador no eixo Z positivo depois da rotação).
     */
    static void cubo(Matrix4f m, float r, Vector3f olho) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        for (int f = 0; f < 6; f++) {
            Vector3f n = new Vector3f(NORMAIS[f][0], NORMAIS[f][1], NORMAIS[f][2]);
            if (olho != null) {
                if (n.dot(olho) <= r) continue;
            } else if (m.transformDirection(new Vector3f(n)).z <= 0) continue;
            Vector3f u = new Vector3f(n.y, n.z, n.x), v = new Vector3f(n).cross(u);
            float luz = f == 0 ? 1F : f < 4 ? 0.8F : 0.65F;
            RenderSystem.setShaderTexture(0, new ResourceLocation(Espaco.ID, "textures/terra" + f + ".png"));
            BufferBuilder b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int[][] cantos = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
            for (int[] c : cantos) {
                Vector3f p = new Vector3f(n).add(new Vector3f(u).mul(c[0])).add(new Vector3f(v).mul(c[1])).mul(r);
                b.vertex(m, p.x, p.y, p.z).uv((c[0] + 1) / 2F, (c[1] + 1) / 2F).color(luz, luz, luz, 1F).endVertex();
            }
            BufferUploader.drawWithShader(b.end());
        }
    }

    /** Estrelas numa esfera de raio 100 em volta da câmera. */
    static void estrelas(Matrix4f m, float alfa) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Random r = new Random(42);
        for (int i = 0; i < 1500; i++) {
            Vector3f d = new Vector3f(r.nextFloat() * 2 - 1, r.nextFloat() * 2 - 1, r.nextFloat() * 2 - 1);
            if (d.lengthSquared() > 1 || d.lengthSquared() < 0.01F) continue;
            d.normalize();
            Vector3f u = new Vector3f(d).cross(0, 1, 0).normalize(), v = new Vector3f(d).cross(u);
            float t = 0.08F + r.nextFloat() * 0.22F;
            d.mul(100);
            u.mul(t);
            v.mul(t);
            for (int k = 0; k < 4; k++) {
                float su = k == 1 || k == 2 ? 1 : -1, sv = k >= 2 ? 1 : -1;
                b.vertex(m, d.x + u.x * su + v.x * sv, d.y + u.y * su + v.y * sv, d.z + u.z * su + v.z * sv)
                        .color(1F, 1F, 1F, alfa).endVertex();
            }
        }
        BufferUploader.drawWithShader(b.end());
    }
}
