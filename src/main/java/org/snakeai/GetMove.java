package org.snakeai;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

public class GetMove {
    // Engine mapping inferred from runtime: 0=UP, 1=DOWN, 2=LEFT, 3=RIGHT
    // Keep these authoritative for all movement logic
    private static final int[] DX = { 0, 0, -1, 1 };
    private static final int[] DY = { -1, 1, 0, 0 };

    /**
     * Decide the next move using A* towards the target. If no path exists, pick a
     * safe fallback.
     * If the apple is harmful (appleValue <= -4), avoid moving closer to it and
     * pick a safe move that
     * increases Manhattan distance from the apple when possible.
     *
     * @param startX     my head x
     * @param startY     my head y
     * @param targetX    apple x
     * @param targetY    apple y
     * @param grid       occupancy grid (true = blocked). grid.length = width,
     *                   grid[0].length = height
     * @param astar      A* instance
     * @param appleValue nullable; if unknown, pass null and we'll assume it's
     *                   safe/positive
     * @return direction index: 0=UP, 1=RIGHT, 2=DOWN, 3=LEFT
     */
    // public static int computeBestMove(int startX, int startY, int targetX, int
    // targetY,
    // boolean[][] grid, Astar astar, Double appleValue) {
    // boolean appleIsLethal = appleValue != null && appleValue <= -4.0;
    // boolean appleIsNegative = appleValue != null && appleValue < 0.0;

    // if (!appleIsLethal && !appleIsNegative) {
    // // Try to path to the apple
    // java.util.List<Node> path = astar.findPath(startX, startY, targetX, targetY,
    // grid);
    // if (path != null && path.size() >= 2) {
    // Node next = path.get(1); // immediate step
    // return dirFromDelta(next.x - startX, next.y - startY);
    // }
    // }

    // // Fallback: choose the safest move. If the apple is harmful, prefer moves
    // // increasing distance.
    // return chooseSafeMove(startX, startY, targetX, targetY, grid, appleIsLethal
    // || appleIsNegative);
    // }

    public static int computeBestMove(int hx, int hy, int ax, int ay, boolean[][] grid, Astar astar,
            Double appleValue) {
        return computeBestMove(hx, hy, ax, ay, grid, astar, appleValue, null);
    }

    // Overload that considers predicted opponent head hazard cells for survival
    // fallback
    public static int computeBestMove(int hx, int hy, int ax, int ay, boolean[][] grid, Astar astar,
            Double appleValue, boolean[][] headHazards) {
        return computeBestMove(hx, hy, ax, ay, grid, astar, appleValue, headHazards, null);
    }

