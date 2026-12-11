package org.goplanit.algorithms.shortest;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import org.goplanit.network.layer.macroscopic.MacroscopicNetworkLayerUtils;
import org.goplanit.utils.graph.Edge;
import org.goplanit.utils.graph.Vertex;
import org.goplanit.utils.mode.Mode;
import org.goplanit.utils.network.layer.MacroscopicNetworkLayer;
import org.goplanit.utils.network.layer.physical.LinkSegment;
import org.goplanit.utils.path.SimpleDirectedPath;
import org.goplanit.utils.path.SimpleDirectedPathFactoryImpl;

/**
 * Ready-made shortest searches that run breadth first, on {@link ShortestPathBreadthFirst}, around where they start:
 * the vertices within a distance of a vertex, and the link segments a mode can reach from a link segment
 * <pre>
 * // the nodes within 25 m of a node, along any link, whichever way it runs
 * var reached = ShortestPathBreadthFirstUtils.findShortestConnections(node, edge -&gt; true, vertex -&gt; true, 25.0);
 * reached.getCostToReach(otherNode); // its distance in metres, if reached
 * </pre>
 * <p>
 * Breadth first means the search goes outwards a step at a time and looks at a vertex or link segment again when it
 * finds a shorter way to it, so the distances it gives are the shortest. Unlike the searches by search type
 * ({@link ShortestSearchType}), such as {@link ShortestPathDijkstra}, it needs no costs for the whole network, keeps
 * only what it reaches and can stop at a maximum distance. The searches are here so every caller asks the same search
 * rather than setting up its own.
 * </p>
 *
 * @author markr
 */
public final class ShortestPathBreadthFirstUtils {

  /**
   * The shortest connections a mode can make from a link segment, found breadth first, in the traffic direction, over
   * the link segments it may use, never turning back along the link it just came along, and turning only where the
   * given condition allows
   *
   * @param start link segment to start from
   * @param mode travelling, only over link segments allowing it
   * @param canTurnAlso true when the search may also turn from the first link segment onto the second
   * @param canContinueOn true for a link segment reached that the search may continue beyond; the start is always
   *                      continued on
   * @param maximumDistanceMeters furthest a link segment may be reached, from where the start ends
   * @return the link segments reached, the start included, each with the shortest connection to it and its distance
   *         from where the start ends, in metres
   */
  private static ShortestPathBreadthFirstResult<LinkSegment> findShortestConnectionsForModeWithoutTurningBack(
      final LinkSegment start,
      final Mode mode,
      final BiPredicate<LinkSegment, LinkSegment> canTurnAlso,
      final Predicate<LinkSegment> canContinueOn,
      final double maximumDistanceMeters) {
    return ShortestPathBreadthFirst.<LinkSegment>executeAlongEdgeSegments(start, true,
        (from, onto) ->
            onto.isModeAllowed(mode) && onto.getParent() != from.getParent() && canTurnAlso.test(from, onto),
        canContinueOn, segment -> segment.getParent().getLengthMeters(), maximumDistanceMeters);
  }

  /** Not instantiable, everything is static */
  private ShortestPathBreadthFirstUtils() {
  }

  /**
   * Find, breadth first, the shortest connections from a vertex to the vertices within a distance, over the edges that
   * may be followed, such as the links a motorised road mode may use, in either direction, one-way or not
   *
   * @param <V> type of the vertices
   * @param source vertex to start from
   * @param canFollow true for an edge the connections may follow
   * @param canReach true for a vertex a connection may reach and pass
   * @param maximumDistanceMeters furthest a vertex reached may be
   * @return the vertices reached, the source included, with their distances in metres and the connections to them
   */
  public static <V extends Vertex> ShortestPathBreadthFirstResult<V> findShortestConnections(
      V source,
      Predicate<? super Edge> canFollow,
      Predicate<V> canReach,
      double maximumDistanceMeters) {
    return ShortestPathBreadthFirst.executeAlongEdges(source,
        edge -> canFollow.test(edge) ? edge.getLengthMeters() : Double.POSITIVE_INFINITY, canReach,
        maximumDistanceMeters);
  }

