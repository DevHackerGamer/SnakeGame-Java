package org.snakeai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

public class Astar {
    private static final int[] DX = { 0, 1, 0, -1 };
    private static final int[] DY = { -1, 0, 1, 0 };

    public List<Node> findPath(int startX, int startY, int goalX, int goalY, boolean[][] grid) {
        int width = grid.length;
        if (width == 0)
            return Collections.emptyList();
        int height = grid[0].length;

        // Basic bounds/feasibility checks
        if (!inBounds(startX, startY, width, height) || !inBounds(goalX, goalY, width, height)) {
            System.err.println(String.format("[A*] OOB start/goal: start=(%d,%d) goal=(%d,%d) dims=(%d,%d)", startX,
                    startY, goalX, goalY, width, height));
            return Collections.emptyList();
        }
        if (grid[goalX][goalY]) { // goal blocked
            System.err.println(String.format("[A*] Goal blocked at (%d,%d)", goalX, goalY));
            return Collections.emptyList();
        }

        System.err.println(String.format("[A*] findPath start (%d,%d) -> goal (%d,%d) grid=%dx%d", startX, startY,
                goalX, goalY, width, height));

        PriorityQueue<Node> openList = new PriorityQueue<>(Comparator.comparingDouble(n -> n.f));
        boolean[][] closed = new boolean[width][height];
        double[][] gScore = new double[width][height];
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                gScore[x][y] = Double.POSITIVE_INFINITY;
            }
        }

        Node startNode = new Node(startX, startY, null, 0, heuristic(startX, startY, goalX, goalY));
        gScore[startX][startY] = 0.0;
        openList.add(startNode);

        int expansions = 0;
        while (!openList.isEmpty()) {
            Node current = openList.poll();
            if (current.x == goalX && current.y == goalY) {
                List<Node> path = reconstructPath(current);
                System.err.println(String.format("[A*] Path found expansions=%d length=%d cost=%.1f", expansions,
                        path.size(), current.g));
                return path;
            }

            if (closed[current.x][current.y]) {
                continue; // Skip stale entries
            }
            closed[current.x][current.y] = true;
            expansions++;

            for (int i = 0; i < 4; i++) {
                int nx = current.x + DX[i];
                int ny = current.y + DY[i];
                if (!isValidMove(nx, ny, grid) || closed[nx][ny]) {
                    continue;
                }

                double tentativeG = current.g + 1.0; // uniform cost
                if (tentativeG < gScore[nx][ny]) {
                    gScore[nx][ny] = tentativeG;
                    Node neighbor = new Node(nx, ny, current, tentativeG, heuristic(nx, ny, goalX, goalY));
                    openList.add(neighbor);
                }
            }
        }

        System.err.println(String.format("[A*] No path found. expansions=%d", expansions));
        return Collections.emptyList(); // No path found
    }

    private boolean isValidMove(int x, int y, boolean[][] grid) {
        return inBounds(x, y, grid.length, grid[0].length) && !grid[x][y];
    }

    private boolean inBounds(int x, int y, int w, int h) {
        return x >= 0 && y >= 0 && x < w && y < h;
    }

    private double heuristic(int x1, int y1, int x2, int y2) {
        return Math.abs(x1 - x2) + Math.abs(y1 - y2); // Manhattan distance
    }

    private List<Node> reconstructPath(Node node) {
        List<Node> path = new ArrayList<>();
        while (node != null) {
            path.add(node);
            node = node.parent;
        }
        Collections.reverse(path);
        return path;
    }
}
