package com.tosak.espaco;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;

/** Lua de blocos normais, construída uma única vez, uma fatia por tick. */
public class Lua extends SavedData {
    public static final int CX = 96, CY = 140, CZ = 0, RAIO = 30, ALTURA = 14;
    private int fatia; // próxima fatia a construir: 0 .. 2*RAIO

    static Lua de(ServerLevel m) {
        return m.getDataStorage().computeIfAbsent(tag -> {
            Lua l = new Lua();
            l.fatia = tag.getInt("fatia");
            return l;
        }, Lua::new, "espaco_lua");
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putInt("fatia", fatia);
        return tag;
    }

    boolean pronta() { return fatia > RAIO * 2; }

    void construir(ServerLevel m) {
        if (pronta()) return;
        int x = fatia - RAIO;
        // crateras: {x, z, raio}
        int[][] crateras = {{-12, -10, 8}, {14, 8, 6}, {-6, 16, 5}, {10, -17, 4}};
        for (int y = -ALTURA; y <= ALTURA; y++) for (int z = -RAIO; z <= RAIO; z++) {
            // cubo de cantos arredondados
            if (Math.pow(x / (double) RAIO, 4) + Math.pow(y / (double) ALTURA, 4) + Math.pow(z / (double) RAIO, 4) > 1) continue;
            boolean cratera = false;
            for (int[] c : crateras) {
                double dy = (y - ALTURA) * 2;
                if ((x - c[0]) * (x - c[0]) + (z - c[1]) * (z - c[1]) + dy * dy < c[2] * c[2]) cratera = true;
            }
            if (cratera) continue;
            int sorte = Math.floorMod((x * 734287) ^ (y * 912271) ^ (z * 438289), 10);
            Block bloco = sorte < 5 ? Blocks.ANDESITE : sorte < 8 ? Blocks.STONE : sorte < 9 ? Blocks.TUFF : Blocks.COBBLESTONE;
            m.setBlock(new BlockPos(CX + x, CY + y, CZ + z), bloco.defaultBlockState(), 2);
        }
        fatia++;
        setDirty();
    }
}
