package com.tosak.espaco.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tosak.espaco.Espaco;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Céu do espaço: preto, estrelas e a Terra lá embaixo. */
public class Ceu extends DimensionSpecialEffects {
    private static final double TERRA_Y = -1200, TERRA_R = 170;

    public Ceu() { super(Float.NaN, false, SkyType.NONE, false, false); }

    @Override public Vec3 getBrightnessDependentFogColor(Vec3 cor, float brilho) { return Vec3.ZERO; }
    @Override public boolean isFoggyAt(int x, int z) { return false; }

    @Override
    public boolean renderSky(ClientLevel mundo, int ticks, float parcial, PoseStack pose, Camera camera,
                             Matrix4f projecao, boolean nevoa, Runnable prepararNevoa) {
        RenderSystem.depthMask(false);
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        Terra.estrelas(pose.last().pose(), 1F);

        // a Terra fica fixa no mundo, mas é desenhada em escala para caber no céu
        Vec3 c = camera.getPosition();
        Vector3f olho = new Vector3f((float) c.x, (float) (c.y - TERRA_Y), (float) c.z);
        float distancia = olho.length();
        float escala = 100F / distancia;
        pose.pushPose();
        pose.translate(-olho.x * escala, -olho.y * escala, -olho.z * escala);
        Terra.cubo(pose.last().pose(), (float) TERRA_R * escala, new Vector3f(olho).mul(escala));
        pose.popPose();

        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        return true;
    }

    @Mod.EventBusSubscriber(modid = Espaco.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Registro {
        @SubscribeEvent
        public static void efeitos(RegisterDimensionSpecialEffectsEvent e) {
            e.register(Espaco.DIM.location(), new Ceu());
        }
    }
}
