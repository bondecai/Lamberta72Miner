package com.lamberta72miner.debug;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;

import java.util.List;

public class DebugRenderer {
    private static List<BlockPos> currentPath = null;
    private static BlockPos targetBlock = null;

    public static void setPath(List<BlockPos> path) {
        currentPath = path;
    }

    public static void setTargetBlock(BlockPos target) {
        targetBlock = target;
    }

    public static void clear() {
        currentPath = null;
        targetBlock = null;
    }

    public static void spawnRipple(Minecraft client, BlockPos pos) {
        if (client.level == null) return;
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;
        
        // Spawn 36 particles expanding outward
        for (int i = 0; i < 36; i++) {
            double angle = i * (Math.PI / 18); // 10 degrees per particle
            double vx = Math.cos(angle) * 0.15;
            double vz = Math.sin(angle) * 0.15;
            client.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, vx, 0.05, vz);
            client.level.addParticle(ParticleTypes.END_ROD, cx, cy, cz, vx * 1.5, 0.1, vz * 1.5);
        }
    }

    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null) return;

        // Render target block highlight on its edges
        if (targetBlock != null) {
            double x = targetBlock.getX();
            double y = targetBlock.getY();
            double z = targetBlock.getZ();
            
            // Draw a few particles on the corners/edges to form a box
            // We animate them using the client tick count to make them flow along the edge
            double t = (client.level.getGameTime() % 20) / 20.0;
            
            // 4 Bottom edges
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + t, y, z, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + t, y, z + 1, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z + t, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + 1, y, z + t, 0, 0, 0);
            
            // 4 Top edges
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + t, y + 1, z, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + t, y + 1, z + 1, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y + 1, z + t, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + 1, y + 1, z + t, 0, 0, 0);
            
            // 4 Vertical edges
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y + t, z, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + 1, y + t, z, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y + t, z + 1, 0, 0, 0);
            client.level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + 1, y + t, z + 1, 0, 0, 0);
        }

        // Render path nodes using GLOW particles along the path waypoints
        if (currentPath != null && !currentPath.isEmpty()) {
            for (int i = 0; i < currentPath.size(); i++) {
                BlockPos pos = currentPath.get(i);
                double px = pos.getX() + 0.5;
                double py = pos.getY() + 0.2;
                double pz = pos.getZ() + 0.5;

                client.level.addParticle(ParticleTypes.HAPPY_VILLAGER, px, py, pz, 0, 0.01, 0);

                // Draw line particles connecting to next waypoint
                if (i < currentPath.size() - 1) {
                    BlockPos nextPos = currentPath.get(i + 1);
                    double nx = nextPos.getX() + 0.5;
                    double ny = nextPos.getY() + 0.2;
                    double nz = nextPos.getZ() + 0.5;

                    for (double step = 0.3; step < 1.0; step += 0.35) {
                        double ix = px + (nx - px) * step;
                        double iy = py + (ny - py) * step;
                        double iz = pz + (nz - pz) * step;
                        client.level.addParticle(ParticleTypes.END_ROD, ix, iy, iz, 0, 0, 0);
                    }
                }
            }
        }
    }
}
