package com.tosak.espaco.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.tosak.espaco.Espaco;
import com.tosak.espaco.Rede;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tela animada que esconde o carregamento entre a Terra e o espaço. */
public class Cutscene extends Screen {
    private static final int DURACAO = 120; // 6 segundos no mínimo
    private static Cutscene atual;
    private final boolean subindo;
    private int tick;
    private boolean terminou;

    private Cutscene(boolean subindo) {
        super(Component.empty());
        this.subindo = subindo;
    }

    public static void receber(int tipo) {
        if (tipo == Rede.FIM) {
            if (atual != null) atual.terminou = true;
            return;
        }
        atual = new Cutscene(tipo == Rede.SUBIR);
        Minecraft.getInstance().setScreen(atual);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ELYTRA_FLYING, 0.8F, 0.8F));
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float parcial) {
        float tempo = tick + parcial;
        float t = Math.min(1F, tempo / DURACAO);
        float alto = subindo ? t : 1 - t; // 0 = no chão, 1 = no espaço
        float suave = alto * alto * (3 - 2 * alto);
        float ar = Mth.clamp(1 - alto * 1.8F, 0, 1);
        g.fill(0, 0, width, height, mistura(0x000004, 0x78A7FF, ar));
        g.flush();

        // tremor da câmera, mais forte dentro da atmosfera
        float tremor = 1 + 4 * ar * (1 - ar) * 3;
        float sx = Mth.sin(tempo * 2.3F) * tremor, sy = Mth.cos(tempo * 3.1F) * tremor;

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        g.pose().pushPose();
        g.pose().translate(width / 2F, height / 2F, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(tempo * 0.08F));
        g.pose().scale(width / 90F, width / 90F, 0.01F);
        Terra.estrelas(g.pose().last().pose(), 1 - ar);
        g.pose().popPose();

        // olhando para baixo: o chão vira um planeta quadrado
        float raio = (float) (width * 2.2 * Math.pow(height * 0.11 / (width * 2.2), suave));
        g.pose().pushPose();
        g.pose().translate(width / 2F + sx, height / 2F + sy, 0);
        g.pose().scale(1, -1, 0.1F);
        g.pose().mulPose(Axis.XP.rotationDegrees(Mth.lerp(suave, 90, 35)));
        g.pose().mulPose(Axis.YP.rotationDegrees(40 * suave));
        Terra.cubo(g.pose().last().pose(), raio, null);
        g.pose().popPose();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();

        // nuvens passando pela câmera
        float nuvens = Mth.clamp(1 - Math.abs(alto - 0.22F) / 0.22F, 0, 1);
        java.util.Random r = new java.util.Random(7);
        for (int i = 0; i < 60; i++) {
            float x = r.nextFloat() * 2 - 1, y = r.nextFloat() * 2 - 1;
            float ciclo = (r.nextFloat() + tempo * 0.035F) % 1F;
            float z = 0.12F + (subindo ? ciclo : 1 - ciclo);
            int cx = (int) (width / 2F + x * width * 0.22F / z + sx), cy = (int) (height / 2F + y * height * 0.22F / z + sy);
            int w = (int) (width * 0.03F / z), h = (int) (w * 0.45F);
            int a = (int) (170 * nuvens * Mth.clamp((1.12F - z) * 2, 0, 1) * Mth.clamp((z - 0.12F) * 6, 0, 1));
            if (a > 4) g.fill(cx - w, cy - h, cx + w, cy + h, a << 24 | 0xFFFFFF);
        }

        // calor da reentrada nas bordas
        if (!subindo) {
            int a = (int) (190 * Mth.clamp(1 - Math.abs(alto - 0.5F) / 0.2F, 0, 1));
            if (a > 4) {
                g.fillGradient(0, 0, width, height / 3, a << 24 | 0xFF6A10, 0x00FF6A10);
                g.fillGradient(0, height * 2 / 3, width, height, 0x00FF6A10, a << 24 | 0xFF6A10);
            }
        }

        bracos(g, sx, sy);

        // entra e sai suavemente
        int a = (int) (255 * Mth.clamp(1 - tempo / 12F, 0, 1));
        if (terminou) a = (int) (255 * Mth.clamp((tempo - (DURACAO - 10)) / 10F, 0, 1));
        if (a > 4) g.fill(0, 0, width, height, a << 24);
        g.drawCenteredString(font, subindo ? "Saindo da atmosfera..." : "Voltando para a Terra...", width / 2, 16, 0xFFFFFF);
    }

    /** Os braços do próprio jogador, com a skin dele, na parte de baixo da tela. */
    private void bracos(GuiGraphics g, float sx, float sy) {
        var jogador = Minecraft.getInstance().player;
        if (jogador == null) return;
        var skin = jogador.getSkinTextureLocation();
        int larg = height / 9, comp = larg * 3;
        for (int lado = -1; lado <= 1; lado += 2) {
            g.pose().pushPose();
            g.pose().translate(width / 2F + lado * width * 0.36F + sx * 2, height + larg + sy * 2, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(-lado * 154));
            g.blit(skin, -larg / 2, 0, larg, comp, lado > 0 ? 44 : 36, lado > 0 ? 20 : 52, 4, 12, 64, 64);
            g.pose().popPose();
        }
    }

    private static int mistura(int a, int b, float f) {
        int r = (int) Mth.lerp(f, a >> 16 & 255, b >> 16 & 255);
        int v = (int) Mth.lerp(f, a >> 8 & 255, b >> 8 & 255);
        int z = (int) Mth.lerp(f, a & 255, b & 255);
        return 0xFF000000 | r << 16 | v << 8 | z;
    }

    @Mod.EventBusSubscriber(modid = Espaco.ID, value = Dist.CLIENT)
    public static class Eventos {
        /** Impede a tela de carregamento do jogo de substituir a cena. */
        @SubscribeEvent
        public static void abrir(ScreenEvent.Opening e) {
            if (atual != null && (e.getNewScreen() instanceof ReceivingLevelScreen || e.getNewScreen() instanceof ProgressScreen)) {
                e.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void tick(TickEvent.ClientTickEvent e) {
            if (e.phase != TickEvent.Phase.END || atual == null) return;
            Minecraft mc = Minecraft.getInstance();
            atual.tick++;
            // segurança: nunca prende o jogador na cena (60 s, ou saiu do mundo)
            boolean fim = atual.terminou && atual.tick >= DURACAO;
            if (fim || atual.tick > 1200 || mc.getConnection() == null) {
                if (mc.screen == atual) mc.setScreen(null);
                atual = null;
            } else if (mc.screen == null && mc.level != null) {
                mc.setScreen(atual);
            }
        }
    }
}
