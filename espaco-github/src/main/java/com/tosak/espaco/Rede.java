package com.tosak.espaco;

import com.tosak.espaco.client.Cutscene;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.Optional;

public class Rede {
    public static final SimpleChannel CANAL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Espaco.ID, "rede"), () -> "1", "1"::equals, "1"::equals);
    public static final int SUBIR = 0, DESCER = 1, FIM = 2;

    public record Cena(int tipo) {}

    static void registrar() {
        CANAL.registerMessage(0, Cena.class, (m, b) -> b.writeByte(m.tipo()), b -> new Cena(b.readByte()), (m, ctx) -> {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Cutscene.receber(m.tipo())));
            ctx.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    static void enviar(ServerPlayer p, int tipo) {
        CANAL.send(PacketDistributor.PLAYER.with(() -> p), new Cena(tipo));
    }
}
