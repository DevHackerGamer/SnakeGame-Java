package org.snakeai;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import za.ac.wits.snake.DevelopmentAgent;

public class MyAgent extends DevelopmentAgent {

    public static void main(String args[]) {
        MyAgent agent = new MyAgent();
        MyAgent.start(agent, args);
    }

    @Override
    public void run() {
        System.err.println("[AGENT] Starting run()...");
        System.err.println("[ENV] user.dir=" + System.getProperty("user.dir"));
        System.err.println("[AGENT] Starting run()...");
        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
        try {
            String initString = br.readLine();
            System.err.println("[INIT] Raw init line: " + initString);
            String[] temp = initString.split(" ");
            int nSnakes = Integer.parseInt(temp[0]);
            System.err.println("[INIT] Parsed nSnakes=" + nSnakes);

            int turn = 0;
            int[] lastAppleXY = null; // track current apple position
            int appleSpawnTurn = 0; // turn index when current apple spawned

            while (true) {
                turn++;
                System.err.println("\n[TURN " + turn + "] Waiting for apple line...");
                String line = br.readLine();
                if (line == null || line.contains("Game Over")) {
                    System.err.println("[TURN " + turn + "] Stream ended or Game Over detected. Exiting loop.");
                    break;
                }

                String apple1 = line;
                System.err.println("[TURN " + turn + "] Apple raw line (also echoed to stdout): " + apple1);
                System.out.println(line);

                // Parse apple coordinates and optional apple value
                int[] appleXY = extractFirstPair(apple1);
                Double reportedAppleValue = extractAppleValue(apple1);
                if (appleXY != null) {
                    System.err.println(
                            "[TURN " + turn + "] Parsed apple coords: (" + appleXY[0] + "," + appleXY[1] + ")");
                } else {
                    System.err.println("[TURN " + turn + "] WARNING: Failed to parse apple coordinates.");
                }
                System.err.println("[TURN " + turn + "] Parsed (reported) apple value="
                        + (reportedAppleValue == null ? "<unknown>" : reportedAppleValue));

                // Establish or update apple spawn time and compute decayed value
                Double decayedAppleValue = null; // ceil(5 - 0.1 * age)
                if (appleXY != null) {
                    boolean newApple = (lastAppleXY == null) || appleXY[0] != lastAppleXY[0]
                            || appleXY[1] != lastAppleXY[1];
                    if (newApple) {
                        appleSpawnTurn = turn;
                        lastAppleXY = new int[] { appleXY[0], appleXY[1] };
                        System.err.println("[TURN " + turn + "] New apple detected -> spawnTurn=" + appleSpawnTurn);
                    }
                    int age = Math.max(0, turn - appleSpawnTurn);
                    double base = 5.0 - 0.1 * age;
                    decayedAppleValue = Math.ceil(base);
                    System.err.println("[TURN " + turn + "] Apple age=" + age + ", baseValue=" + base
                            + ", decayed(ceil)=" + decayedAppleValue);
                }

                // Read until we get a line that is just an integer: this is my snake number.
                String mySnakeNumLine;
                while (true) {
                    mySnakeNumLine = br.readLine();
                    System.err.println("[TURN " + turn + "] Read line for mySnakeNum: " + mySnakeNumLine);
                    System.out.println(mySnakeNumLine);
                    if (mySnakeNumLine == null || mySnakeNumLine.contains("Game Over")) {
                        // Stream ended or game over
                        line = null;
                        System.err.println(
                                "[TURN " + turn + "] Stream ended or Game Over while searching for mySnakeNum.");
                        break;
                    }
                    mySnakeNumLine = mySnakeNumLine.trim();
                    if (mySnakeNumLine.matches("\\d+")) {
                        System.err.println("[TURN " + turn + "] Detected mySnakeNum line: " + mySnakeNumLine);
                        break;
                    }
                    // Not the snake number line (likely coordinates or metadata); skip and continue
                    System.err.println(
                            "[TURN " + turn + "] Skipping non-integer line while searching for my snake number.");
                }
                if (line == null) {
                    System.err.println("[TURN " + turn + "] Breaking out due to null line/Game Over.");
                    break;
                }
                int mySnakeNum = Integer.parseInt(mySnakeNumLine);
                System.err.println("[TURN " + turn + "] My snake index: " + mySnakeNum);

                // Gather snake bodies, find my head and my full chain; also collect opponent
                // heads
                List<int[]> allCoords = new ArrayList<>();
                int myHeadX = -1, myHeadY = -1;
                List<int[]> myChain = null;
                List<int[]> opponentHeads = new ArrayList<>();
                List<List<int[]>> opponentChains = new ArrayList<>();
                for (int i = 0; i < nSnakes; i++) {
                    String snakeLine = br.readLine();
                    System.err.println("[TURN " + turn + "] Snake[" + i + "] raw line: " + snakeLine);
                    if (snakeLine == null) {
                        System.err.println("[TURN " + turn + "] WARNING: Null snake line encountered at index " + i);
                        break;
                    }
                    boolean isAlive = snakeLine.toLowerCase().startsWith("alive");
                    // Parse only comma-separated coordinate pairs from the snake lines
                    List<int[]> commaCoords = extractAllCommaPairs(snakeLine);

                    // comma pairs are only links in the chain, build the actual chain:

                    List<int[]> snakeChain = buildChainFromLinks(commaCoords);
                    if (i == mySnakeNum) {
                        if (!commaCoords.isEmpty()) {
                            int[] head = commaCoords.get(0); // first actual coordinate pair after metadata
                            myHeadX = head[0];
                            myHeadY = head[1];
                            System.err.println(
                                    "[TURN " + turn + "] My head detected at (" + myHeadX + "," + myHeadY + ")");
                        } else {
                            System.err.println("[TURN " + turn + "] WARNING: Could not parse my head coords.");
                        }
                        myChain = snakeChain;
                    } else {
                        if (isAlive && !commaCoords.isEmpty()) {
                            int[] oppHead = commaCoords.get(0);
                            opponentHeads.add(new int[] { oppHead[0], oppHead[1] });
                            opponentChains.add(snakeChain);
                            System.err.println("[TURN " + turn + "] Opponent head detected at (" + oppHead[0] + ","
                                    + oppHead[1] + ")");
                        }
                    }
                    // Collect all snake body coordinates as obstacles
                    System.err.println(
                            "[TURN " + turn + "] Snake[" + i + "] parsed " + snakeChain.size()
                                    + " coordinate(s) (comma pairs).");
                    allCoords.addAll(snakeChain);
                }
                System.err.println("[TURN " + turn + "] Total parsed body coordinates: " + allCoords.size());

                // Determine if the apple is contested ONLY when BOTH our head and an opponent
                // head are orthogonally adjacent (Manhattan distance == 1). This prevents
                // unnecessary evasive moves when we're far from the apple.
                boolean appleContested = false;
                if (appleXY != null) {
                    boolean myAdjacentToApple = (myHeadX >= 0 && myHeadY >= 0)
                            && manhattan(myHeadX, myHeadY, appleXY[0], appleXY[1]) == 1;
                    boolean oppAdjacentToApple = false;
                    if (!opponentHeads.isEmpty()) {
                        for (int[] oh : opponentHeads) {
                            if (oh != null && manhattan(oh[0], oh[1], appleXY[0], appleXY[1]) == 1) {
                                oppAdjacentToApple = true;
                                break;
                            }
                        }
                    }
                    appleContested = myAdjacentToApple && oppAdjacentToApple;
                    System.err.println("[TURN " + turn + "] Apple adjacency: myAdj=" + myAdjacentToApple
                            + ", oppAdj=" + oppAdjacentToApple + ", contested=" + appleContested);
                }
                // Build grid bounds from seen coordinates; default to 50x50 if unknown
                int[] dims = new int[] { Integer.parseInt(temp[1]), Integer.parseInt(temp[2]) };
                int width = dims[0];
                int height = dims[1];
                System.err.println("[TURN " + turn + "] Estimated board dims: width=" + width + ", height=" + height);
                boolean[][] grid = new boolean[width][height];
                // Mark obstacles (snake bodies)
                int obstacleCells = 0;
                for (int[] xy : allCoords) {
                    int x = xy[0], y = xy[1];
                    if (inBounds(x, y, width, height)) {
                        if (!grid[x][y]) {
                            grid[x][y] = true;
                            obstacleCells++;
                        }
                    }
                }
                System.err.println("[TURN " + turn + "] Unique obstacle cells marked: " + obstacleCells);

                // Predict next-step hazard cells based on opponent heads' possible moves
                boolean[][] headHazards = new boolean[width][height];
                if (myHeadX >= 0 && myHeadY >= 0) {
                    final int[] DX = { 0, 0, -1, 1 }; // UP, DOWN, LEFT, RIGHT
                    final int[] DY = { -1, 1, 0, 0 };
                    // Consider only relatively nearby opponents to avoid over-conservatism
                    int oppCount = Math.min(opponentHeads.size(), opponentChains.size());
                    for (int i = 0; i < oppCount; i++) {
                        int[] oh = opponentHeads.get(i);
                        List<int[]> ochain = opponentChains.get(i);
                        if (oh == null || ochain == null || ochain.isEmpty())
                            continue;
                        // Limit to heads near us (Manhattan within 4)
                        if (manhattan(myHeadX, myHeadY, oh[0], oh[1]) > 4)
                            continue;
                        // Infer opponent current direction to exclude reverse
                        Integer oDir = inferCurrentDirection(ochain);
                        int reverse = (oDir == null) ? -1 : oppositeDirection(oDir);
                        for (int dir = 0; dir < 4; dir++) {
                            if (dir == reverse)
                                continue; // they can't reverse
                            int nx = oh[0] + DX[dir];
                            int ny = oh[1] + DY[dir];
                            if (!inBounds(nx, ny, width, height))
                                continue;
                            if (grid[nx][ny])
                                continue; // cannot move into an occupied body cell
                            headHazards[nx][ny] = true;
                        }
                    }
                }

                // Decide move using A*
                int move;
                if (myHeadX >= 0 && myHeadY >= 0 && appleXY != null) {
                    // Use our decayed value as the authoritative value
                    Double planningAppleValue = decayedAppleValue;
                    boolean appleLethal = planningAppleValue != null && planningAppleValue <= -4.0;
                    boolean appleNegative = planningAppleValue != null && planningAppleValue < 0.0;
                    // If contested by an opponent, avoid the apple for this move by treating it as
                    // slightly negative
                    Double effectiveAppleValue = planningAppleValue;
                    if (appleContested && (effectiveAppleValue == null || effectiveAppleValue >= 0.0)) {
                        effectiveAppleValue = -0.1; // mark as temporarily unsafe
                    }
                    boolean effectiveLethal = effectiveAppleValue != null && effectiveAppleValue <= -4.0;
                    boolean effectiveNegative = effectiveAppleValue != null && effectiveAppleValue < 0.0;
                    System.err.println("[TURN " + turn + "] Planning move from (" + myHeadX + "," + myHeadY
                            + ") to apple (" + appleXY[0] + "," + appleXY[1] + ")");
                    System.err.println("[TURN " + turn + "] Apple status (decayed): value=" + planningAppleValue
                            + ", lethal=" + appleLethal + ", negative=" + appleNegative + ", contested="
                            + appleContested + ")");
                    if (!equalsNullable(effectiveAppleValue, planningAppleValue)) {
                        System.err.println("[TURN " + turn + "] Effective apple value adjusted to "
                                + String.valueOf(effectiveAppleValue)
                                + " due to contestation (avoid this turn). EffectiveNegative=" + effectiveNegative);
                    }
                    Astar astar = new Astar();
                    move = GetMove.computeBestMove(myHeadX, myHeadY, appleXY[0], appleXY[1], grid, astar,
                            effectiveAppleValue, headHazards);

                    // Prevent 180° reverse moves (which break the snake)
                    Integer currentDir = inferCurrentDirection(myChain);
                    if (currentDir != null) {
                        int oppositeDir = oppositeDirection(currentDir);
                        if (move == oppositeDir) {
                            boolean avoidTarget = effectiveLethal || effectiveNegative;
                            // Try hazard-aware alt first
                            int alt = GetMove.chooseSafeMoveAvoiding(myHeadX, myHeadY, appleXY[0], appleXY[1], grid,
                                    avoidTarget, headHazards, oppositeDir);
                            if (alt == -1) {
                                alt = GetMove.chooseSafeMoveExcluding(myHeadX, myHeadY, appleXY[0], appleXY[1], grid,
                                        avoidTarget, oppositeDir);
                            }
                            System.err.println("[TURN " + turn + "] Reverse prevented. currentDir="
                                    + dirToString(currentDir) + ", opposite=" + dirToString(oppositeDir)
                                    + ", alt=" + alt + " (" + dirToString(alt) + ")");
                            move = alt;
                        }
                    }

                    // Avoid head-on collisions: if our chosen next cell is a headHazard, pick an
                    // alt
                    int nextX = myHeadX, nextY = myHeadY;
                    switch (move) {
                        case 0 -> nextY -= 1; // UP
                        case 1 -> nextY += 1; // DOWN
                        case 2 -> nextX -= 1; // LEFT
                        case 3 -> nextX += 1; // RIGHT
                        default -> {
                        }
                    }
                    if (inBounds(nextX, nextY, width, height) && headHazards[nextX][nextY]) {
                        boolean avoidTarget = effectiveLethal || effectiveNegative;
                        Integer currentDir2 = inferCurrentDirection(myChain);
                        int forbidden = currentDir2 == null ? -1 : oppositeDirection(currentDir2);
                        int alt = GetMove.chooseSafeMoveAvoiding(myHeadX, myHeadY, appleXY[0], appleXY[1], grid,
                                avoidTarget, headHazards, forbidden);
                        if (alt != -1) {
                            System.err.println("[TURN " + turn
                                    + "] Head-on hazard detected for chosen move. Switching to alt=" + alt + " ("
                                    + dirToString(alt) + ")");
                            move = alt;
                        } else {
                            System.err.println("[TURN " + turn
                                    + "] Head-on hazard detected but no safe alternative found. Keeping move.");
                        }
                    }
                    System.err.println("[TURN " + turn + "] Computed move: " + move + " (" + dirToString(move) + ")");
                } else {
                    // Fallback random safe move near origin if parsing failed
                    move = new Random().nextInt(4);
                    System.err.println("[TURN " + turn + "] Fallback random move due to missing data: " + move + " ("
                            + dirToString(move) + ")");
                }
                System.out.println(move);
                System.out.flush();
                System.err.println("[TURN " + turn + "] Move output to stdout complete.\n");
            }
        } catch (IOException e) {
            System.err.println("[ERROR] IOException in run(): " + e.getMessage());
            e.printStackTrace(System.err);
        }
        // Don't close the BufferedReader as it will close System.in
    }