    // Full overload with optional currentDir to discourage risky turns in tight
    // space
    public static int computeBestMove(int hx, int hy, int ax, int ay, boolean[][] grid, Astar astar,
            Double appleValue, boolean[][] headHazards, Integer currentDir) {
        boolean appleIsLethal = appleValue != null && appleValue <= -4.0;
        boolean appleIsNegative = appleValue != null && appleValue < 0.0;
        System.err.println(String.format("[MOVE] hx,hy=(%d,%d) ax,ay=(%d,%d) appleVal=%s lethal=%b negative=%b", hx, hy,
                ax, ay, String.valueOf(appleValue), appleIsLethal, appleIsNegative));

        if (!appleIsLethal && !appleIsNegative) {
            List<Node> path = astar.findPath(hx, hy, ax, ay, grid);
            if (path != null && path.size() >= 2) {
                Node next = path.get(1); // first move after current head
                int dirA;
                if (next.x < hx)
                    dirA = 2; // LEFT
                else if (next.x > hx)
                    dirA = 3; // RIGHT
                else if (next.y < hy)
                    dirA = 0; // UP
                else if (next.y > hy)
                    dirA = 1; // DOWN
                else
                    dirA = -1;

                // Evaluate survival score for all candidate directions; in tight spaces,
                // avoid risky turns even if A* suggests them.
                int headSpace = floodFillReachable(hx, hy, grid, headHazards, 400);
                boolean tightSpace = headSpace <= 25; // threshold can be tuned
                int rev = (currentDir == null) ? -1
                        : ((currentDir == 0) ? 1 : (currentDir == 1) ? 0 : (currentDir == 2) ? 3 : 2);

                int bestDir = -1;
                int bestScore = Integer.MIN_VALUE;
                int dirAScore = Integer.MIN_VALUE;
                int dirAExits = -1;
                for (int d = 0; d < 4; d++) {
                    int score = computeSurvivalScore(hx, hy, d, ax, ay, grid, headHazards);
                    if (score == Integer.MIN_VALUE)
                        continue; // blocked or hazardous
                    // Penalize direction changes in tight spaces
                    if (tightSpace && currentDir != null) {
                        if (d == rev)
                            score -= 1000; // never reverse
                        else if (!dEquals(d, currentDir))
                            score -= 5; // small penalty to turn
                    }
                    if (d == dirA) {
                        dirAScore = score;
                        int nx = hx + DX[d];
                        int ny = hy + DY[d];
                        dirAExits = countExits(nx, ny, grid, headHazards);
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        bestDir = d;
                    }
                }

                // If A* dir is unsafe (no exits) or much worse than the best survival dir,
                // override with survival dir
                int aMargin = 10; // required advantage to override A*
                if (bestDir != -1) {
                    if (dirA == -1 || dirAExits == 0 || bestScore >= dirAScore + aMargin) {
                        System.err.println(String.format(
                                "[MOVE] Overriding A* dir=%d with survival dir=%d (scores: A*=%d, best=%d, headSpace=%d, tight=%b)",
                                dirA, bestDir, dirAScore, bestScore, headSpace, tightSpace));
                        return bestDir;
                    }
                }

                return dirA;
            }
            System.err.println("[MOVE] A* produced no usable step; using survival fallback.");
            int survival = chooseSurvivalMove(hx, hy, ax, ay, grid, headHazards, -1);
            if (survival != -1) {
                System.err.println(String.format("[MOVE] Survival fallback chosen dir=%d", survival));
                return survival;
            }
        }

        // Fallback: pick a safe move; if apple is harmful, prefer moves that increase
        // distance, but prioritize survival if available
        int safe = chooseSurvivalMove(hx, hy, ax, ay, grid, headHazards, -1);
        if (safe == -1) {
            safe = chooseSafeMove(hx, hy, ax, ay, grid, appleIsLethal || appleIsNegative);
        }
        System.err.println(String.format("[MOVE] Safe fallback chosen dir=%d", safe));
        return safe;
    }

    private static int chooseSafeMove(int x, int y, int targetX, int targetY, boolean[][] grid, boolean avoidTarget) {
        int bestDir = -1;
        int bestScore = Integer.MIN_VALUE;
        int width = grid.length;
        int height = grid[0].length;

        for (int dir = 0; dir < 4; dir++) {
            int nx = x + DX[dir];
            int ny = y + DY[dir];
            if (!inBounds(nx, ny, width, height) || grid[nx][ny]) {
                System.err.println(String.format("[SAFE] dir=%d blocked/out nx,ny=(%d,%d)", dir, nx, ny));
                continue; // unsafe
            }

            // Simple heuristic: free-neighborhood count + distance preference
            int free = countFreeNeighbors(nx, ny, grid);
            int dist = manhattan(nx, ny, targetX, targetY);
            int score = free;
            // If we're avoiding the target (bad apple), prefer increasing distance, else
            // decreasing distance
            score += avoidTarget ? dist : -dist;
            System.err.println(String.format("[SAFE] dir=%d nx,ny=(%d,%d) free=%d dist=%d score=%d", dir, nx, ny, free,
                    dist, score));

            if (score > bestScore) {
                bestScore = score;
                bestDir = dir;
            }
        }

        // If no safe move, return UP as a last resort
        return bestDir >= 0 ? bestDir : 0;
    }

