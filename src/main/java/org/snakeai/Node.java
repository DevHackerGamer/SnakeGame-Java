package org.snakeai;

import java.util.Objects;

public class Node {
    int x, y;
    Node parent;
    double g; // cost so far
    double h; // heuristic
    double f; // g + h

    public Node(int x, int y, Node parent, double g, double h) {
        this.x = x;
        this.y = y;
        this.parent = parent;
        this.g = g;
        this.h = h;
        this.f = g + h;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (!(o instanceof Node))
            return false;
        Node node = (Node) o;
        return x == node.x && y == node.y;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y);
    }

    @Override
    public String toString() {
        return String.format("Node(x=%d, y=%d, g=%.1f, h=%.1f, f=%.1f)", x, y, g, h, f);
    }
}