    // Utilities
    private static final Pattern PAIR_PATTERN = Pattern.compile("(-?\\d+)\\D+(-?\\d+)");
    // Strictly matches comma-separated coordinate pairs like "x,y" in snake lines
    private static final Pattern COMMA_PAIR_PATTERN = Pattern.compile("(-?\\d+)\\s*,\\s*(-?\\d+)");

    private static List<int[]> buildChainFromLinks(List<int[]> links) {
        List<int[]> chain = new ArrayList<>();
        if (links == null || links.isEmpty()) {
            return chain;
        }

        // Always start with the first coordinate (typically the head)
        int[] prev = links.get(0);
        chain.add(new int[] { prev[0], prev[1] });

        // For each subsequent link, fill in all intermediate cells along straight
        // segments
        for (int i = 1; i < links.size(); i++) {
            int[] next = links.get(i);
            int x0 = prev[0], y0 = prev[1];
            int x1 = next[0], y1 = next[1];

            if (x0 == x1) {
                // Vertical segment: step through y
                int step = (y1 > y0) ? 1 : -1;
                for (int y = y0 + step; y != y1 + step; y += step) {
                    chain.add(new int[] { x0, y });
                }
            } else if (y0 == y1) {
                // Horizontal segment: step through x
                int step = (x1 > x0) ? 1 : -1;
                for (int x = x0 + step; x != x1 + step; x += step) {
                    chain.add(new int[] { x, y0 });
                }
            } else {
                // Should not happen for a snake: segments must be axis-aligned
                System.err.println("[CHAIN] WARNING: Non-straight segment from (" + x0 + "," + y0 + ") to (" + x1
                        + "," + y1 + ")");
                break;
            }
            prev = next;
        }
        return chain;
    }

