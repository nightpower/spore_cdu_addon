package com.Harbinger.sporeaddon.gametest;

import com.Harbinger.sporeaddon.SporeAddon;
import com.Harbinger.sporeaddon.client.mutation.GraphView;
import com.Harbinger.sporeaddon.client.mutation.MutationGraph;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The parts of the mutation tree screen that are only numbers and run without a client. */
@GameTestHolder(SporeAddon.MODID)
@PrefixGameTestTemplate(false)
public class MutationGraphTests {
    private static final String EMPTY = "gametest_empty";
    private static final int[] PARENTS = {-1, 0, 1, 2, 1, 0, 5, 6, 7, 0, 9, 10, 11, 0, 13, 14, 15, 0, 17};

    /** All nodes start {@code spread} apart from each other on a spiral. */
    private static MutationGraph graph(float spread) {
        float[] x = new float[PARENTS.length], y = new float[PARENTS.length];
        for (int i = 0; i < x.length; i++) {
            x[i] = (float) Math.cos(i * 2.4) * i * spread;
            y[i] = (float) Math.sin(i * 2.4) * i * spread;
        }
        return new MutationGraph(PARENTS, x, y);
    }

    private static float distance(MutationGraph graph, int one, int other) {
        return (float) Math.hypot(graph.x(one) - graph.x(other), graph.y(one) - graph.y(other));
    }

    private static void near(GameTestHelper helper, double actual, double expected, double tolerance, String what) {
        helper.assertTrue(Math.abs(actual - expected) <= tolerance, what + ": expected " + expected + ", got " + actual);
    }

    @GameTest(template = EMPTY)
    public static void graphSettlesFromOnePoint(GameTestHelper helper) {
        MutationGraph graph = graph(0);
        graph.settle(120);
        float[] x = new float[graph.size], y = new float[graph.size];
        for (int i = 0; i < graph.size; i++) {
            x[i] = graph.x(i);
            y[i] = graph.y(i);
            helper.assertTrue(Float.isFinite(x[i]) && Float.isFinite(y[i]), "node " + i + " is lost");
            for (int j = 0; j < i; j++) helper.assertTrue(distance(graph, i, j) > MutationGraph.RADIUS * 1.8F, "nodes " + i + " and " + j + " overlap");
        }
        graph.advance(0.1F, false);
        for (int i = 0; i < graph.size; i++) near(helper, Math.hypot(graph.x(i) - x[i], graph.y(i) - y[i]), 0, 0.01, "jitter of node " + i);
        // The idle motion stays small
        for (int frame = 0; frame < 1200; frame++) {
            graph.advance(1 / 60F, true);
            for (int i = 0; i < graph.size; i++) helper.assertTrue(Math.hypot(graph.x(i) - x[i], graph.y(i) - y[i]) < 12, "node " + i + " drifts away");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void graphIgnoresFrameRate(GameTestHelper helper) {
        MutationGraph slow = graph(9), fast = graph(9);
        for (int i = 0; i < 20 * 3; i++) slow.advance(1 / 20F, true);
        for (int i = 0; i < 240 * 3; i++) fast.advance(1 / 240F, true);
        for (int i = 0; i < slow.size; i++) {
            near(helper, slow.x(i), fast.x(i), 0.5, "x of node " + i);
            near(helper, slow.y(i), fast.y(i), 0.5, "y of node " + i);
        }
        // Nonsense from a clock does not break anything
        slow.advance(Float.NaN, true);
        slow.advance(-5, true);
        slow.advance(1.0E9F, true);
        helper.assertTrue(Float.isFinite(slow.x(3)), "broken by a strange frame time");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void draggedNodePullsItsNeighbours(GameTestHelper helper) {
        MutationGraph graph = graph(9);
        graph.settle(20);
        float neighbour = graph.x(11), home = graph.x(12);
        for (int i = 0; i < 180; i++) {
            graph.hold(12, home + 400, 0);
            graph.advance(1 / 60F, false);
        }
        near(helper, graph.x(12), home + 400, 1, "the node follows the mouse");
        helper.assertTrue(graph.x(11) > neighbour + 60, "the neighbour stays behind");
        graph.release();
        graph.settle(20);
        helper.assertTrue(distance(graph, 12, 0) < 250, "the node does not come back");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void viewConvertsCoordinates(GameTestHelper helper) {
        MutationGraph graph = graph(9);
        graph.settle(20);
        GraphView view = new GraphView();
        view.area(120, 45, 254, 135);
        view.fit(graph);
        for (int i = 0; i < graph.size; i++) {
            helper.assertTrue(view.contains(view.toScreenX(graph.x(i)), view.toScreenY(graph.y(i))), "node " + i + " is outside after fitting");
        }
        for (int notches : new int[]{-3, 5, 40, -100, 7}) {
            float x = view.toGraphX(200), y = view.toGraphY(70);
            view.zoomAt(200, 70, notches);
            near(helper, view.toGraphX(200), x, 0.01, "x under the mouse");
            near(helper, view.toGraphY(70), y, 0.01, "y under the mouse");
            near(helper, view.toScreenX(view.toGraphX(311)), 311, 0.01, "x there and back");
            near(helper, view.toScreenY(view.toGraphY(99)), 99, 0.01, "y there and back");
            helper.assertTrue(view.zoom() >= GraphView.MIN_ZOOM && view.zoom() <= GraphView.MAX_ZOOM, "zoom out of limits: " + view.zoom());
        }
        view.fit(graph);
        helper.assertTrue(view.nodeAt(graph, view.toScreenX(graph.x(4)), view.toScreenY(graph.y(4))) == 4, "the node is not found");
        helper.assertTrue(view.nodeAt(graph, 10, 10) == -1, "a node outside the window");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void clickIsNotADrag(GameTestHelper helper) {
        GraphView view = new GraphView();
        view.press(50, 50);
        helper.assertTrue(!view.move(52, 51), "a shaky hand is a drag");
        helper.assertTrue(view.release(52, 51), "a click is not a click");
        view.press(50, 50);
        helper.assertTrue(view.move(60, 50), "a drag is not a drag");
        helper.assertTrue(!view.release(50, 50), "a drag back to the start is a click");
        view.press(50, 50);
        helper.assertTrue(!view.release(90, 50), "a jump of the mouse is a click");
        helper.assertTrue(!view.release(50, 50), "a release without a press is a click");
        helper.succeed();
    }
}
