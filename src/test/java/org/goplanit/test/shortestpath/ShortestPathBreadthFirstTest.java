package org.goplanit.test.shortestpath;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.goplanit.algorithms.shortest.ShortestPathBreadthFirst;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.network.layer.macroscopic.AccessGroupPropertiesFactory;
import org.goplanit.test.LayerTestBase;
import org.goplanit.utils.graph.Edge;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.misc.IterableUtils;
import org.goplanit.utils.mode.Mode;
import org.goplanit.utils.mode.PredefinedModeType;
import org.goplanit.utils.network.layer.macroscopic.MacroscopicLinkSegment;
import org.goplanit.utils.network.layer.macroscopic.MacroscopicLinkSegmentType;
import org.goplanit.utils.network.layer.physical.Node;
import org.goplanit.utils.path.SimpleDirectedPathFactoryImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.goplanit.algorithms.shortest.ShortestPathBreadthFirstUtils;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the shortest search over the part of a graph around where it starts, along edges in either direction and
 * along edge segments with turns that can be refused, and the shortest connection of a mode without turning back.
 * Costs are link lengths in km
 *
 * @author markr
 */
public class ShortestPathBreadthFirstTest extends LayerTestBase {

  /** the network of the layer */
  private MacroscopicNetwork network;

  /** bus, the mode the connections are for */
  private Mode bus;

  /** a road buses may use */
  private MacroscopicLinkSegmentType road;

  /** a one-way road from a to b of the given length */
  private void oneWayRoad(int a, int b, double lengthKm) {
    link(a, b, road, null).setLengthKm(lengthKm);
  }

  /** a two-way road between a and b of the given length */
  private void twoWayRoad(int a, int b, double lengthKm) {
    twoWay(a, b, road).setLengthKm(lengthKm);
  }

  /**
   * A one-way block 0-&gt;1-&gt;2-&gt;3-&gt;0 of 100 m sides with a two-way road 0-4 of 25 m off it, see
   * {@link #connectionGoesRoundTheBlock()}
   */
  private void createOneWayBlockWithTwoWayRoadOff() {
    node(0, 100);
    node(100, 100);
    node(100, 200);
    node(0, 200);
    node(0, 75);
    oneWayRoad(0, 1, 0.1);
    oneWayRoad(1, 2, 0.1);
    oneWayRoad(2, 3, 0.1);
    oneWayRoad(3, 0, 0.1);
    twoWayRoad(0, 4, 0.025);
  }

  @BeforeEach
  public void setUp() {
    network = new MacroscopicNetwork(IdGroupingToken.collectGlobalToken());
    layer = network.getTransportLayers().getFactory().registerNew();
    bus = network.getModes().getFactory().registerNew(PredefinedModeType.BUS);
    layer.registerSupportedMode(bus);
    road = layer.getLinkSegmentTypes().getFactory().registerNew("road", 1800, 180);
    AccessGroupPropertiesFactory.createOnLinkSegmentType(road, 50, List.of(bus));
  }

  /** one-way link from a to b of the given length */
  private void oneWay(int a, int b, double lengthKm) {
    oneWay(a, b).setLengthKm(lengthKm);
  }

  /** the length of an edge */
  private static double lengthKm(Edge edge) {
    return edge.getLengthKm();
  }

  /** the length of the link of a segment */
  private static double lengthKm(MacroscopicLinkSegment segment) {
    return segment.getParent().getLengthKm();
  }

  // ALONG EDGES

  /**
   * The shortest way from 0 to 1 passes 2, over two links of 1 km, rather than the direct link of 3 km. Link 1-2 is
   * one-way towards 2 and is still used against its direction
   * <pre>
   *   0 -------3------> 1
   *    \1             /
   *     --> 2 <--1---       2-1 one-way from 1 to 2
   * </pre>
   */
  @Test
  public void alongEdgesFindsTheShortestEvenOverMoreLinks() {
    createNodes(3);
    oneWay(0, 1, 3);
    oneWay(0, 2, 1);
    oneWay(1, 2, 1);

    var result = ShortestPathBreadthFirst.<Node>executeAlongEdges(
        nodes.get(0), ShortestPathBreadthFirstTest::lengthKm, node -> true, Double.POSITIVE_INFINITY);

    assertEquals(2, result.getCostToReach(nodes.get(1)), 1e-9);
    assertEquals(List.of(nodes.get(0), nodes.get(2), nodes.get(1)), result.getEntitiesOnConnectionTo(nodes.get(1)));
  }