    private static int[] extractFirstPair(String s) {
        if (s == null)
            return null;
        Matcher m = PAIR_PATTERN.matcher(s);
        if (m.find()) {
            try {
                int x = Integer.parseInt(m.group(1));
                int y = Integer.parseInt(m.group(2));
                return new int[] { x, y };
            } catch (NumberFormatException ignored) {
                System.err.println("[PARSE] NumberFormatException while parsing first pair: " + ignored.getMessage());
            }
        }
        return null;
    }

    // Note: extractAllPairs removed (unused)

    // Extract strictly comma-separated coordinate pairs (e.g., "13,39") from a line
    private static List<int[]> extractAllCommaPairs(String s) {
        List<int[]> out = new ArrayList<>();
        if (s == null)
            return out;
        Matcher m = COMMA_PAIR_PATTERN.matcher(s);
        while (m.find()) {
            try {
                int x = Integer.parseInt(m.group(1));
                int y = Integer.parseInt(m.group(2));
                out.add(new int[] { x, y });
            } catch (NumberFormatException ignored) {
                System.err.println("[PARSE] NumberFormatException while parsing comma pair: " + ignored.getMessage());
            }
        }
        return out;
    }

    private static Double extractAppleValue(String s) {
        if (s == null)
            return null;
        // Look for something like "value: <number>" or trailing number; if absent,
        // return null
        Pattern valPattern = Pattern.compile("value\\s*[:=]\\s*(-?\\d+(?:\\.\\d+)?)", Pattern.CASE_INSENSITIVE);
        Matcher m = valPattern.matcher(s);
        if (m.find()) {
            try {
                return Double.valueOf(m.group(1));
            } catch (NumberFormatException ignored) {
                System.err.println("[PARSE] NumberFormatException while parsing apple value: " + ignored.getMessage());
            }
        }
        return null;
    }

