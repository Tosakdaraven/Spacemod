package com.tosak.espaco.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import com.tosak.espaco.Espaco;
import com.tosak.espaco.Rede;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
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
        float t = Math.min(1F, (tick + parcial) / DURACAO);
        float alto = subindo ? t : 1 - t; // 0 = na atmosfera, 1 = no espaço
        alto = alto * alto * (3 - 2 * alto);
        int topo = mistura(0x78A7FF, 0x000005, alto), baixo = mistura(0xC8E0FF, 0x02020C, alto);
        g.fillGradient(0, 0, width, height, topo, baixo);
        g.flush();

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        g.pose().pushPose();
        g.pose().translate(width / 2F, height / 2F, 0);
        g.pose().scale(height / 100F, height / 100F, 0.1F);
        Terra.estrelas(g.pose().last().pose(), alto);
        g.pose().popPose();

        // a Terra começa enorme sob os pés e encolhe até virar um cubo
        float raio = Mth.lerp(alto, width * 1.5F, height * 0.17F);
        g.pose().pushPose();
        g.pose().translate(width / 2F, Mth.lerp(alto, height + raio * 1.1F, height * 0.78F), 0);
        g.pose().scale(1, -1, 0.1F);
        g.pose().mulPose(Axis.XP.rotationDegrees(Mth.lerp(alto, 80, 28)));
        g.pose().mulPose(Axis.YP.rotationDegrees(35 + (tick + parcial) * 0.25F));
        Terra.cubo(g.pose().last().pose(), raio, null);
        g.pose().popPose();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();

        var jogador = Minecraft.getInstance().player;
        if (jogador != null) {
            int y = (int) Mth.lerp(t, subindo ? height * 0.85F : height * 0.2F, subindo ? height * 0.3F : height * 0.8F);
            int tam = (int) (height * (subindo ? Mth.lerp(t, 0.22F, 0.12F) : Mth.lerp(t, 0.12F, 0.22F)));
            int tremor = (int) (Math.sin((tick + parcial) * 2.5) * 1.5);
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, width / 2 + tremor, y, tam, 25, subindo ? 30 : -20, jogador);
        }
        g.drawCenteredString(font, subindo ? "Saindo da atmosfera..." : "Voltando para a Terra...", width / 2, 16, 0xFFFFFF);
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