    // Public variant that excludes a forbidden direction (e.g., reverse move)
    public static int chooseSafeMoveExcluding(int x, int y, int targetX, int targetY, boolean[][] grid,
            boolean avoidTarget, int forbiddenDir) {
        int bestDir = -1;
        int bestScore = Integer.MIN_VALUE;
        int width = grid.length;
        int height = grid[0].length;

        for (int dir = 0; dir < 4; dir++) {
            if (dir == forbiddenDir)
                continue;
            int nx = x + DX[dir];
            int ny = y + DY[dir];
            if (!inBounds(nx, ny, width, height) || grid[nx][ny]) {
                System.err.println(String.format("[SAFE-X] dir=%d forbidden=%d blocked/out nx,ny=(%d,%d)", dir,
                        forbiddenDir, nx, ny));
                continue; // unsafe
            }
            int free = countFreeNeighbors(nx, ny, grid);
            int dist = manhattan(nx, ny, targetX, targetY);
            int score = free + (avoidTarget ? dist : -dist);
            System.err.println(String.format("[SAFE-X] dir=%d nx,ny=(%d,%d) free=%d dist=%d score=%d", dir, nx, ny,
                    free, dist, score));
            if (score > bestScore) {
                bestScore = score;
                bestDir = dir;
            }
        }

        if (bestDir >= 0) {
            System.err.println(String.format("[SAFE-X] chosen dir=%d (excludes %d)", bestDir, forbiddenDir));
            return bestDir;
        }
        // fallback: try generic safe move (may return forbidden); avoid it if so
        int generic = chooseSafeMove(x, y, targetX, targetY, grid, avoidTarget);
        if (generic != forbiddenDir)
            return generic;
        // final fallback: pick first non-forbidden direction within bounds (even if
        // blocked)
        for (int dir = 0; dir < 4; dir++) {
            if (dir == forbiddenDir)
                continue;
            int nx = x + DX[dir];
            int ny = y + DY[dir];
            if (inBounds(nx, ny, width, height))
                return dir;
        }
        // As a last resort (shouldn't happen), return UP unless it's forbidden; else
        // RIGHT
        return forbiddenDir == 0 ? 1 : 0;
    }

    // Choose a move that avoids cells marked as headHazard (potential opponent next
    // heads).
    // Returns -1 if no safe move found under these constraints.
    public static int chooseSafeMoveAvoiding(int x, int y, int targetX, int targetY, boolean[][] grid,
            boolean avoidTarget, boolean[][] headHazards, int forbiddenDir) {
        int bestDir = -1;
        int bestScore = Integer.MIN_VALUE;
        int width = grid.length;
        int height = grid[0].length;

        for (int dir = 0; dir < 4; dir++) {
            if (dir == forbiddenDir)
                continue;
            int nx = x + DX[dir];
            int ny = y + DY[dir];
            if (!inBounds(nx, ny, width, height) || grid[nx][ny]) {
                System.err.println(String.format("[HAZ] dir=%d blocked/out nx,ny=(%d,%d)", dir, nx, ny));
                continue; // unsafe due to walls/bodies
            }
            if (headHazards != null && nx >= 0 && ny >= 0 && nx < width && ny < height && headHazards[nx][ny]) {
                System.err.println(String.format("[HAZ] dir=%d avoided head-on hazard at (%d,%d)", dir, nx, ny));
                continue; // avoid potential head-on
            }
            int free = countFreeNeighbors(nx, ny, grid);
            int dist = manhattan(nx, ny, targetX, targetY);
            int score = free + (avoidTarget ? dist : -dist);
            System.err.println(String.format("[HAZ] dir=%d nx,ny=(%d,%d) free=%d dist=%d score=%d", dir, nx, ny,
                    free, dist, score));

            if (score > bestScore) {
                bestScore = score;
                bestDir = dir;
            }
        }

        return bestDir; // -1 if none
    }

