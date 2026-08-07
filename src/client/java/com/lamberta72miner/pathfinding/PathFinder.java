package com.lamberta72miner.pathfinding;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.*;

public class PathFinder {

    private static class Node implements Comparable<Node> {
        BlockPos pos;
        double g;
        double h;
        Node parent;

        Node(BlockPos pos, double g, double h, Node parent) {
            this.pos = pos;
            this.g = g;
            this.h = h;
            this.parent = parent;
        }

        double getF() {
            return g + h;
        }

        @Override
        public int compareTo(Node other) {
            return Double.compare(this.getF(), other.getF());
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Node node = (Node) o;
            return pos.equals(node.pos);
        }

        @Override
        public int hashCode() {
            return pos.hashCode();
        }
    }

    public static List<BlockPos> findPath(Level world, BlockPos start, BlockPos goal, int scanRadius) {
        int maxIterations = 2000; // Increased from 16 to 2000 to allow complete A* traversal
        PriorityQueue<Node> openSet = new PriorityQueue<>();
        Set<BlockPos> closedSet = new HashSet<>();
        Map<BlockPos, Node> allNodes = new HashMap<>();

        Node startNode = new Node(start, 0, getEuclideanDistance(start, goal), null);
        openSet.add(startNode);
        allNodes.put(start, startNode);

        int iterations = 0;

        while (!openSet.isEmpty() && iterations < maxIterations) {
            Node current = openSet.poll();
            iterations++;

            if (current.pos.distSqr(goal) <= 2.25) { // Reached within 1.5 blocks of goal
                return reconstructPath(current);
            }

            closedSet.add(current.pos);

            for (BlockPos neighborPos : getNeighbors(world, current.pos, goal)) {
                if (closedSet.contains(neighborPos)) continue;

                double stepCost;
                if (neighborPos.getX() == current.pos.getX() && neighborPos.getZ() == current.pos.getZ() && neighborPos.getY() == current.pos.getY() + 1) {
                    stepCost = 20.0; // High cost so it acts as a last-resort, but low enough to not hit maxIterations
                } else {
                    stepCost = (current.pos.getX() != neighborPos.getX() && current.pos.getZ() != neighborPos.getZ()) ? 1.414 : 1.0;
                }
                
                double tentativeG = current.g + stepCost;

                Node neighborNode = allNodes.get(neighborPos);
                if (neighborNode == null) {
                    neighborNode = new Node(neighborPos, tentativeG, getEuclideanDistance(neighborPos, goal), current);
                    openSet.add(neighborNode);
                    allNodes.put(neighborPos, neighborNode);
                } else if (tentativeG < neighborNode.g) {
                    neighborNode.g = tentativeG;
                    neighborNode.parent = current;
                    openSet.remove(neighborNode);
                    openSet.add(neighborNode);
                }
            }
        }

        return new ArrayList<>(); // No path found
    }

    private static List<BlockPos> reconstructPath(Node node) {
        List<BlockPos> path = new ArrayList<>();
        while (node != null) {
            path.add(0, node.pos);
            node = node.parent;
        }
        return path;
    }

    private static double getEuclideanDistance(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static List<BlockPos> getNeighbors(Level world, BlockPos pos, BlockPos goal) {
        List<BlockPos> neighbors = new ArrayList<>();
        int[][] directions = {
            {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
            {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1}
        };

        for (int[] dir : directions) {
            int dx = dir[0];
            int dz = dir[2];

            // For diagonal movements, ensure no corner clipping
            if (dx != 0 && dz != 0) {
                if (isSolid(world, pos.offset(dx, 0, 0)) || isSolid(world, pos.offset(0, 0, dz))) {
                    continue;
                }
            }

            // Check horizontal move
            BlockPos checkPos = pos.offset(dx, 0, dz);
            if (isWalkable(world, checkPos, goal)) {
                neighbors.add(checkPos);
            } else {
                // Try jump (1 block up)
                BlockPos jumpPos = pos.offset(dx, 1, dz);
                if (isWalkable(world, jumpPos, goal) && !isSolid(world, pos.above(2))) {
                    neighbors.add(jumpPos);
                } else {
                    // Try fall up to 3 blocks
                    for (int drop = 1; drop <= 3; drop++) {
                        BlockPos fallPos = pos.offset(dx, -drop, dz);
                        if (isWalkable(world, fallPos, goal)) {
                            boolean canFall = true;
                            for (int i = 0; i < drop; i++) {
                                BlockPos intermediate = pos.offset(dx, -i, dz);
                                if (isSolid(world, intermediate) || isSolid(world, intermediate.above())) {
                                    canFall = false;
                                    break;
                                }
                            }
                            if (canFall) {
                                neighbors.add(fallPos);
                            }
                            break;
                        }
                    }
                }
            }
        }
        
        // Try pillar jump (build up)
        BlockPos pillarPos = pos.above();
        if (!isSolid(world, pillarPos) && !isSolid(world, pillarPos.above()) && !isSolid(world, pillarPos.above(2))) {
            neighbors.add(pillarPos);
        }
        
        return neighbors;
    }

    private static boolean isWalkable(Level world, BlockPos pos, BlockPos goal) {
        if (pos.equals(goal)) return true;

        boolean blockFree = !isSolid(world, pos);
        boolean headFree = !isSolid(world, pos.above());
        boolean groundSolid = isSolid(world, pos.below());

        return blockFree && headFree && groundSolid;
    }

    private static boolean isSolid(Level world, BlockPos pos) {
        BlockState state = world.getBlockState(pos);
        if (state.isAir()) return false;
        
        net.minecraft.world.phys.shapes.VoxelShape shape = state.getCollisionShape(world, pos);
        return !shape.isEmpty();
    }
}