  /**
   * A vertex beyond the maximum cost is not reached, and a vertex that may not be reached is neither reached nor
   * passed
   * <pre>
   *   0 --1--> 1 --1--> 2 --1--> 3
   * </pre>
   */
  @Test
  public void alongEdgesStopsAtTheMaximumCostAndAtVerticesItMayNotReach() {
    createNodes(4);
    oneWay(0, 1, 1);
    oneWay(1, 2, 1);
    oneWay(2, 3, 1);

    var withinTwo = ShortestPathBreadthFirst.<Node>executeAlongEdges(
        nodes.get(0), ShortestPathBreadthFirstTest::lengthKm, node -> true, 2);
    assertEquals(Set.of(nodes.get(0), nodes.get(1), nodes.get(2)), withinTwo.getReached());
    assertFalse(withinTwo.isReached(nodes.get(3)));
    assertEquals(Double.MAX_VALUE, withinTwo.getCostToReach(nodes.get(3)));

    var notThroughOne = ShortestPathBreadthFirst.<Node>executeAlongEdges(
        nodes.get(0), ShortestPathBreadthFirstTest::lengthKm, node -> node != nodes.get(1), Double.POSITIVE_INFINITY);
    assertEquals(Set.of(nodes.get(0)), notThroughOne.getReached());
  }

  /** An edge with an infinite cost is not followed */
  @Test
  public void alongEdgesSkipsEdgesWithInfiniteCost() {
    createNodes(2);
    oneWay(0, 1, 1);

    var result = ShortestPathBreadthFirst.<Node>executeAlongEdges(
        nodes.get(0), edge -> Double.POSITIVE_INFINITY, node -> true, Double.POSITIVE_INFINITY);

    assertEquals(Set.of(nodes.get(0)), result.getReached());
  }

  /**
   * The shortest connections over the links that may be followed, in either direction: link 0-1 may not be followed,
   * so 1 is reached from 0 over 2, 2 km, though both links on that way are one-way towards 0. With 1.5 km as the
   * furthest, 1 is not reached at all
   * <pre>
   *   0 -------1------> 1      0-1 not followed
   *    ^              /
   *     \--- 2 <-----          1-2 and 2-0 one-way, 1 km each
   * </pre>
   */
  @Test
  public void shortestConnectionsFollowOnlyTheLinksAllowedInEitherDirection() {
    createNodes(3);
    var direct = oneWay(0, 1);
    direct.setLengthKm(1);
    oneWay(1, 2, 1);
    oneWay(2, 0, 1);

    var result = ShortestPathBreadthFirstUtils.findShortestConnections(
        nodes.get(0), edge -> edge != direct, node -> true, 5000);
    var withinOneAndAHalf = ShortestPathBreadthFirstUtils.findShortestConnections(
        nodes.get(0), edge -> edge != direct, node -> true, 1500);

    assertEquals(2000, result.getCostToReach(nodes.get(1)), 1e-6);
    assertTrue(result.getEntitiesOnConnectionTo(nodes.get(1)).contains(nodes.get(2)));
    assertEquals(Set.of(nodes.get(0), nodes.get(2)), withinOneAndAHalf.getReached());
  }

  // ALONG EDGE SEGMENTS

