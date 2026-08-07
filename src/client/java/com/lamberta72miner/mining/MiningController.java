package com.lamberta72miner.mining;

import com.lamberta72miner.camera.CameraController;
import com.lamberta72miner.config.MinerConfig;
import com.lamberta72miner.debug.DebugRenderer;
import com.lamberta72miner.movement.MovementController;
import com.lamberta72miner.pathfinding.PathFinder;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import java.util.List;

public class MiningController {
    private final CameraController camera = new CameraController();
    private final MovementController movement = new MovementController();
    private BlockPos currentTarget = null;
    private BlockPos obstructionTarget = null;
    private MiningState state = MiningState.IDLE;
    private int scanCooldown = 0;
    private final java.util.Set<BlockPos> unreachableOres = new java.util.HashSet<>();
    private Vec3 lastPos = Vec3.ZERO;
    private int idleTicks = 0;
    
    public enum MiningState {
        IDLE, SCANNING, MOVING, LOOKING, MINING, CLEARING_OBSTRUCTION, PILLAR_JUMPING
    }

    public void tick(Minecraft client) {
        if (!MinerConfig.INSTANCE.isEnabled()) {
            if (state != MiningState.IDLE) {
                stop();
            }
            return;
        }

        LocalPlayer player = client.player;
        if (player == null || client.level == null) return;

        // Safety: disable the bot if the player dies
        if (player.isDeadOrDying()) {
            stop();
            return;
        }

        Level world = client.level;

        Vec3 currentPos = player.position();
        if (currentPos.distanceToSqr(lastPos) < 0.01) {
            idleTicks++;
        } else {
            idleTicks = 0;
            lastPos = currentPos;
        }

        if (idleTicks >= 200 && state != MiningState.MINING && state != MiningState.CLEARING_OBSTRUCTION) {
            if (state == MiningState.MOVING || state == MiningState.PILLAR_JUMPING || state == MiningState.LOOKING) {
                // We got physically stuck trying to reach this ore. Blacklist it and move on.
                if (currentTarget != null) {
                    unreachableOres.add(currentTarget);
                }
                movement.clearPath(client);
                camera.clearTarget();
                DebugRenderer.setPath(null);
                currentTarget = null;
                state = MiningState.SCANNING;
            } else if (state == MiningState.SCANNING || state == MiningState.IDLE) {
                // We are stuck doing nothing. The blacklist might be preventing us from seeing ores.
                unreachableOres.clear();
            }
            idleTicks = 0;
        }

        switch (state) {
            case IDLE:
            case SCANNING:
                if (currentTarget == null) {
                    if (scanCooldown > 0) {
                        scanCooldown--;
                    } else {
                        List<BlockPos> ores = OreScanner.scanForOres(world, player.blockPosition(), MinerConfig.INSTANCE.getScanRadius());
                        // Remove ores that we know we cannot path to
                        ores.removeAll(unreachableOres);
                        
                        if (!ores.isEmpty()) {
                            currentTarget = ores.get(0);
                            state = MiningState.MOVING;
                            scanCooldown = 0;
                        } else {
                            scanCooldown = 10; // Wait half a second before scanning again
                        }
                    }
                } else {
                    state = MiningState.MOVING;
                }
                break;
                
            case MOVING:
                DebugRenderer.setTargetBlock(currentTarget);
                if (isWithinReach(player, currentTarget)) {
                    movement.clearPath(client);
                    DebugRenderer.setPath(null);
                    state = MiningState.LOOKING;
                } else {
                    if (!movement.isFollowingPath()) {
                        BlockPos targetAdjacent = findClosestAdjacentAir(world, currentTarget, player.blockPosition());
                        if (targetAdjacent == null) {
                            targetAdjacent = currentTarget.above();
                        }
                        
                        List<BlockPos> path = PathFinder.findPath(world, player.blockPosition(), targetAdjacent, MinerConfig.INSTANCE.getScanRadius());
                        if (path != null && !path.isEmpty()) {
                            movement.setPath(path);
                            DebugRenderer.setPath(path);
                        } else {
                            // If A* pathfinding returns no path, blacklist this ore and try another
                            unreachableOres.add(currentTarget);
                            currentTarget = null;
                            DebugRenderer.clear();
                            state = MiningState.SCANNING;
                            scanCooldown = 5; 
                        }
                    }
                    
                    if (movement.isFollowingPath()) {
                        BlockPos currentNode = movement.getCurrentTarget();
                        BlockPos playerPos = player.blockPosition();
                        
                        // Detect pillar jump (target is directly above)
                        if (currentNode.getX() == playerPos.getX() && 
                            currentNode.getZ() == playerPos.getZ() && 
                            currentNode.getY() == playerPos.getY() + 1) {
                            
                            // Stop moving horizontally, prepare to build
                            client.options.keyUp.setDown(false);
                            client.options.keyLeft.setDown(false);
                            client.options.keyRight.setDown(false);
                            client.options.keyDown.setDown(false);
                            state = MiningState.PILLAR_JUMPING;
                            break;
                        }
                        
                        client.options.keyUse.setDown(false);
                        BlockPos nextNode = movement.getLookAheadTarget(3);
                        if (nextNode != null) {
                            // Look ahead and at eye level (approx +1.62) for natural movement
                            camera.setTrackingTarget(new Vec3(nextNode.getX() + 0.5, nextNode.getY() + 1.62, nextNode.getZ() + 0.5));
                        }
                        
                        movement.tick(player, client.options.keyUp, client.options.keyLeft, client.options.keyRight, client.options.keyDown, client.options.keyJump);
                        if (movement.hasReachedEnd()) {
                            client.options.keyUse.setDown(false);
                            state = MiningState.LOOKING;
                        }
                    }
                }
                break;
                
            case PILLAR_JUMPING:
                BlockPos targetNode = movement.getCurrentTarget();
                BlockPos pos = player.blockPosition();
                
                if (pos.getY() >= targetNode.getY() && player.onGround()) {
                    client.options.keyJump.setDown(false);
                    client.options.keyUse.setDown(false);
                    camera.clearTarget();
                    // We successfully built up and reached the node, continue pathing
                    state = MiningState.MOVING;
                    break;
                }
                
                int cobbleSlot = findCobblestone(player);
                if (cobbleSlot != -1) {
                    if (player.getMainHandItem().getItem() != net.minecraft.world.item.Items.COBBLESTONE) {
                        player.getInventory().setSelectedSlot(cobbleSlot);
                    }
                    
                    // Look straight down at the center of the block we are standing on
                    camera.setTarget(new Vec3(pos.getX() + 0.5, pos.getY() - 1.0, pos.getZ() + 0.5));
                    
                    // Only jump and place when camera is fully looking down
                    if (camera.isAtTarget() || player.getXRot() > 80.0f) {
                        client.options.keyJump.setDown(true);
                        
                        // Place block when we are physically in the air to allow it to spawn under us
                        if (player.getY() > pos.getY() + 0.1) {
                            client.options.keyUse.setDown(true);
                        } else {
                            client.options.keyUse.setDown(false);
                        }
                    }
                } else {
                    // No cobblestone, can't build!
                    // Clear target and path to find a different ore or path
                    unreachableOres.add(currentTarget);
                    currentTarget = null;
                    movement.clearPath(client);
                    DebugRenderer.clear();
                    state = MiningState.SCANNING;
                    scanCooldown = 5;
                }
                break;
                
            case LOOKING:
                DebugRenderer.setTargetBlock(currentTarget);
                camera.setTarget(getExposedPoint(world, player, currentTarget));
                if (isLookingAtTarget(world, player, currentTarget) || camera.isAtTarget()) {
                    state = MiningState.MINING;
                }
                break;
                
            case MINING:
                DebugRenderer.setTargetBlock(currentTarget);
                BlockState blockState = world.getBlockState(currentTarget);
                if (blockState.isAir()) {
                    client.options.keyAttack.setDown(false);
                    camera.setDriftEnabled(false);
                    camera.clearTarget();
                    DebugRenderer.spawnRipple(client, currentTarget);
                    currentTarget = null;
                    DebugRenderer.clear();
                    unreachableOres.clear(); // Terrain changed, we can try pathing to ores again
                    state = MiningState.SCANNING;
                } else {
                    if (obstructionTarget != null) {
                        if (world.getBlockState(obstructionTarget).isAir()) {
                            obstructionTarget = null;
                            camera.setTarget(getExposedPoint(world, player, currentTarget));
                        } else {
                            camera.setTarget(Vec3.atCenterOf(obstructionTarget));
                        }
                    } else {
                        camera.setTarget(getExposedPoint(world, player, currentTarget));
                        
                        if (camera.isAtTarget()) {
                            net.minecraft.world.phys.HitResult hit = client.hitResult;
                            if (hit != null && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
                                BlockPos hitPos = ((net.minecraft.world.phys.BlockHitResult) hit).getBlockPos();
                                if (!hitPos.equals(currentTarget)) {
                                    obstructionTarget = hitPos;
                                    camera.setTarget(Vec3.atCenterOf(obstructionTarget));
                                }
                            }
                        }
                    }
                    
                    if (player.getMainHandItem().getItem() != net.minecraft.world.item.Items.DIAMOND_PICKAXE) {
                        int pickSlot = findDiamondPickaxe(player);
                        if (pickSlot != -1) {
                            player.getInventory().setSelectedSlot(pickSlot);
                        }
                    }
                    
                    client.options.keyAttack.setDown(true);
                    camera.setDriftEnabled(true);
                }
                break;
                
            case CLEARING_OBSTRUCTION:
                if (obstructionTarget != null) {
                    BlockState obState = world.getBlockState(obstructionTarget);
                    if (obState.isAir()) {
                        client.options.keyAttack.setDown(false);
                        camera.clearTarget();
                        obstructionTarget = null;
                        state = MiningState.MOVING;
                    } else {
                        camera.setTarget(Vec3.atCenterOf(obstructionTarget));
                        if (camera.isAtTarget()) {
                            if (player.getMainHandItem().getItem() != net.minecraft.world.item.Items.DIAMOND_PICKAXE) {
                                int pickSlot = findDiamondPickaxe(player);
                                if (pickSlot != -1) {
                                    player.getInventory().setSelectedSlot(pickSlot);
                                }
                            }
                            client.options.keyAttack.setDown(true);
                        }
                    }
                } else {
                    state = MiningState.MOVING;
                }
                break;
        }
    }
    
