package com.lamberta72miner.camera;

import com.lamberta72miner.config.MinerConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Render-based cinematic camera controller.
 * 
 * This controller runs on the render thread (every frame) rather than
 * the game tick loop (20 Hz). It calculates smooth rotation deltas
 * and applies them directly to the player's yaw/pitch, overriding
 * the interpolation history so Minecraft's GameRenderer doesn't
 * fight our values.
 */
public class CameraController {
    private boolean isMoving = false;
    private boolean atTarget = false;
    private boolean isTrackingMode = false;

    // Rotation state: start and target in degrees
    private float startYaw, startPitch;
    private float targetYaw, targetPitch;

    // Progress through the movement (0.0 = start, 1.0 = arrived)
    private float progress = 0.0f;

    // Nano-second timestamp of last render frame
    private long lastRenderTime = 0;

    // The world-space position we're aiming at (kept for re-targeting)
    private Vec3 targetPos = null;

    // Mining drift state
    private boolean driftEnabled = false;
    private double driftTime = 0.0;

    /**
     * Set a new world-space target position to look at.
     * Called by MiningController when it picks a new block.
     */
    public void setTarget(Vec3 targetPos) {
        setTargetInternal(targetPos, false);
    }

    public void setTrackingTarget(Vec3 targetPos) {
        setTargetInternal(targetPos, true);
    }

    private void setTargetInternal(Vec3 targetPos, boolean tracking) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        if (this.targetPos != null && this.targetPos.distanceToSqr(targetPos) < 0.0001 && this.isTrackingMode == tracking) {
            return;
        }

        this.targetPos = targetPos;
        this.isTrackingMode = tracking;

        // Calculate the required yaw and pitch from player eye to target
        Vec3 eyePos = player.getEyePosition();
        Vec3 diff = targetPos.subtract(eyePos);
        double horizontalDistance = Math.sqrt(diff.x * diff.x + diff.z * diff.z);

        float newTargetYaw = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
        float newTargetPitch = (float) Math.toDegrees(-Math.atan2(diff.y, horizontalDistance));

        // Capture current rotation as the start of the animation
        this.startYaw = player.getYRot();
        this.startPitch = player.getXRot();

        // Ensure we take the shortest rotational path (avoid 360-degree spins)
        this.targetYaw = this.startYaw + Mth.wrapDegrees(newTargetYaw - this.startYaw);
        this.targetPitch = newTargetPitch;

