package com.Harbinger.sporeaddon.client.mutation;

/** The window onto the graph: pan, zoom and the difference between a click and a drag. Plain numbers only. */
public final class GraphView {
    public static final float MIN_ZOOM = 0.45F;
    public static final float MAX_ZOOM = 2.5F;
    private static final float ZOOM_STEP = 1.15F;
    private static final double DRAG_THRESHOLD = 4;
    private static final float MARGIN = 6;

    private float left, top, width = 1, height = 1;
    private float centreX, centreY;
    private float zoom = 1;
    private double pressX, pressY;
    private boolean pressed, dragged;

    public void area(float left, float top, float width, float height) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
    }

    public boolean contains(double screenX, double screenY) {
        return screenX >= left && screenX < left + width && screenY >= top && screenY < top + height;
    }

    public float zoom() { return zoom; }

    public float toScreenX(float x) { return left + width / 2 + (x - centreX) * zoom; }

    public float toScreenY(float y) { return top + height / 2 + (y - centreY) * zoom; }

    public float toGraphX(double screenX) { return (float) (screenX - left - width / 2) / zoom + centreX; }

    public float toGraphY(double screenY) { return (float) (screenY - top - height / 2) / zoom + centreY; }

    /** Zooms by wheel notches. What is under the mouse stays under it. */
    public void zoomAt(double screenX, double screenY, double notches) {
        float x = toGraphX(screenX), y = toGraphY(screenY);
        zoom = clamp((float) (zoom * Math.pow(ZOOM_STEP, notches)), MIN_ZOOM, MAX_ZOOM);
        centreX += x - toGraphX(screenX);
        centreY += y - toGraphY(screenY);
    }

    /** The middle of the window stays over the graph, so it cannot get lost. */
    public void pan(double screenDX, double screenDY, MutationGraph graph) {
        float[] bounds = bounds(graph);
        centreX = clamp(centreX - (float) screenDX / zoom, bounds[0], bounds[2]);
        centreY = clamp(centreY - (float) screenDY / zoom, bounds[1], bounds[3]);
    }

    /** Shows the whole graph. */
    public void fit(MutationGraph graph) {
        float[] bounds = bounds(graph);
        centreX = (bounds[0] + bounds[2]) / 2;
        centreY = (bounds[1] + bounds[3]) / 2;
        float border = 2 * (MutationGraph.RADIUS + MARGIN);
        zoom = clamp(Math.min(width / (bounds[2] - bounds[0] + border), height / (bounds[3] - bounds[1] + border)), MIN_ZOOM, 1.5F);
    }

    private static float[] bounds(MutationGraph graph) {
        float[] bounds = {graph.x(0), graph.y(0), graph.x(0), graph.y(0)};
        for (int i = 1; i < graph.size; i++) {
            bounds[0] = Math.min(bounds[0], graph.x(i));
            bounds[1] = Math.min(bounds[1], graph.y(i));
            bounds[2] = Math.max(bounds[2], graph.x(i));
            bounds[3] = Math.max(bounds[3], graph.y(i));
        }
        return bounds;
    }

    /** The nearest node under the mouse, -1 for none. */
    public int nodeAt(MutationGraph graph, double screenX, double screenY) {
        if (!contains(screenX, screenY)) return -1;
        float x = toGraphX(screenX), y = toGraphY(screenY);
        float nearest = MutationGraph.RADIUS * MutationGraph.RADIUS;
        int found = -1;
        for (int i = 0; i < graph.size; i++) {
            float dx = graph.x(i) - x, dy = graph.y(i) - y;
            if (dx * dx + dy * dy <= nearest) {
                nearest = dx * dx + dy * dy;
                found = i;
            }
        }
        return found;
    }

    public void press(double screenX, double screenY) {
        pressX = screenX;
        pressY = screenY;
        pressed = true;
        dragged = false;
    }

    /** True once the mouse has left the place of the press. It stays a drag even if the mouse comes back. */
    public boolean move(double screenX, double screenY) {
        if (pressed && Math.hypot(screenX - pressX, screenY - pressY) >= DRAG_THRESHOLD) dragged = true;
        return pressed && dragged;
    }

    /** Ends the press. True if it was a click and not a drag. */
    public boolean release(double screenX, double screenY) {
        boolean click = pressed && !move(screenX, screenY);
        pressed = false;
        return click;
    }

    private static float clamp(float value, float min, float max) { return Math.max(min, Math.min(max, value)); }
}