    private static boolean inBounds(int x, int y, int w, int h) {
        return x >= 0 && y >= 0 && x < w && y < h;
    }

    // Infer current movement direction from the first two cells of my chain.
    // Mapping used across project: 0=UP,1=DOWN,2=LEFT,3=RIGHT
    // Returns that code or null if not inferrable.
    private static Integer inferCurrentDirection(List<int[]> myChain) {
        if (myChain == null || myChain.size() < 2)
            return null;
        int[] head = myChain.get(0);
        int[] neck = myChain.get(1);
        // If moving UP, the neck cell lies just below the head (same x, y+1)
        if (neck[0] == head[0] && neck[1] == head[1] + 1)
            return 0; // UP
        // If moving DOWN, the neck is just above the head (same x, y-1)
        if (neck[0] == head[0] && neck[1] == head[1] - 1)
            return 1; // DOWN
        // If moving LEFT, the neck is to the right of the head (x+1, same y)
        if (neck[0] == head[0] + 1 && neck[1] == head[1])
            return 2; // LEFT
        // If moving RIGHT, the neck is to the left of the head (x-1, same y)
        if (neck[0] == head[0] - 1 && neck[1] == head[1])
            return 3; // RIGHT
        return null;
    }

    private static int oppositeDirection(int dir) {
        return switch (dir) {
            case 0 -> 1; // UP -> DOWN
            case 1 -> 0; // DOWN -> UP
            case 2 -> 3; // LEFT -> RIGHT
            case 3 -> 2; // RIGHT -> LEFT
            default -> dir;
        };
    }

    private static String dirToString(int d) {
        return switch (d) {
            case 0 -> "UP";
            case 1 -> "DOWN";
            case 2 -> "LEFT";
            case 3 -> "RIGHT";
            default -> "UNKNOWN";
        };
    }

    private static boolean equalsNullable(Double a, Double b) {
        if (a == null && b == null)
            return true;
        if (a == null || b == null)
            return false;
        return Double.doubleToLongBits(a) == Double.doubleToLongBits(b);
    }

    // Manhattan distance helper (orthogonal steps only). Useful for checking
    // adjacency without counting diagonals.
    private static int manhattan(int x1, int y1, int x2, int y2) {
        return Math.abs(x1 - x2) + Math.abs(y1 - y2);
    }
}
