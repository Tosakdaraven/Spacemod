package com.tosak.espaco.client;

import com.tosak.espaco.Espaco;
import com.tosak.espaco.Lua;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Gravidade em direção à face da lua, com a câmera girando junto.
 * O jogador olha em um "referencial local" (yaw/pitch próprios) que é girado até a face.
 * A rotação real do jogador aponta para o que está no centro da tela, para quebrar e colocar blocos.
 */
@Mod.EventBusSubscriber(modid = Espaco.ID, value = Dist.CLIENT)
public class Gravidade {
    private static final double METADE = Lua.RAIO + 0.5, ALCANCE = Lua.ALCANCE;
    private static final double PUXAO = 0.005, QUEDA_MAXIMA = 0.2, PULO = 0.17, IMPULSO = 0.4;
    private static int semGravidadeAte;

    private static final Map<Integer, Direction> FACES = new HashMap<>();
    private static final Set<Integer> GIRADOS = new HashSet<>();
    private static final Quaternionf ALVO = new Quaternionf(), VISUAL = new Quaternionf();
    private static boolean ativo;
    private static float yaw, pitch;
    private static double velNormal, mouseX, mouseY;
    private static long ultimoQuadro;
    private static Method posicionar;
    private static float[] guardado;

    /** Face que puxa o jogador, ou null se ele está voando ou longe da lua. */
    private static Direction face(Player p) {
        if (p.level().dimension() != Espaco.DIM || p.getAbilities().flying || p.isPassenger()) {
            FACES.remove(p.getId());
            return null;
        }
        Vec3 d = centro(p, 1F).subtract(Lua.CX + 0.5, Lua.CY + 0.5, Lua.CZ + 0.5);
        double maior = Math.max(Math.abs(d.x), Math.max(Math.abs(d.y), Math.abs(d.z)));
        if (maior > METADE + ALCANCE) {
            FACES.remove(p.getId());
            return null;
        }
        Direction nova = Direction.getNearest(d.x, d.y, d.z);
        Direction atual = FACES.get(p.getId());
        if (atual != null && atual != nova && maior - d.dot(vetor(atual)) < 0.4) nova = atual;
        FACES.put(p.getId(), nova);
        return nova;
    }

    private static Vec3 centro(Player p, float t) { return p.getPosition(t).add(0, p.getBbHeight() / 2, 0); }
    private static Vec3 vetor(Direction d) { return Vec3.atLowerCornerOf(d.getNormal()); }

    private static Vec3 girar(Quaternionf q, Vec3 v) {
        Vector3f r = q.transform(new Vector3f((float) v.x, (float) v.y, (float) v.z));
        return new Vec3(r.x, r.y, r.z);
    }

    private static void desligar(LocalPlayer p) {
        if (!ativo) return;
        ativo = false;
        // o jogo volta ao normal olhando para o mesmo lugar
        Vec3 d = girar(VISUAL, Vec3.directionFromRotation(pitch, yaw));
        olhar(p, d);
        ALVO.identity();
        VISUAL.identity();
    }

    private static void olhar(LocalPlayer p, Vec3 d) {
        float y = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float x = (float) (-Math.atan2(d.y, Math.hypot(d.x, d.z)) * Mth.RAD_TO_DEG);
        y = p.getYRot() + Mth.wrapDegrees(y - p.getYRot());
        p.setYRot(y);
        p.setXRot(x);
        p.yRotO = y;
        p.xRotO = x;
    }

    @SubscribeEvent
    public static void mover(MovementInputUpdateEvent ev) {
        if (!(ev.getEntity() instanceof LocalPlayer p)) return;
        Direction face = face(p);
        // um impulso forte (poder, jato, asas) solta o jogador da gravidade da lua por 1 segundo
        if (p.isFallFlying() || p.getDeltaMovement().length() > IMPULSO) semGravidadeAte = p.tickCount + 20;
        if (face == null || p.tickCount < semGravidadeAte) {
            desligar(p);
            velNormal = 0;
            return;
        }
        if (!ativo) {
            if (face == Direction.UP) return; // no topo vale a física normal do jogo
            ativo = true;
            yaw = p.getYRot();
            pitch = p.getXRot();
            var mouse = Minecraft.getInstance().mouseHandler;
            mouseX = mouse.xpos();
            mouseY = mouse.ypos();
        }
        Vec3 n = vetor(face);
        Vec3 cimaAtual = girar(ALVO, new Vec3(0, 1, 0));
        if (cimaAtual.dot(n) < 0.99) { // passou a quina: gira o mínimo, mantendo a direção do passo
            ALVO.premul(new Quaternionf().rotationTo((float) cimaAtual.x, (float) cimaAtual.y, (float) cimaAtual.z,
                    (float) n.x, (float) n.y, (float) n.z)).normalize();
        }
        if (face == Direction.UP && girar(VISUAL, new Vec3(0, 1, 0)).y > 0.999) {
            desligar(p);
            return;
        }

        var input = ev.getInput();
        float f = input.forwardImpulse, l = input.leftImpulse;
        input.forwardImpulse = 0;
        input.leftImpulse = 0;

        Vec3 frente = girar(ALVO, Vec3.directionFromRotation(0, yaw));
        Vec3 direita = frente.cross(n);
        boolean noChao = !p.level().noCollision(p, p.getBoundingBox().move(n.scale(-0.08)));
        if (noChao) velNormal = input.jumping ? PULO : -0.02;
        else velNormal = Math.max(-QUEDA_MAXIMA, velNormal - PUXAO);

        double v = Minecraft.getInstance().options.keySprint.isDown() ? 0.2 : 0.13;
        p.setDeltaMovement(frente.scale(f * v).add(direita.scale(-l * v)).add(n.scale(velNormal)));
    }

