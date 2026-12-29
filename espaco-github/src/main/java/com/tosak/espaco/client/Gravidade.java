package com.tosak.espaco.client;

import com.tosak.espaco.Espaco;
import com.tosak.espaco.Lua;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import java.util.*;

/** Gravidade em direção à face da lua mais próxima. No topo vale a física normal do jogo. */
@Mod.EventBusSubscriber(modid = Espaco.ID, value = Dist.CLIENT)
public class Gravidade {
    private static final double METADE = Lua.RAIO + 0.5, ALCANCE = 12;
    private static final Map<Integer, Direction> FACES = new HashMap<>();
    private static final Set<Integer> GIRADOS = new HashSet<>();
    private static double velNormal;

    /** Face que puxa o jogador, ou null se ele está voando ou longe da lua. */
    private static Direction face(Player p) {
        if (p.level().dimension() != Espaco.DIM || p.getAbilities().flying || p.isPassenger()) {
            FACES.remove(p.getId());
            return null;
        }
        Vec3 d = p.position().add(0, p.getBbHeight() / 2, 0)
                .subtract(Lua.CX + 0.5, Lua.CY + 0.5, Lua.CZ + 0.5);
        double maior = Math.max(Math.abs(d.x), Math.max(Math.abs(d.y), Math.abs(d.z)));
        if (maior > METADE + ALCANCE) {
            FACES.remove(p.getId());
            return null;
        }
        Direction nova = Direction.getNearest(d.x, d.y, d.z);
        Direction atual = FACES.get(p.getId());
        // só troca de face quando passa claramente da quina, para não ficar tremendo
        if (atual != null && atual != nova
                && maior - d.dot(Vec3.atLowerCornerOf(atual.getNormal())) < 0.4) nova = atual;
        FACES.put(p.getId(), nova);
        return nova;
    }

    @SubscribeEvent
    public static void mover(MovementInputUpdateEvent ev) {
        if (!(ev.getEntity() instanceof LocalPlayer p)) return;
        Direction face = face(p);
        if (face == null || face == Direction.UP) {
            velNormal = 0;
            return;
        }
        var input = ev.getInput();
        float frenteInput = input.forwardImpulse, esquerdaInput = input.leftImpulse;
        input.forwardImpulse = 0;
        input.leftImpulse = 0;

        Vec3 n = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 olhar = p.getLookAngle();
        Vec3 cima = p.getUpVector(1F);
        Vec3 frente = plano(olhar, n);
        if (frente.length() < 0.35) frente = plano(cima, n); // olhando direto para o chão
        frente = frente.normalize();
        Vec3 direita = plano(olhar.cross(cima), n).normalize();

        boolean noChao = !p.level().noCollision(p, p.getBoundingBox().move(n.scale(-0.08)));
        if (noChao) velNormal = input.jumping ? 0.22 : -0.02;
        else velNormal = Math.max(-0.45, velNormal - 0.014);

        double v = p.isSprinting() ? 0.24 : 0.16;
        p.setDeltaMovement(frente.scale(frenteInput * v)
                .add(direita.scale(-esquerdaInput * v))
                .add(n.scale(velNormal)));
    }

    private static Vec3 plano(Vec3 v, Vec3 n) { return v.subtract(n.scale(v.dot(n))); }

    /** Gira o boneco para os pés ficarem na face da lua. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void antes(RenderPlayerEvent.Pre ev) {
        Player p = ev.getEntity();
        Direction face = face(p);
        if (face == null || face == Direction.UP) return;
        var n = face.getNormal();
        var pose = ev.getPoseStack();
        pose.pushPose();
        double fora = face.getAxis().isHorizontal() ? 0.6 : 0;
        pose.translate(n.getX() * fora, 0.9, n.getZ() * fora);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, n.getX(), n.getY(), n.getZ()));
        pose.translate(0, -0.9, 0);
        GIRADOS.add(p.getId());
    }

    @SubscribeEvent
    public static void depois(RenderPlayerEvent.Post ev) {
        if (GIRADOS.remove(ev.getEntity().getId())) ev.getPoseStack().popPose();
    }
}