        this.progress = 0.0f;
        this.isMoving = true;
        this.atTarget = false;
        this.lastRenderTime = System.nanoTime();
    }

    /**
     * Clear the current target. Stops all camera movement.
     */
    public void clearTarget() {
        this.targetPos = null;
        this.isMoving = false;
        this.atTarget = false;
        this.progress = 0.0f;
        this.isTrackingMode = false;
        this.driftEnabled = false;
    }

    /**
     * Enable or disable mining drift (subtle human-like jitter).
     * Should only be enabled while the bot is actively mining a block.
     */
    public void setDriftEnabled(boolean enabled) {
        if (enabled && !this.driftEnabled) {
            this.driftTime = 0.0;
        }
        this.driftEnabled = enabled;
    }

    /**
     * Whether the camera currently has a target set.
     */
    public boolean hasTarget() {
        return this.targetPos != null;
    }

    /**
     * Whether the camera has arrived at (or very close to) its target.
     */
    public boolean isAtTarget() {
        return this.atTarget;
    }

    /**
     * Called every render frame from WorldRenderEvents.START.
     * This is where the smooth rotation math happens.
     */
    public void onRenderFrame() {
        if (!isMoving) return;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;

        // --- Calculate delta time ---
        long currentTime = System.nanoTime();
        float deltaTime = (currentTime - lastRenderTime) / 1_000_000_000.0f;
        lastRenderTime = currentTime;

        // Clamp deltaTime to prevent huge jumps on lag spikes or first frame
        deltaTime = Math.min(deltaTime, 0.05f);

        if (isTrackingMode) {
            if (targetPos != null) {
                Vec3 eyePos = player.getEyePosition();
                Vec3 diff = targetPos.subtract(eyePos);
                double horizontalDistance = Math.sqrt(diff.x * diff.x + diff.z * diff.z);

                float freshTargetYaw = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
                float freshTargetPitch = (float) Math.toDegrees(-Math.atan2(diff.y, horizontalDistance));

                float currentYaw = player.getYRot();
                float currentPitch = player.getXRot();

                float deltaYaw = Mth.wrapDegrees(freshTargetYaw - currentYaw);
                float deltaPitch = freshTargetPitch - currentPitch;

                // Exponential decay smoothing (frame-rate independent)
                float speed = MinerConfig.INSTANCE.getCameraSpeed() * 8.0f; 
                float decay = 1.0f - (float) Math.exp(-speed * deltaTime);

                float newYaw = currentYaw + deltaYaw * decay;
                float newPitch = currentPitch + deltaPitch * decay;
                newPitch = Mth.clamp(newPitch, -90.0f, 90.0f);

                player.setYRot(newYaw);
                player.setXRot(newPitch);
                player.yRotO = newYaw;
                player.xRotO = newPitch;
                player.yHeadRot = newYaw;
                player.yHeadRotO = newYaw;
            }
            return;
        }

        // --- Recalculate target each frame so it tracks moving player ---
        if (targetPos != null) {
            Vec3 eyePos = player.getEyePosition();
            Vec3 diff = targetPos.subtract(eyePos);
            double horizontalDistance = Math.sqrt(diff.x * diff.x + diff.z * diff.z);

            float freshTargetYaw = (float) Math.toDegrees(Math.atan2(-diff.x, diff.z));
            float freshTargetPitch = (float) Math.toDegrees(-Math.atan2(diff.y, horizontalDistance));

            // Update target yaw using shortest path from START rotation so easing isn't broken
            this.targetYaw = this.startYaw + Mth.wrapDegrees(freshTargetYaw - this.startYaw);
            this.targetPitch = freshTargetPitch;
        }

        // --- Calculate how far we need to go ---
        float deltaYaw = Mth.wrapDegrees(targetYaw - startYaw);
        float deltaPitch = targetPitch - startPitch;
        float totalAngle = (float) Math.sqrt(deltaYaw * deltaYaw + deltaPitch * deltaPitch);

        // --- Check if we've arrived ---
        if (totalAngle < 0.5f) {
            this.atTarget = true;
            // Snap exactly to target
            float driftYaw = 0.0f;
            float driftPitch = 0.0f;
            if (driftEnabled) {
                driftTime += deltaTime;
                // Two layered sine waves at different frequencies for organic movement
                driftYaw = (float)(Math.sin(driftTime * 1.7) * 0.8 + Math.sin(driftTime * 3.1) * 0.5);
                driftPitch = (float)(Math.sin(driftTime * 1.3) * 0.6 + Math.sin(driftTime * 2.7) * 0.4);
            }
            player.setYRot(targetYaw + driftYaw);
            player.setXRot(Mth.clamp(targetPitch + driftPitch, -90.0f, 90.0f));
            player.yRotO = player.getYRot();
            player.xRotO = player.getXRot();
            player.yHeadRot = player.getYRot();
            player.yHeadRotO = player.getYRot();
            return;
        }

        this.atTarget = false;

        // --- Progress-based movement ---
        // Speed is configured: higher = faster. Scale by angle so small turns
        // don't take the same time as large ones.
        float speed = MinerConfig.INSTANCE.getCameraSpeed();
        // Normalize so a 90-degree turn at speed=2.0 takes ~0.5 seconds
        float progressIncrement = (deltaTime * speed * 90.0f) / Math.max(totalAngle, 1.0f);
        progress += progressIncrement;

        float elasticity = MinerConfig.INSTANCE.getCameraElasticity();

        // Determine completion threshold
        if (elasticity == 0.0f) {
            if (progress >= 1.0f) {
                progress = 1.0f;
                atTarget = true;
            }
        } else {
            // With elasticity, allow overshoot time before settling
            if (progress >= 1.5f + elasticity) {
                progress = 1.5f + elasticity;
                atTarget = true;
            }
        }

        // --- Apply the selected movement profile ---
        CameraProfile profile = MinerConfig.INSTANCE.getCameraProfile();
        float easedT;

        if (elasticity > 0.0f && progress >= 1.0f) {
            // Overshoot phase: use spring dynamics
            easedT = applyElasticity(progress, elasticity);
        } else {
            easedT = applyProfile(Math.min(progress, 1.0f), profile);
        }

        // --- Interpolate rotation ---
        float newYaw = startYaw + deltaYaw * easedT;
        float newPitch = startPitch + deltaPitch * easedT;

        // Clamp pitch to valid Minecraft range
        newPitch = Mth.clamp(newPitch, -90.0f, 90.0f);

        // --- Apply rotation and override interpolation history ---
        // Setting yRotO = yRot prevents GameRenderer's tick-based lerp
        // from fighting our render-based values.
        player.setYRot(newYaw);
        player.setXRot(newPitch);
        player.yRotO = newYaw;
        player.xRotO = newPitch;
        player.yHeadRot = newYaw;
        player.yHeadRotO = newYaw;
    }

    // ---------------------------------------------------------------
    // Movement Profile Math
    // ---------------------------------------------------------------

    private float applyProfile(float t, CameraProfile profile) {
        t = Mth.clamp(t, 0.0f, 1.0f);
        switch (profile) {
            case LINEAR:
                return t;
            case EASE_IN_OUT:
                // Cubic Hermite Spline: smooth acceleration and deceleration
                return t * t * (3.0f - 2.0f * t);
            case FLICK:
                // Quintic Ease Out: Fast initial snap, slow lock-on
                return (float) (1.0 - Math.pow(1.0 - t, 5.0));
            case SINE_WAVE:
                // Sine-eased with a small wobble overlay
                float base = (float) (0.5 - 0.5 * Math.cos(t * Math.PI));
                float wobble = (float) Math.sin(t * Math.PI * 4.0) * 0.03f * (1.0f - t);
                return base + wobble;
            default:
                return t;
        }
    }

    private float applyElasticity(float t, float elasticity) {
        // Underdamped spring oscillation around 1.0 (the target)
        float overshootTime = t - 1.0f;
        float amplitude = elasticity * 0.3f;
        float decay = 5.0f;
        float frequency = 15.0f;

        float bounce = (float) (Math.exp(-decay * overshootTime) * Math.cos(frequency * overshootTime));
        return 1.0f + (amplitude * bounce);
    }
}