  /**
   * From the end of segment 0-1, both 1-2-4 and 1-3-4 lead to 4, but the turn from 2-4 onto 4-5 is refused. The
   * segment 4-5 is still reached, over 3, at the cost of 1-3 and 3-4. A search that looks at each vertex once would
   * miss it, having reached 4 over 2 first
   * <pre>
   *            2
   *          /   \
   *   0 --> 1     4 --> 5      all one-way to the right, 1 km each
   *          \   /
   *            3
   * </pre>
   */
  @Test
  public void alongEdgeSegmentsFindsAWayAroundARefusedTurn() {
    createNodes(6);
    oneWay(0, 1, 1);
    oneWay(1, 2, 1);
    oneWay(1, 3, 1);
    oneWay(2, 4, 1);
    oneWay(3, 4, 1);
    oneWay(4, 5, 1);
    var refusedFrom = segment(2, 4);
    var refusedOnto = segment(4, 5);

    var result = ShortestPathBreadthFirst.<MacroscopicLinkSegment>executeAlongEdgeSegments(segment(0, 1), true,
        (from, onto) -> !(from == refusedFrom && onto == refusedOnto), segment -> true,
        ShortestPathBreadthFirstTest::lengthKm, Double.POSITIVE_INFINITY);

    assertEquals(0, result.getCostToReach(segment(0, 1)), 1e-9);
    assertEquals(0, result.getCostToReach(segment(1, 2)), 1e-9);
    assertEquals(2, result.getCostToReach(segment(4, 5)), 1e-9);
    assertEquals(List.of(segment(0, 1), segment(1, 3), segment(3, 4), segment(4, 5)),
        result.getEntitiesOnConnectionTo(segment(4, 5)));
  }

  /**
   * A segment reached that may not be continued on ends the search there
   * <pre>
   *   0 --> 1 --> 2 --> 3
   * </pre>
   */
  @Test
  public void alongEdgeSegmentsStopsAtSegmentsItMayNotContinueOn() {
    createNodes(4);
    oneWay(0, 1, 1);
    oneWay(1, 2, 1);
    oneWay(2, 3, 1);
    var last = segment(1, 2);

    var result = ShortestPathBreadthFirst.<MacroscopicLinkSegment>executeAlongEdgeSegments(segment(0, 1), true,
        (from, onto) -> true, segment -> segment != last, ShortestPathBreadthFirstTest::lengthKm,
        Double.POSITIVE_INFINITY);

    assertEquals(Set.of(segment(0, 1), segment(1, 2)), result.getReached());
  }

  // AGAINST EDGE SEGMENTS

  /**
   * Back from the start of segment 4-5, both 2-4 and 3-4 come into 4, but coming from 2-4 onto 4-5 is refused. The
   * segment 0-1 is still reached, back over 3, at the cost of 3-4 and 1-3; 1-2 is not, since it only leads onto 2-4
   * <pre>
   *            2
   *          /   \
   *   0 --> 1     4 --> 5      all one-way to the right, 1 km each
   *          \   /
   *            3
   * </pre>
   */
  @Test
  public void againstEdgeSegmentsFindsAWayAroundARefusedTurn() {
    createNodes(6);
    oneWay(0, 1, 1);
    oneWay(1, 2, 1);
    oneWay(1, 3, 1);
    oneWay(2, 4, 1);
    oneWay(3, 4, 1);
    oneWay(4, 5, 1);
    var refusedFrom = segment(2, 4);
    var refusedOnto = segment(4, 5);

    var result = ShortestPathBreadthFirst.<MacroscopicLinkSegment>executeAlongEdgeSegments(segment(4, 5), false,
        (from, onto) -> !(from == refusedFrom && onto == refusedOnto), segment -> true,
        ShortestPathBreadthFirstTest::lengthKm, Double.POSITIVE_INFINITY);

    assertEquals(0, result.getCostToReach(segment(4, 5)), 1e-9);
    assertEquals(0, result.getCostToReach(segment(3, 4)), 1e-9);
    assertEquals(2, result.getCostToReach(segment(0, 1)), 1e-9);
    assertFalse(result.getReached().contains(segment(2, 4)));
    assertFalse(result.getReached().contains(segment(1, 2)));
    assertEquals(List.of(segment(4, 5), segment(3, 4), segment(1, 3), segment(0, 1)),
        result.getEntitiesOnConnectionTo(segment(0, 1)));
  }