    private boolean isWithinReach(LocalPlayer player, BlockPos pos) {
        return player.blockPosition().getCenter().distanceTo(Vec3.atCenterOf(pos)) <= (MinerConfig.INSTANCE.getMiningReach() - 1.0);
    }
    
    private boolean isLookingAtTarget(Level level, LocalPlayer player, BlockPos target) {
        Vec3 eyePos = player.getEyePosition();
        Vec3 viewVec = player.getViewVector(1.0F);
        // Cast ray in the direction the player is currently looking
        Vec3 endPos = eyePos.add(viewVec.x * 6.0, viewVec.y * 6.0, viewVec.z * 6.0);
        
        net.minecraft.world.phys.BlockHitResult result = level.clip(new net.minecraft.world.level.ClipContext(
            eyePos, endPos, 
            net.minecraft.world.level.ClipContext.Block.OUTLINE, 
            net.minecraft.world.level.ClipContext.Fluid.NONE, 
            player
        ));
        
        return result.getType() != net.minecraft.world.phys.HitResult.Type.MISS && result.getBlockPos().equals(target);
    }
    
    private Vec3 getExposedPoint(Level level, LocalPlayer player, BlockPos target) {
        Vec3 eyePos = player.getEyePosition();
        double tx = target.getX();
        double ty = target.getY();
        double tz = target.getZ();
        
        // Potential look points on the target block (center, and slightly offset faces)
        Vec3[] points = new Vec3[]{
            new Vec3(tx + 0.5, ty + 0.5, tz + 0.5),
            new Vec3(tx + 0.5, ty + 0.95, tz + 0.5),
            new Vec3(tx + 0.5, ty + 0.05, tz + 0.5),
            new Vec3(tx + 0.95, ty + 0.5, tz + 0.5),
            new Vec3(tx + 0.05, ty + 0.5, tz + 0.5),
            new Vec3(tx + 0.5, ty + 0.5, tz + 0.95),
            new Vec3(tx + 0.5, ty + 0.5, tz + 0.05)
        };
        
        for (Vec3 point : points) {
            net.minecraft.world.phys.BlockHitResult result = level.clip(new net.minecraft.world.level.ClipContext(
                eyePos, point, 
                net.minecraft.world.level.ClipContext.Block.COLLIDER, 
                net.minecraft.world.level.ClipContext.Fluid.NONE, 
                player
            ));
            
            if (result.getType() == net.minecraft.world.phys.HitResult.Type.MISS || result.getBlockPos().equals(target)) {
                return point;
            }
        }
        
        return new Vec3(tx + 0.5, ty + 0.5, tz + 0.5);
    }
    
