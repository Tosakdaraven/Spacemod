package com.tosak.espaco;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import java.util.*;

public class Viagem {
    /** Acima desta altura no mundo normal, o jogador sai da atmosfera. */
    public static final double SAIDA = 500;
    /** Abaixo desta altura no espaço, o jogador volta para a Terra. */
    public static final double ENTRADA = 1;
    private static final UUID GRAVIDADE = UUID.fromString("7b1c9d52-3f0a-4d8e-9a41-2c6f5e8b1a10");

    private static class Cena {
        final boolean subindo;
        final Vec3 parado;
        int tick, chegada = -1;
        Cena(boolean subindo, Vec3 parado) { this.subindo = subindo; this.parado = parado; }
    }
    private static final Map<UUID, Cena> CENAS = new HashMap<>();

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent ev) {
        if (ev.phase != TickEvent.Phase.END || !(ev.player instanceof ServerPlayer p) || !p.isAlive()) return;
        boolean noEspaco = p.level().dimension() == Espaco.DIM;
        gravidade(p, noEspaco);
        tirarVooAntigo(p);
        if (noEspaco) Lua.de(p.serverLevel()).construir(p.serverLevel());

        Cena c = CENAS.get(p.getUUID());
        if (c == null) {
            if (p.isSpectator()) return;
            boolean subir = p.level().dimension() == Level.OVERWORLD && p.getY() > SAIDA;
            boolean descer = noEspaco && p.getY() < ENTRADA;
            if (subir || descer) {
                p.stopRiding();
                CENAS.put(p.getUUID(), new Cena(subir, p.position()));
                Rede.enviar(p, subir ? Rede.SUBIR : Rede.DESCER);
            }
            return;
        }

        c.tick++;
        p.fallDistance = 0;
        p.invulnerableTime = 20;
        if (c.tick < 40) { // parado enquanto a tela da cena cobre o jogo
            p.teleportTo(c.parado.x, c.parado.y, c.parado.z);
            p.setDeltaMovement(Vec3.ZERO);
        } else if (c.tick == 40) {
            viajar(p, c.subindo);
            c.chegada = c.tick;
        } else {
            boolean pronto = !c.subindo || Lua.de(p.serverLevel()).pronta();
            if (pronto && c.tick > c.chegada + 80) {
                Rede.enviar(p, Rede.FIM);
                CENAS.remove(p.getUUID());
            }
        }
    }

    private static void viajar(ServerPlayer p, boolean subindo) {
        CompoundTag dados = p.getPersistentData();
        if (subindo) {
            dados.putDouble("espacoX", p.getX());
            dados.putDouble("espacoZ", p.getZ());
            ServerLevel espaco = p.server.getLevel(Espaco.DIM);
            if (espaco == null) return;
            p.teleportTo(espaco, Lua.CX - 130, Lua.CY + 10, Lua.CZ + 0.5, -90F, 5F); // de frente para a lua
        } else {
            double x = dados.getDouble("espacoX"), z = dados.getDouble("espacoZ");
            p.teleportTo(p.server.overworld(), x, SAIDA - 60, z, p.getYRot(), 30F);
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 90));
        }
        p.setDeltaMovement(Vec3.ZERO);
    }

    /** Perto da lua há gravidade fraca; no resto do espaço não há nenhuma. */
    private static void gravidade(ServerPlayer p, boolean noEspaco) {
        AttributeInstance g = p.getAttribute(ForgeMod.ENTITY_GRAVITY.get());
        if (g == null) return;
        double valor = Lua.perto(p) ? -0.9 : -1.0;
        AttributeModifier atual = g.getModifier(GRAVIDADE);
        if (atual != null && (!noEspaco || atual.getAmount() != valor)) {
            g.removeModifier(GRAVIDADE);
            atual = null;
        }
        if (noEspaco && atual == null) {
            g.addTransientModifier(new AttributeModifier(GRAVIDADE, "gravidade do espaço", valor, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    /** Versões anteriores davam voo no espaço; retira a permissão que ficou salva. */
    private static void tirarVooAntigo(ServerPlayer p) {
        var dados = p.getPersistentData();
        if (!dados.getBoolean("espacoVoo")) return;
        dados.remove("espacoVoo");
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
    }

    @SubscribeEvent
    public static void queda(LivingFallEvent e) {
        if (e.getEntity().level().dimension() == Espaco.DIM) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void saiu(PlayerEvent.PlayerLoggedOutEvent e) { CENAS.remove(e.getEntity().getUUID()); }
}