  /**
   * A segment reached that may not be continued on ends the search back there
   * <pre>
   *   0 --> 1 --> 2 --> 3
   * </pre>
   */
  @Test
  public void againstEdgeSegmentsStopsAtSegmentsItMayNotContinueOn() {
    createNodes(4);
    oneWay(0, 1, 1);
    oneWay(1, 2, 1);
    oneWay(2, 3, 1);
    var last = segment(1, 2);

    var result = ShortestPathBreadthFirst.<MacroscopicLinkSegment>executeAlongEdgeSegments(segment(2, 3), false,
        (from, onto) -> true, segment -> segment != last, ShortestPathBreadthFirstTest::lengthKm,
        Double.POSITIVE_INFINITY);

    assertEquals(Set.of(segment(2, 3), segment(1, 2)), result.getReached());
  }

  // CONNECTION WITHOUT TURNING BACK

  /**
   * From a stop's link back onto its other direction, the connection goes round the block beyond the stop's node
   * <pre>
   *   3 &lt;--100-- 2
   *   |          ^
   *  100        100       block one-way 0-&gt;1-&gt;2-&gt;3-&gt;0
   *   v          |
   *   0 --100--&gt; 1
   *   |
   *   25                  two-way 0-4
   *   |
   *   4
   * </pre>
   */
  @Test
  public void connectionGoesRoundTheBlock() {
    createOneWayBlockWithTwoWayRoadOff();

    var connection = ShortestPathBreadthFirstUtils.findShortestConnectionForMode(
        segment(4, 0), segment(0, 4), bus, Double.POSITIVE_INFINITY);

    assertEquals(List.of(segment(4, 0), segment(0, 1), segment(1, 2), segment(2, 3), segment(3, 0), segment(0, 4)),
        connection);
  }

  /**
   * From a stop's link in the middle of a road, the connection drives on to a loop beyond the next node and comes back
   * along the same road, passing that node twice, which a search over nodes cannot give
   * <pre>
   *                3
   *              ^   \
   *            100    100     loop one-way 1-&gt;2-&gt;3-&gt;1
   *            /       v
   *   4 -25- 0 --100-- 1 --100--&gt; 2      4-0 and 0-1 two-way
   * </pre>
   */
  @Test
  public void connectionComesBackAlongTheSameRoad() {
    createRoadWithLoopBeyondNextNode();

    var connection = ShortestPathBreadthFirstUtils.findShortestConnectionForMode(
        segment(4, 0), segment(0, 4), bus, Double.POSITIVE_INFINITY);

    assertEquals(List.of(segment(4, 0), segment(0, 1), segment(1, 2), segment(2, 3), segment(3, 1), segment(1, 0),
        segment(0, 4)), connection);
  }

  /**
   * The connection round the loop is 525 m from where the start ends, so within 300 m there is none, nor for a mode
   * the roads do not allow
   */
  @Test
  public void connectionBeyondTheDistanceOrForAnotherModeGivesNone() {
    createRoadWithLoopBeyondNextNode();
    var train = network.getModes().getFactory().registerNew(PredefinedModeType.TRAIN);

    assertNull(ShortestPathBreadthFirstUtils.findShortestConnectionForMode(segment(4, 0), segment(0, 4), bus, 300));
    assertNull(ShortestPathBreadthFirstUtils.findShortestConnectionForMode(
        segment(4, 0), segment(0, 4), train, Double.POSITIVE_INFINITY));
  }

  /**
   * From the end of a dead end there is no connection back onto the other direction without turning back
   * <pre>
   *   0 --25-- 1     two-way, 0 a dead end
   * </pre>
   */
  @Test
  public void connectionFromDeadEndGivesNone() {
    node(0, 100);
    node(0, 75);
    twoWayRoad(0, 1, 0.025);

    assertNull(ShortestPathBreadthFirstUtils.findShortestConnectionForMode(
        segment(1, 0), segment(0, 1), bus, Double.POSITIVE_INFINITY));
  }