    private BlockPos findClosestAdjacentAir(Level world, BlockPos target, BlockPos playerPos) {
        BlockPos closest = null;
        double minDistance = Double.MAX_VALUE;
        for (Direction dir : Direction.values()) {
            BlockPos neighbor = target.relative(dir);
            if (!world.getBlockState(neighbor).canOcclude()) {
                double dist = neighbor.distSqr(playerPos);
                if (dist < minDistance) {
                    minDistance = dist;
                    closest = neighbor;
                }
            }
        }
        return closest;
    }
    
    private BlockPos findObstruction(Level world, BlockPos from, BlockPos to) {
        BlockPos diff = to.subtract(from);
        BlockPos step = from.offset(Integer.signum(diff.getX()), Integer.signum(diff.getY()), Integer.signum(diff.getZ()));
        if (!world.getBlockState(step).isAir() && !step.equals(to)) {
            return step;
        }
        return from.above(); 
    }

    public void stop() {
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.options != null) {
            client.options.keyAttack.setDown(false);
            client.options.keyUse.setDown(false);
            client.options.keyUp.setDown(false);
            client.options.keyLeft.setDown(false);
            client.options.keyRight.setDown(false);
            client.options.keyDown.setDown(false);
            client.options.keyJump.setDown(false);
        }
        camera.clearTarget();
        movement.clearPath(client);
        DebugRenderer.clear();
        currentTarget = null;
        obstructionTarget = null;
        state = MiningState.IDLE;
    }

    public boolean isActive() {
        return state != MiningState.IDLE;
    }
    
    public CameraController getCameraController() {
        return camera;
    }
    
    private int findCobblestone(LocalPlayer player) {
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        for (int i = 0; i < 9; i++) {
            net.minecraft.world.item.ItemStack stack = inv.getItem(i);
            if (stack.getItem() == net.minecraft.world.item.Items.COBBLESTONE) {
                return i;
            }
        }
        return -1;
    }
    
    private int findDiamondPickaxe(LocalPlayer player) {
        net.minecraft.world.entity.player.Inventory inv = player.getInventory();
        for (int i = 0; i < 9; i++) {
            net.minecraft.world.item.ItemStack stack = inv.getItem(i);
            if (stack.getItem() == net.minecraft.world.item.Items.DIAMOND_PICKAXE) {
                return i;
            }
        }
        return -1;
    }
}