    // Pick the best move; avoid hazards if possible. If every legal move is hazardous,
    // choose the "least bad" based on survival scoring with a strong hazard penalty.
    public static int chooseBestMoveWithHazardFallback(int x, int y, int targetX, int targetY, boolean[][] grid,
            boolean[][] headHazards, int forbiddenDir) {
        // First try strict avoidance
        int strict = chooseSafeMoveAvoiding(x, y, targetX, targetY, grid, false, headHazards, forbiddenDir);
        if (strict != -1) return strict;

        int width = grid.length;
        int height = grid[0].length;
        int bestDir = -1;
        int bestScore = Integer.MIN_VALUE;
        final int HAZARD_PENALTY = 200; // large but finite to allow tie-breaking by space

        for (int dir = 0; dir < 4; dir++) {
            if (dir == forbiddenDir) continue;
            int nx = x + DX[dir];
            int ny = y + DY[dir];
            if (!inBounds(nx, ny, width, height) || grid[nx][ny]) {
                System.err.println(String.format("[HAZ-FB] dir=%d blocked/out nx,ny=(%d,%d)", dir, nx, ny));
                continue;
            }
            boolean isHaz = headHazards != null && nx >= 0 && ny >= 0 && nx < width && ny < height && headHazards[nx][ny];
            int space = floodFillReachable(nx, ny, grid, null, 400); // ignore hazards to gauge raw space
            int exits = countExits(nx, ny, grid, null);
            int free = countFreeNeighbors(nx, ny, grid);
            int dist = manhattan(nx, ny, targetX, targetY);
            int score = 0;
            score += Math.min(space, 200) * 2;
            score += exits * 5;
            score += free * 2;
            score += -dist;
            if (isHaz) score -= HAZARD_PENALTY;
            System.err.println(String.format("[HAZ-FB] dir=%d nx,ny=(%d,%d) haz=%b space=%d exits=%d free=%d dist=%d score=%d",
                    dir, nx, ny, isHaz, space, exits, free, dist, score));

            if (score > bestScore) {
                bestScore = score;
                bestDir = dir;
            }
        }
        return bestDir; // may still be -1 if truly stuck
    }

    // Compute survival score for moving from (x,y) in direction dir.
    // Returns Integer.MIN_VALUE if move is invalid or hazardous.
    private static int computeSurvivalScore(int x, int y, int dir, int targetX, int targetY, boolean[][] grid,
            boolean[][] headHazards) {
        int width = grid.length;
        int height = grid[0].length;
        int nx = x + DX[dir];
        int ny = y + DY[dir];
        if (!inBounds(nx, ny, width, height) || grid[nx][ny])
            return Integer.MIN_VALUE;
        if (headHazards != null && nx >= 0 && ny >= 0 && nx < width && ny < height && headHazards[nx][ny])
            return Integer.MIN_VALUE;

        int freeNeighbors = countFreeNeighbors(nx, ny, grid);
        int exitsNext = countExits(nx, ny, grid, headHazards);
        int space = floodFillReachable(nx, ny, grid, headHazards, 400);
        int dist = manhattan(nx, ny, targetX, targetY);

        int score = 0;
        score += Math.min(space, 200) * 2;
        score += exitsNext * 5;
        score += freeNeighbors * 2;
        score += -dist;
        if (exitsNext == 0)
            score -= 50;
        return score;
    }

    private static boolean dEquals(int a, int b) {
        return a == b;
    }