  /**
   * Find, breadth first, the shortest connections a mode can make from a link segment, in the traffic direction, over
   * the link segments it may continue on, such as the internal segments of a spatial intersection or the link segments
   * of a toll road, to those it may reach, such as the intersection's exits. It runs over link segments rather than
   * nodes, so a turn banned between two link segments is respected even when their node can be reached another way
   * <p>
   * The search never goes back along the link it just came along, nor onto the start's own link. Otherwise a mode
   * could get round a turn banned at a node by driving into a two-way link and straight back, which no driver does, and
   * a connection would count as one the mode can make. For example, from where a toll road is entered, the places it
   * is left that a car can reach along it, with the distance to each.
   * </p>
   *
   * @param layer holding the banned turns
   * @param start link segment to start from
   * @param mode travelling, only over link segments allowing it
   * @param canContinueOn true for a link segment reached that the search may continue beyond; the start is always
   *                      continued on
   * @param canReach true for a link segment the search may reach
   * @param respectBannedTurns when true a turn banned for the mode is not taken, when false banned turns are ignored
   * @return the link segments reached, the start included, each with the shortest connection to it and its distance
   *         from where the start ends, in metres
   */
  public static ShortestPathBreadthFirstResult<LinkSegment> findShortestConnectionsForMode(
      final MacroscopicNetworkLayer layer,
      final LinkSegment start,
      final Mode mode,
      final Predicate<LinkSegment> canContinueOn,
      final Predicate<LinkSegment> canReach,
      boolean respectBannedTurns) {
    return findShortestConnectionsForModeWithoutTurningBack(start, mode,
        (from, onto) -> onto.getParent() != start.getParent() && canReach.test(onto) &&
            !(respectBannedTurns && MacroscopicNetworkLayerUtils.isTurnBannedForMode(layer, from, onto, mode)),
        canContinueOn, Double.POSITIVE_INFINITY);
  }

  /**
   * Find, breadth first, the shortest connection a mode can make from one link segment to another, in the traffic
   * direction, over the link segments it may use, never turning back along the link it just came along, within a
   * distance. Unlike {@link #findShortestConnectionsForMode} it may come back onto the start's own link, in its other
   * direction, and banned turns are not looked at
   * <p>
   * For example, from the link segment a bus stops at the end of, to the stop on the other side of the road: the
   * connection is the way round a block, back along the same road where the stop is in the middle of it. The search
   * runs over link segments, as a search over nodes cannot pass the node beyond the stop twice, going and coming back.
   * </p>
   *
   * @param from link segment to start from
   * @param to link segment to reach
   * @param mode travelling, only over link segments allowing it
   * @param maximumDistanceMeters longest the connection may be from where the start ends, the end included
   * @return the link segments of the connection, the start and the end included, null when there is none within the
   *         distance
   */
  public static List<LinkSegment> findShortestConnectionForMode(
      final LinkSegment from, final LinkSegment to, final Mode mode, final double maximumDistanceMeters) {
    var result = findShortestConnectionsForModeWithoutTurningBack(
        from, mode, (segment, onto) -> true, segment -> segment != to, maximumDistanceMeters);
    return result.getReached().contains(to) ? result.getEntitiesOnConnectionTo(to) : null;
  }

  /**
   * Replace a path by the shortest connection a mode can make between the same two link segments, see
   * {@link #findShortestConnectionForMode}, when the connection's length is closer to a target distance than the
   * path's length is. The connection replacing the path runs from where {@code from} ends, {@code to} included, as the
   * path does
   * <p>
   * For example, a path of 20 m and a target of 380 m: a connection of 400 m is 20 m off the target, the path 360 m, so
   * the connection replaces the path; with a target of 30 m the path is 10 m off and stays. A connection longer than
   * the target plus the path's distance from it cannot be closer to the target, so the search goes no further, 740 m
   * and 40 m in the example. Without a target, the shortest connection replaces the path whenever there is one.
   * </p>
   *
   * @param path to replace, from where {@code from} ends, {@code to} included
   * @param from link segment the path and connection start after
   * @param to link segment the path and connection end with
   * @param mode travelling, only over link segments allowing it
   * @param targetDistanceMeters the distance to come closest to, null when there is none
   * @return the connection when it is closer to the target than the path, otherwise the path
   */
  public static SimpleDirectedPath replaceByShortestConnectionForModeIfCloserToTarget(
      final SimpleDirectedPath path,
      final LinkSegment from,
      final LinkSegment to,
      final Mode mode,
      final Double targetDistanceMeters) {
    double pathMeters = path.computeLengthKm() * 1000;
    double pathOffTargetMeters =
        targetDistanceMeters == null ? Double.POSITIVE_INFINITY : Math.abs(pathMeters - targetDistanceMeters);
    double maximumDistanceMeters =
        targetDistanceMeters == null ? Double.POSITIVE_INFINITY : targetDistanceMeters + pathOffTargetMeters;
    var connection = findShortestConnectionForMode(from, to, mode, maximumDistanceMeters);
    if (connection == null) {
      return path;
    }
    var connectionPath = new SimpleDirectedPathFactoryImpl().createNew();
    connection.subList(1, connection.size()).forEach(connectionPath::append);
    if (targetDistanceMeters == null) {
      return connectionPath;
    }
    double connectionOffTargetMeters = Math.abs(connectionPath.computeLengthKm() * 1000 - targetDistanceMeters);
    return connectionOffTargetMeters < pathOffTargetMeters ? connectionPath : path;
  }
}
