package com.lamberta72miner.movement;

import com.lamberta72miner.config.MinerConfig;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class MovementController {
    private List<BlockPos> path;
    private int pathIndex = 0;

    public void setPath(List<BlockPos> path) {
        this.path = path;
        this.pathIndex = 0;
    }

    public void clearPath(net.minecraft.client.Minecraft client) {
        this.path = null;
        this.pathIndex = 0;
        if (client != null && client.options != null) {
            client.options.keyUp.setDown(false);
            client.options.keyLeft.setDown(false);
            client.options.keyRight.setDown(false);
            client.options.keyDown.setDown(false);
            client.options.keyJump.setDown(false);
        }
    }

    public boolean isFollowingPath() {
        return path != null && pathIndex < path.size();
    }

    public boolean hasReachedEnd() {
        return path != null && pathIndex >= path.size();
    }

    public BlockPos getCurrentTarget() {
        if (isFollowingPath()) {
            return path.get(pathIndex);
        }
        return null;
    }

    public BlockPos getLookAheadTarget(int stepsAhead) {
        if (isFollowingPath()) {
            int targetIndex = Math.min(pathIndex + stepsAhead, path.size() - 1);
            return path.get(targetIndex);
        }
        return null;
    }

    public void tick(LocalPlayer player, KeyMapping forwardKey, KeyMapping leftKey, KeyMapping rightKey, KeyMapping backKey, KeyMapping jumpKey) {
        if (!isFollowingPath()) {
            forwardKey.setDown(false);
            leftKey.setDown(false);
            rightKey.setDown(false);
            backKey.setDown(false);
            jumpKey.setDown(false);
            return;
        }

        BlockPos target = getCurrentTarget();
        Vec3 targetCenter = new Vec3(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
        Vec3 playerPos = player.position();

        double dx = targetCenter.x - playerPos.x;
        double dz = targetCenter.z - playerPos.z;
        double distance = Math.sqrt(dx * dx + dz * dz);

        // Advance to next node if within 0.3 blocks horizontally
        if (distance < 0.3 && Math.abs(playerPos.y - targetCenter.y) < 1.0) {
            pathIndex++;
            if (hasReachedEnd()) {
                forwardKey.setDown(false);
                leftKey.setDown(false);
                rightKey.setDown(false);
                backKey.setDown(false);
                jumpKey.setDown(false);
                return;
            }
            target = getCurrentTarget();
            targetCenter = new Vec3(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
            dx = targetCenter.x - playerPos.x;
            dz = targetCenter.z - playerPos.z;
            distance = Math.sqrt(dx * dx + dz * dz);
        }

        // Calculate yaw pointing to the target
        float targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float playerYaw = Mth.wrapDegrees(player.getYRot());
        
        float diff = Mth.wrapDegrees(targetYaw - playerYaw);

        // Determine directional keys based on relative angle
        // By translating the absolute direction to the current node into relative WASD keys,
        // the bot will accurately walk towards the node even while the camera is looking elsewhere (e.g. looking ahead).
        boolean shouldForward = Math.abs(diff) < 67.5f;
        boolean shouldBack = Math.abs(diff) > 112.5f;
        boolean shouldRight = diff > 22.5f && diff < 157.5f;
        boolean shouldLeft = diff < -22.5f && diff > -157.5f;
        
        // Smoothing logic based on MinerConfig
        double smoothing = 0.0;
        try {
            smoothing = MinerConfig.INSTANCE.getMovementSmoothing();
        } catch (Exception e) {
            // Default to 0.0 if not available
        }
        
        // If smoothing is high and we're close, stop pressing forward to coast
        if (smoothing >= 0.8 && distance < 1.5) {
            shouldForward = false;
        }

        forwardKey.setDown(shouldForward);
        leftKey.setDown(shouldLeft);
        rightKey.setDown(shouldRight);
        backKey.setDown(shouldBack);

        // Jump if target is above us and we are close enough
        if (target.getY() > player.blockPosition().getY() && distance < 1.5) {
            jumpKey.setDown(true);
        } else {
            jumpKey.setDown(false);
        }
    }
}
