package com.Harbinger.sporeaddon.client.mutation;

/**
 * Soft physics of the tree: nodes push each other away, links are springs, a weak pull keeps everything around the core.
 * Node 0 is the core. Plain numbers only, nothing here knows about the game or the screen.
 */
public final class MutationGraph {
    public static final float RADIUS = 13;
    private static final float STEP = 1 / 120F;
    /** After a freeze the time is dropped instead of being caught up with. */
    private static final float MAX_FRAME = 0.1F;

    private static final float REPULSION = 52_000;
    private static final float PUSH_APART = 260;
    private static final float SPRING = 70;
    private static final float LENGTH = 46;
    private static final float PULL = 1.1F;
    /** The window is wider than it is high, so the graph gets flattened the same way. */
    private static final float PULL_DOWN = 2.8F;
    private static final float CORE_PULL = 14;
    private static final float DAMPING = 4.5F;
    private static final float MAX_SPEED = 900;
    private static final float DRIFT = 9;

    public final int size;
    private final int[] parents;
    private final float[] x, y, speedX, speedY, forceX, forceY;
    private float left;
    private double time;
    private int held = -1;
    private float heldX, heldY;

    /** {@code parents[i]} is the node that node i hangs on, -1 for the core. */
    public MutationGraph(int[] parents, float[] startX, float[] startY) {
        size = parents.length;
        this.parents = parents.clone();
        x = startX.clone();
        y = startY.clone();
        speedX = new float[size];
        speedY = new float[size];
        forceX = new float[size];
        forceY = new float[size];
    }

    public float x(int node) { return x[node]; }

    public float y(int node) { return y[node]; }

    public int parent(int node) { return parents[node]; }

    public boolean linked(int one, int other) { return parents[one] == other || parents[other] == one; }

    public void hold(int node, float toX, float toY) {
        held = node;
        heldX = toX;
        heldY = toY;
    }

    public void release() { held = -1; }

    public int held() { return held; }

    /** Lets the graph find its shape. */
    public void settle(float seconds) {
        for (int i = Math.round(seconds / STEP); i > 0; i--) step(false);
    }

    /** Runs whole steps only, so that the motion is the same at any frame rate. */
    public void advance(float seconds, boolean drift) {
        if (!(seconds > 0)) return;
        left += Math.min(seconds, MAX_FRAME);
        while (left >= STEP) {
            step(drift);
            left -= STEP;
        }
    }

    private void step(boolean drift) {
        time += STEP;
        for (int i = 0; i < size; i++) {
            float pull = i == 0 ? CORE_PULL : 1;
            forceX[i] = -x[i] * PULL * pull;
            forceY[i] = -y[i] * PULL_DOWN * pull;
            if (drift) {
                // Every node breathes at its own pace
                forceX[i] += (float) Math.sin(time * (0.7 + 0.07 * (i % 5)) + i * 2.4) * DRIFT;
                forceY[i] += (float) Math.cos(time * (0.6 + 0.09 * (i % 4)) + i * 1.7) * DRIFT;
            }
        }
        for (int i = 0; i < size; i++) {
            for (int j = i + 1; j < size; j++) repel(i, j);
            if (parents[i] >= 0) spring(i, parents[i]);
        }
        float keep = 1 / (1 + DAMPING * STEP);
        for (int i = 0; i < size; i++) {
            if (i == held) {
                // Follows the mouse closely, but never in one jump that would tear at the springs
                speedX[i] = limit((heldX - x[i]) * 25);
                speedY[i] = limit((heldY - y[i]) * 25);
            } else {
                speedX[i] = limit((speedX[i] + forceX[i] * STEP) * keep);
                speedY[i] = limit((speedY[i] + forceY[i] * STEP) * keep);
            }
            x[i] += speedX[i] * STEP;
            y[i] += speedY[i] * STEP;
        }
    }

    private static float limit(float speed) { return Math.max(-MAX_SPEED, Math.min(MAX_SPEED, speed)); }

    private void repel(int i, int j) {
        float dx = x[i] - x[j], dy = y[i] - y[j];
        float squared = dx * dx + dy * dy;
        float distance = (float) Math.sqrt(squared);
        if (distance < 0.01F) {
            // On top of each other there is no direction, so every pair has one of its own
            double angle = i * 2.399 + j;
            dx = (float) Math.cos(angle);
            dy = (float) Math.sin(angle);
            distance = 1;
        }
        float force = REPULSION / (squared + 400);
        float overlap = RADIUS * 2 + 4 - distance;
        if (overlap > 0) force += overlap * PUSH_APART;
        push(i, j, dx / distance * force, dy / distance * force);
    }

    private void spring(int i, int j) {
        float dx = x[i] - x[j], dy = y[i] - y[j];
        float distance = (float) Math.sqrt(dx * dx + dy * dy);
        if (distance < 0.01F) return;
        float force = (LENGTH - distance) * SPRING;
        push(i, j, dx / distance * force, dy / distance * force);
    }

    private void push(int i, int j, float fx, float fy) {
        forceX[i] += fx;
        forceY[i] += fy;
        forceX[j] -= fx;
        forceY[j] -= fy;
    }
}
