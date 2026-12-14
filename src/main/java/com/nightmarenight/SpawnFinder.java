package com.nightmarenight;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Finds safe, random spots. The event site is searched for in taiga / spruce biomes all around the world,
 * far away from player crowds, on flat dry ground. Falls back to any safe biome if no taiga is found.
 */
public final class SpawnFinder {
    private SpawnFinder() {}

    public record Site(double x, double y, double z, boolean taiga) {}

    private static final int NEAR_RADIUS = 160;

    // ------------------------------------------------------------------ event site
    public static Site findEventSite(MinecraftServer server, ServerLevel level) {
        Site site = search(server, level, true, 400, 24);
        if (site == null) site = search(server, level, false, 120, 30);
        return site;
    }

    private static Site search(MinecraftServer server, ServerLevel level, boolean needTaiga,
                               int attempts, int maxChunkLoads) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int chunkLoads = 0;
        for (int i = 0; i < attempts && chunkLoads < maxChunkLoads; i++) {
            double angle = r.nextDouble() * Math.PI * 2;
            double dist = 300 + r.nextDouble() * 4700;           // 300 - 5000 blocks from the world origin
            int x = (int) Math.round(Math.cos(angle) * dist);
            int z = (int) Math.round(Math.sin(angle) * dist);

            if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, 64, z))) continue;
            if (needTaiga && !level.getBiome(new BlockPos(x, 64, z)).is(BiomeTags.IS_TAIGA)) continue;
            if (playersNear(server, x, z) > NightmareConfig.maxPlayersNearSite) continue;

            chunkLoads++;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (!isSafeArea(level, x, y, z, 5)) continue;
            boolean taiga = level.getBiome(new BlockPos(x, y, z)).is(BiomeTags.IS_TAIGA);
            return new Site(x + 0.5, y, z + 0.5, taiga);
        }
        return null;
    }

    private static int playersNear(MinecraftServer server, double x, double z) {
        int n = 0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            double dx = p.getX() - x;
            double dz = p.getZ() - z;
            if (dx * dx + dz * dz <= (double) NEAR_RADIUS * NEAR_RADIUS) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ safety checks
    /** Centre and ring of points must be dry, flat, sturdy ground with open air above. */
    public static boolean isSafeArea(ServerLevel level, int x, int y, int z, int radius) {
        if (y < level.getSeaLevel() + 1 || y > 230) return false;
        if (!isSafeSpot(level, x, y, z)) return false;
        if (!level.canSeeSky(new BlockPos(x, y, z))) return false;
        int[][] ring = {{radius, 0}, {-radius, 0}, {0, radius}, {0, -radius},
                {radius, radius}, {-radius, -radius}, {radius, -radius}, {-radius, radius}};
        for (int[] o : ring) {
            int px = x + o[0];
            int pz = z + o[1];
            int py = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz);
            if (Math.abs(py - y) > 3) return false;
            if (!isSafeSpot(level, px, py, pz)) return false;
        }
        return true;
    }

    /** y is the first free block above the ground. */
    public static boolean isSafeSpot(ServerLevel level, int x, int y, int z) {
        BlockPos ground = new BlockPos(x, y - 1, z);
        BlockState below = level.getBlockState(ground);
        if (below.isAir() || !below.getFluidState().isEmpty()) return false;
        if (!below.isFaceSturdy(level, ground, Direction.UP)) return false;
        if (below.is(BlockTags.LEAVES) || below.is(BlockTags.LOGS) || below.is(Blocks.MAGMA_BLOCK) || below.is(Blocks.CACTUS)
                || below.is(Blocks.POWDER_SNOW) || below.is(Blocks.CAMPFIRE) || below.is(Blocks.SOUL_CAMPFIRE)
                || below.is(Blocks.FIRE) || below.is(Blocks.SWEET_BERRY_BUSH)) return false;
        for (int dy = 0; dy < 3; dy++) {
            BlockState s = level.getBlockState(new BlockPos(x, y + dy, z));
            if (!s.isAir() && !s.getFluidState().isEmpty()) return false;
            if (!s.isAir() && s.isFaceSturdy(level, new BlockPos(x, y + dy, z), Direction.UP)) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ nightmare spawn points
    /** A random safe ground point in a ring around (cx, cz). Returns null if none found. */
    public static int[] groundNear(ServerLevel level, double cx, double cz, double minR, double maxR) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 14; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = minR + r.nextDouble() * (maxR - minR);
            int x = (int) Math.floor(cx + Math.cos(a) * d);
            int z = (int) Math.floor(cz + Math.sin(a) * d);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (isSafeSpot(level, x, y, z)) return new int[]{x, y, z};
        }
        return null;
    }
}
