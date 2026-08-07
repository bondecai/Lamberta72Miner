package com.lamberta72miner.mining;

import com.lamberta72miner.config.MinerConfig;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class OreScanner {
    public static List<BlockPos> scanForOres(Level world, BlockPos playerPos, int radius) {
        List<BlockPos> ores = new ArrayList<>();
        
        BlockPos min = playerPos.offset(-radius, -radius, -radius);
        BlockPos max = playerPos.offset(radius, radius, radius);
        
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = world.getBlockState(pos);
            if (MinerConfig.INSTANCE.isOreTarget(state.getBlock())) {
                if (isExposed(world, pos)) {
                    ores.add(pos.immutable());
                }
            }
        }
        
        ores.sort(Comparator.comparingDouble(p -> p.distSqr(playerPos)));
        return ores;
    }

    private static boolean isExposed(Level world, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = pos.relative(dir);
            BlockState neighborState = world.getBlockState(neighbor);
            if (!neighborState.canOcclude()) {
                return true;
            }
        }
        return false;
    }
}
