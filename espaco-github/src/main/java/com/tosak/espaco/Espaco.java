package com.tosak.espaco;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

@Mod(Espaco.ID)
public class Espaco {
    public static final String ID = "espaco";
    public static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, new ResourceLocation(ID, "espaco"));

    public Espaco() {
        Rede.registrar();
        MinecraftForge.EVENT_BUS.register(Viagem.class);
    }
}
