package com.tosak.espaco.client;

import com.tosak.espaco.Espaco;
import com.tosak.espaco.Lua;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * No espaço aberto, quem está parado não consegue se mover só com WASD.
 * As teclas e o impulso de outros mods não são alterados: apenas é anulado o pequeno
 * controle no ar do próprio Minecraft, e só enquanto o jogador está quase parado.
 */
@Mod.EventBusSubscriber(modid = Espaco.ID, value = Dist.CLIENT)
public class Deriva {
    private static final double PARADO = 0.1; // blocos por tick

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void mover(MovementInputUpdateEvent ev) {
        if (!(ev.getEntity() instanceof LocalPlayer p) || p.level().dimension() != Espaco.DIM) return;
        if (p.getAbilities().flying || p.isFallFlying() || p.isPassenger() || Lua.perto(p)
                || p.isInWater() || p.onClimbable()) return;
        if (!p.level().noCollision(p, p.getBoundingBox().move(0, -0.1, 0))) return; // em cima de um bloco
        if (p.getDeltaMovement().length() > PARADO) return; // já está sendo impulsionado

        Vec3 teclas = new Vec3(ev.getInput().leftImpulse * 0.98, 0, ev.getInput().forwardImpulse * 0.98);
        if (teclas.lengthSqr() < 1.0E-7) return;
        if (teclas.lengthSqr() > 1) teclas = teclas.normalize();
        // o jogo vai somar este mesmo valor logo em seguida, então o resultado é zero
        Vec3 doJogo = teclas.scale(p.isSprinting() ? 0.026 : 0.02).yRot(-p.getYRot() * ((float) Math.PI / 180F));
        p.setDeltaMovement(p.getDeltaMovement().subtract(doJogo));
    }
}