    // Survival-aware fallback: maximize reachable space and avoid head hazards.
    private static int chooseSurvivalMove(int x, int y, int targetX, int targetY, boolean[][] grid,
            boolean[][] headHazards, int forbiddenDir) {
        int bestDir = -1;
        int bestScore = Integer.MIN_VALUE;
        int width = grid.length;
        int height = grid[0].length;

        for (int dir = 0; dir < 4; dir++) {
            if (dir == forbiddenDir)
                continue;
            int nx = x + DX[dir];
            int ny = y + DY[dir];
            if (!inBounds(nx, ny, width, height) || grid[nx][ny]) {
                System.err.println(String.format("[SURV] dir=%d blocked/out nx,ny=(%d,%d)", dir, nx, ny));
                continue;
            }
            if (headHazards != null && nx >= 0 && ny >= 0 && nx < width && ny < height && headHazards[nx][ny]) {
                System.err.println(String.format("[SURV] dir=%d avoided head hazard at (%d,%d)", dir, nx, ny));
                continue;
            }

            int freeNeighbors = countFreeNeighbors(nx, ny, grid);
            int exitsNext = countExits(nx, ny, grid, headHazards);
            int space = floodFillReachable(nx, ny, grid, headHazards, 400);
            int dist = manhattan(nx, ny, targetX, targetY);

            int score = 0;
            score += Math.min(space, 200) * 2; // reachable area
            score += exitsNext * 5; // branching options next turn
            score += freeNeighbors * 2; // local breathing room
            score += -dist; // mild pull toward target
            if (exitsNext == 0)
                score -= 50; // strong penalty for cul-de-sac

            System.err.println(String.format(
                    "[SURV] dir=%d nx,ny=(%d,%d) space=%d exits=%d free=%d dist=%d score=%d",
                    dir, nx, ny, space, exitsNext, freeNeighbors, dist, score));

            if (score > bestScore) {
                bestScore = score;
                bestDir = dir;
            }
        }

        return bestDir;
    }

    private static int countExits(int x, int y, boolean[][] grid, boolean[][] headHazards) {
        int width = grid.length;
        int height = grid[0].length;
        int count = 0;
        for (int i = 0; i < 4; i++) {
            int nx = x + DX[i];
            int ny = y + DY[i];
            if (!inBounds(nx, ny, width, height) || grid[nx][ny])
                continue;
            if (headHazards != null && nx >= 0 && ny >= 0 && nx < width && ny < height && headHazards[nx][ny])
                continue;
            count++;
        }
        return count;
    }

    private static int floodFillReachable(int sx, int sy, boolean[][] grid, boolean[][] headHazards, int cap) {
        int width = grid.length;
        int height = grid[0].length;
        boolean[][] visited = new boolean[width][height];
        Deque<int[]> dq = new ArrayDeque<>();
        dq.add(new int[] { sx, sy });
        visited[sx][sy] = true;
        int count = 0;
        while (!dq.isEmpty() && count < cap) {
            int[] p = dq.poll();
            int x = p[0], y = p[1];
            count++;
            for (int i = 0; i < 4; i++) {
                int nx = x + DX[i];
                int ny = y + DY[i];
                if (!inBounds(nx, ny, width, height))
                    continue;
                if (visited[nx][ny])
                    continue;
                if (grid[nx][ny])
                    continue;
                if (headHazards != null && headHazards[nx][ny])
                    continue;
                visited[nx][ny] = true;
                dq.add(new int[] { nx, ny });
            }
        }
        return count;
    }

    private static int countFreeNeighbors(int x, int y, boolean[][] grid) {
        int width = grid.length;
        int height = grid[0].length;
        int count = 0;
        for (int i = 0; i < 4; i++) {
            int nx = x + DX[i];
            int ny = y + DY[i];
            if (inBounds(nx, ny, width, height) && !grid[nx][ny])
                count++;
        }
        return count;
    }

    private static boolean inBounds(int x, int y, int w, int h) {
        return x >= 0 && y >= 0 && x < w && y < h;
    }

    private static int manhattan(int x1, int y1, int x2, int y2) {
        return Math.abs(x1 - x2) + Math.abs(y1 - y2);
    }

    // Removed unused dirFromDelta helper
}
