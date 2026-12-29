package com.tosak.espaco.client;

import com.tosak.espaco.Espaco;
import com.tosak.espaco.Lua;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** No espaço aberto, quem não está voando fica à deriva: as teclas de andar não fazem nada. */
@Mod.EventBusSubscriber(modid = Espaco.ID, value = Dist.CLIENT)
public class Deriva {
    @SubscribeEvent
    public static void mover(MovementInputUpdateEvent ev) {
        if (!(ev.getEntity() instanceof LocalPlayer p) || p.level().dimension() != Espaco.DIM) return;
        // voo de qualquer mod, asas (élitros), nave, lua, água ou escada: movimento normal
        if (p.getAbilities().flying || p.isFallFlying() || p.isPassenger() || Lua.perto(p)
                || p.isInWater() || p.onClimbable()) return;
        // em cima de um bloco (uma base construída no espaço) dá para andar
        if (!p.level().noCollision(p, p.getBoundingBox().move(0, -0.1, 0))) return;

        ev.getInput().forwardImpulse = 0;
        ev.getInput().leftImpulse = 0;
        // o impulso que sobrou vai sumindo; o pulo não é apagado para o duplo toque do voo funcionar
        p.setDeltaMovement(p.getDeltaMovement().scale(0.92));
    }
}