  // REPLACED BY THE SHORTEST CONNECTION WHEN CLOSER TO THE TARGET

  /**
   * In the block of {@link #connectionGoesRoundTheBlock()}, the path turning back at node 0 is 0-&gt;4 alone, 25 m,
   * and the connection round the block 425 m. With a target of 400 m the connection is 25 m off and the path 375 m, so
   * the connection replaces the path
   */
  @Test
  public void connectionCloserToTargetReplacesPath() {
    createOneWayBlockWithTwoWayRoadOff();
    var path = new SimpleDirectedPathFactoryImpl().createNew(new ArrayDeque<>(List.of(segment(0, 4))));

    var kept = ShortestPathBreadthFirstUtils.replaceByShortestConnectionForModeIfCloserToTarget(
        path, segment(4, 0), segment(0, 4), bus, 400.0);

    assertEquals(List.of(segment(0, 1), segment(1, 2), segment(2, 3), segment(3, 0), segment(0, 4)),
        IterableUtils.asStream(kept).collect(Collectors.toList()));
  }

  /**
   * With a target of 230 m the connection is 195 m off and the path 205 m, so the connection replaces the path; with
   * 220 m the path is 195 m off and stays, the search going no further than 415 m; with 30 m the path is 5 m off
   */
  @Test
  public void pathStaysUnlessConnectionIsCloserToTarget() {
    createOneWayBlockWithTwoWayRoadOff();
    var path = new SimpleDirectedPathFactoryImpl().createNew(new ArrayDeque<>(List.of(segment(0, 4))));

    assertNotSame(path, ShortestPathBreadthFirstUtils.replaceByShortestConnectionForModeIfCloserToTarget(
        path, segment(4, 0), segment(0, 4), bus, 230.0));
    assertSame(path, ShortestPathBreadthFirstUtils.replaceByShortestConnectionForModeIfCloserToTarget(
        path, segment(4, 0), segment(0, 4), bus, 220.0));
    assertSame(path, ShortestPathBreadthFirstUtils.replaceByShortestConnectionForModeIfCloserToTarget(
        path, segment(4, 0), segment(0, 4), bus, 30.0));
  }

  /**
   * Without a target the connection round the block replaces the path
   */
  @Test
  public void withoutTargetAnyConnectionReplacesPath() {
    createOneWayBlockWithTwoWayRoadOff();
    var path = new SimpleDirectedPathFactoryImpl().createNew(new ArrayDeque<>(List.of(segment(0, 4))));

    assertNotSame(path, ShortestPathBreadthFirstUtils.replaceByShortestConnectionForModeIfCloserToTarget(
        path, segment(4, 0), segment(0, 4), bus, null));
  }

  /**
   * From a dead end there is no connection, see {@link #connectionFromDeadEndGivesNone()}, so even without a target the
   * path stays
   */
  @Test
  public void pathFromDeadEndStaysWithoutTarget() {
    node(0, 100);
    node(0, 75);
    twoWayRoad(0, 1, 0.025);
    var path = new SimpleDirectedPathFactoryImpl().createNew(new ArrayDeque<>(List.of(segment(0, 1))));

    assertSame(path, ShortestPathBreadthFirstUtils.replaceByShortestConnectionForModeIfCloserToTarget(
        path, segment(1, 0), segment(0, 1), bus, null));
  }

  /**
   * A two-way road 4-0-1-2 with a one-way loop 1-&gt;2-&gt;3-&gt;1 beyond node 1, see
   * {@link #connectionComesBackAlongTheSameRoad()}
   */
  private void createRoadWithLoopBeyondNextNode() {
    node(0, 0);
    node(100, 0);
    node(200, 0);
    node(150, 100);
    node(-25, 0);
    twoWayRoad(0, 1, 0.1);
    oneWayRoad(1, 2, 0.1);
    oneWayRoad(2, 3, 0.1);
    oneWayRoad(3, 1, 0.1);
    twoWayRoad(0, 4, 0.025);
  }
}
