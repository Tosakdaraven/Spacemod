package com.tosak.espaco;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;

/** Lua de blocos normais, construída uma única vez, uma fatia por tick. */
public class Lua extends SavedData {
    public static final int CX = 400, CY = 220, CZ = 0, RAIO = 32;
    private int fatia; // próxima fatia a construir: 0 .. 2*RAIO

    public static final double ALCANCE = 14;

    /** Dentro da região onde a gravidade da lua age. */
    public static boolean perto(Entity e) {
        double dx = Math.abs(e.getX() - (CX + 0.5)), dz = Math.abs(e.getZ() - (CZ + 0.5));
        double dy = Math.abs(e.getY() + e.getBbHeight() / 2 - (CY + 0.5));
        return Math.max(dx, Math.max(dy, dz)) <= RAIO + 0.5 + ALCANCE;
    }

    static Lua de(ServerLevel m) {
        return m.getDataStorage().computeIfAbsent(tag -> {
            Lua l = new Lua();
            l.fatia = tag.getInt("fatia");
            return l;
        }, Lua::new, "espaco_lua2");
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putInt("fatia", fatia);
        return tag;
    }

    boolean pronta() { return fatia > RAIO * 2; }

    void construir(ServerLevel m) {
        if (pronta()) return;
        int x = fatia - RAIO;
        // uma cratera grande e uma pequena em cada uma das 6 faces: {x, y, z, raio}
        int R = RAIO + 3;
        int[][] crateras = {{-10, R, -8, 10}, {14, R, 12, 7}, {9, -R, 6, 10}, {-14, -R, -12, 7},
                {R, 8, -10, 10}, {R, -14, 12, 7}, {-R, -6, 9, 10}, {-R, 15, -13, 7},
                {-8, 10, R, 10}, {13, -12, R, 7}, {10, -9, -R, 10}, {-15, 12, -R, 7}};
        for (int y = -RAIO; y <= RAIO; y++) for (int z = -RAIO; z <= RAIO; z++) {
            boolean cratera = false;
            for (int[] c : crateras) {
                int dx = x - c[0], dy = y - c[1], dz = z - c[2];
                if (dx * dx + dy * dy + dz * dz < c[3] * c[3]) cratera = true;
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