    /** A cada quadro: lê o mouse, gira a câmera e coloca os olhos do lado certo. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void camera(ViewportEvent.ComputeCameraAngles ev) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        if (p.level().dimension() != Espaco.DIM) {
            ativo = false;
            ALVO.identity();
            VISUAL.identity();
            return;
        }
        if (!ativo) return;

        double x = mc.mouseHandler.xpos(), y = mc.mouseHandler.ypos();
        if (mc.screen == null) {
            double s = mc.options.sensitivity().get() * 0.6 + 0.2;
            double fator = s * s * s * 8 * 0.15;
            yaw += (float) ((x - mouseX) * fator);
            pitch += (float) ((y - mouseY) * fator * (mc.options.invertYMouse().get() ? -1 : 1));
            pitch = Mth.clamp(pitch, -89.5F, 89.5F);
        }
        mouseX = x;
        mouseY = y;

        long agora = System.nanoTime();
        float dt = Math.min(0.1F, (agora - ultimoQuadro) / 1.0e9F);
        ultimoQuadro = agora;
        VISUAL.slerp(ALVO, 1 - (float) Math.exp(-dt * 8));

        Vec3 d = girar(VISUAL, Vec3.directionFromRotation(pitch, yaw));
        Vec3 cima = girar(VISUAL, Vec3.directionFromRotation(pitch - 90, yaw));
        float t = (float) ev.getPartialTick();
        Vec3 meio = centro(p, t);
        Vec3 eixo = girar(VISUAL, new Vec3(0, 1, 0));
        // metade do tamanho do jogador na direção do "cima" atual: os olhos ficam a 1,62 do chão
        double metade = 0.3 + 0.6 * Math.abs(eixo.y);
        Vec3 olhos = meio.add(eixo.scale(1.62 - metade));

        // mira: o que está no centro da tela, visto dos olhos girados
        HitResult hit = p.level().clip(new ClipContext(olhos, olhos.add(d.scale(20)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        olhar(p, hit.getLocation().subtract(p.getEyePosition(t)).normalize());

        Vec3 visao = mc.options.getCameraType().isMirrored() ? d.scale(-1) : d;
        Vec3 posicao = olhos;
        if (!mc.options.getCameraType().isFirstPerson()) {
            posicao = p.level().clip(new ClipContext(olhos, olhos.subtract(visao.scale(4)),
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getLocation().add(visao.scale(0.1));
        }
        mover(ev.getCamera(), posicao);

        float novoYaw = (float) (Mth.atan2(-visao.x, visao.z) * Mth.RAD_TO_DEG);
        float novoPitch = (float) (-Math.asin(Mth.clamp(visao.y, -1, 1)) * Mth.RAD_TO_DEG);
        Vector3f w = new Quaternionf().rotationX(novoPitch * Mth.DEG_TO_RAD)
                .rotateY((novoYaw + 180) * Mth.DEG_TO_RAD)
                .transform(new Vector3f((float) cima.x, (float) cima.y, (float) cima.z));
        ev.setYaw(novoYaw);
        ev.setPitch(novoPitch);
        ev.setRoll((float) (Mth.atan2(w.x, w.y) * Mth.RAD_TO_DEG));
    }

    /** Camera.setPosition(Vec3) é protegido; é achado pela assinatura. */
    private static void mover(Camera camera, Vec3 posicao) {
        try {
            if (posicionar == null) {
                for (Method m : Camera.class.getDeclaredMethods()) {
                    if (m.getReturnType() == void.class && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Vec3.class) {
                        m.setAccessible(true);
                        posicionar = m;
                    }
                }
            }
            if (posicionar != null) posicionar.invoke(camera, posicao);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Não foi possível mover a câmera", e);
        }
    }

    /** Gira o boneco para os pés ficarem na face da lua. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void antes(RenderPlayerEvent.Pre ev) {
        Player p = ev.getEntity();
        boolean eu = p == Minecraft.getInstance().player;
        Direction face = face(p);
        if (eu ? !ativo : face == null || face == Direction.UP) return;
        Quaternionf q = VISUAL;
        if (!eu) {
            var n = face.getNormal();
            q = new Quaternionf().rotationTo(0, 1, 0, n.getX(), n.getY(), n.getZ());
        }
        Vec3 cima = girar(q, new Vec3(0, 1, 0));
        double fora = 0.6 * (1 - Math.abs(cima.y));
        var pose = ev.getPoseStack();
        pose.pushPose();
        pose.translate(cima.x * fora, 0.9, cima.z * fora);
        pose.mulPose(new Quaternionf(q));
        pose.translate(0, -0.9, 0);
        GIRADOS.add(p.getId());
        if (eu) { // dentro do referencial local, o boneco usa a direção local
            guardado = new float[]{p.yBodyRot, p.yBodyRotO, p.yHeadRot, p.yHeadRotO, p.getXRot(), p.xRotO};
            p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = yaw;
            p.setXRot(pitch);
            p.xRotO = pitch;
        }
    }

    @SubscribeEvent
    public static void depois(RenderPlayerEvent.Post ev) {
        Player p = ev.getEntity();
        if (!GIRADOS.remove(p.getId())) return;
        ev.getPoseStack().popPose();
        if (p == Minecraft.getInstance().player && guardado != null) {
            p.yBodyRot = guardado[0];
            p.yBodyRotO = guardado[1];
            p.yHeadRot = guardado[2];
            p.yHeadRotO = guardado[3];
            p.setXRot(guardado[4]);
            p.xRotO = guardado[5];
            guardado = null;
        }
    }
}
