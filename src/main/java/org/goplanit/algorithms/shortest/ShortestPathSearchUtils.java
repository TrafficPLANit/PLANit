package org.goplanit.algorithms.shortest;

import java.util.function.Function;
import java.util.logging.Logger;

import org.goplanit.assignment.common.bush.RootedBush;
import org.goplanit.utils.graph.directed.DirectedVertex;
import org.goplanit.utils.graph.directed.EdgeSegment;

/**
 * Helpers for the shortest searches run by search type, one to all, all to one or one to one
 * ({@link ShortestSearchType}), such as {@link ShortestPathDijkstra}, {@link ShortestPathAStar} and the shortest
 * bushes: lambdas giving the vertex an edge segment leads to, and the edge segments a vertex goes on to, in the
 * direction of the search
 * <pre>
 * // a one to all search goes downstream: from an edge segment to its downstream vertex
 * var nextVertex = ShortestPathSearchUtils.getVertexFromEdgeSegmentLambda(ShortestSearchType.ONE_TO_ALL);
 * </pre>
 * <p>
 * The lambdas take their direction, upstream or downstream, from the search, not from the results it gives. Going
 * through the results needs the other direction, which the invert flag gives. The breadth-first searches around where
 * they start, which need no search type, are in {@link ShortestPathBreadthFirstUtils}.
 * </p>
 *
 * @author markr
 */
public final class ShortestPathSearchUtils {

  /** Default constructor */
  public ShortestPathSearchUtils() {
  }

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(ShortestPathSearchUtils.class.getCanonicalName());

  /**
   * The lambda giving the vertex an edge segment leads to in the direction of the search: its downstream vertex for a
   * one to all or one to one search, its upstream vertex for an all to one search
   *
   * @param shortestPathSearchType to base lambda on
   * @return lambda collecting vertex based on given edge segment
   */
  public static Function<EdgeSegment, DirectedVertex> getVertexFromEdgeSegmentLambda(
          ShortestSearchType shortestPathSearchType) {
    return getVertexFromEdgeSegmentLambda(shortestPathSearchType, false);
  }

  /**
   * Based on the bush configuration, collect the vertex of an edge segment (up or downstream) compatible with a
   * (shortest) path search. When the bush is not inverted, i.e., runs from a single origin to one or more
   * destinations, the downstream vertex is collected, otherwise the upstream vertex. The invertDirection parameter
   * swaps this direction.
   *
   * @param bush            based on the configuration of the bush determine which vertex to collect.
   * @param invertDirection flag to invert direction compared to "regular" result
   * @return lambda collecting vertex based on given edge segment
   */
  public static Function<EdgeSegment, DirectedVertex> getVertexFromEdgeSegmentLambda(
      RootedBush<?,?,?> bush, boolean invertDirection) {
    if (bush.isInverted()) {
      return getVertexFromEdgeSegmentLambda(ShortestSearchType.ALL_TO_ONE, invertDirection);
    } else {
      return getVertexFromEdgeSegmentLambda(ShortestSearchType.ONE_TO_ALL, invertDirection);
    }
  }

  /**
   * Based on the bush configuration, collect the vertex of an edge segment (up or downstream) compatible with a
   * (shortest) path search. When the bush is not inverted, i.e., runs from a single origin to one or more
   * destinations, the downstream vertex is collected, otherwise the upstream vertex.
   *
   * @param bush based on the configuration of the bush determine which vertex to collect.
   * @return lambda collecting vertex based on given edge segment
   */
  public static Function<EdgeSegment, DirectedVertex> getVertexFromEdgeSegmentLambda(RootedBush<?,?,?> bush) {
    return getVertexFromEdgeSegmentLambda(bush, false);
  }

  /**
   * Based on the search type we collect different vertex direction from edge segment (up or downstream) during
   * shortest path search. This method provides the Lambda that performs this collection.
   * 
   * @param shortestPathSearchType to base lambda on
   * @param invertDirection        flag to invert direction compared to "regular" result
   * @return lambda collecting vertex based on given edge segment
   */
  public static Function<EdgeSegment, DirectedVertex> getVertexFromEdgeSegmentLambda(
          ShortestSearchType shortestPathSearchType, boolean invertDirection) {
    switch (shortestPathSearchType) {
    case ONE_TO_ALL:
    case ONE_TO_ONE:
      return EdgeSegment.getVertexForEdgeSegmentLambda(invertDirection); // normally downstream unless inverted
    case ALL_TO_ONE:
      return EdgeSegment.getVertexForEdgeSegmentLambda(!invertDirection); // normally upstream unless inverted
    default:
      LOGGER.severe(String.format("Shortest path search type %s not supported by getVertexFromEdgeSegmentLambda",
              shortestPathSearchType));
      return null;
    }
  }

  /**
   * Based on the bush configuration, collect the edge segments of a vertex (entry or exit segments) compatible with a
   * (shortest) path search. When the bush is not inverted, i.e., runs from a single origin to one or more
   * destinations, the downstream edge segments are collected, otherwise the upstream edge segments. The
   * invertDirection parameter swaps this direction.
   * 
   * @param bush            to base lambda on
   * @param invertDirection flag to invert direction compared to "regular" result
   * @return lambda collecting edge segments in given direction based on vertex provided
   */
  public static Function<DirectedVertex, Iterable<? extends EdgeSegment>> getEdgeSegmentsInDirectionLambda(
      RootedBush<?,?,?> bush, boolean invertDirection) {
    if (bush.isInverted()) {
      return getEdgeSegmentsInDirectionLambda(ShortestSearchType.ALL_TO_ONE, invertDirection);
    } else {
      return getEdgeSegmentsInDirectionLambda(ShortestSearchType.ONE_TO_ALL, invertDirection);
    }
  }

  /**
   * Based on the bush configuration, collect the edge segments of a vertex (entry or exit segments) compatible with a
   * (shortest) path search. When the bush is not inverted, i.e., runs from a single origin to one or more
   * destinations, the downstream edge segments are collected, otherwise the upstream edge segments.
   * 
   * @param bush to base lambda on
   * @return lambda collecting edge segments in given direction based on vertex provided
   */
  public static Function<DirectedVertex, Iterable<? extends EdgeSegment>> getEdgeSegmentsInDirectionLambda(
      RootedBush<?,?,?> bush) {
    return getEdgeSegmentsInDirectionLambda(bush, false);
  }

  /**
   * Based on the search type we collect edge segments (up or downstream) for a given vertex. This method provides
   * the Lambda that performs this collection.
   * 
   * @param shortestPathSearchType to base lambda on
   * @return lambda collecting edge segments in given direction based on vertex provided
   */
  public static Function<DirectedVertex, Iterable<? extends EdgeSegment>> getEdgeSegmentsInDirectionLambda(
          ShortestSearchType shortestPathSearchType) {
    return getEdgeSegmentsInDirectionLambda(shortestPathSearchType, false);
  }

  /**
   * Based on the search type we collect edge segments (up or downstream) for a given vertex. This method provides
   * the Lambda that performs this collection.
   * 
   * @param shortestPathSearchType to base lambda on
   * @param invertDirection        flag to invert direction compared to "regular" result
   * @return lambda collecting edge segments in given direction based on vertex provided
   */
  public static Function<DirectedVertex, Iterable<? extends EdgeSegment>> getEdgeSegmentsInDirectionLambda(
          ShortestSearchType shortestPathSearchType, boolean invertDirection) {

    switch (shortestPathSearchType) {
    case ONE_TO_ALL:
    case ONE_TO_ONE:
      return DirectedVertex.getEdgeSegmentsForVertexLambda(invertDirection); // normally downstream, unless inverted
    case ALL_TO_ONE:
      return DirectedVertex.getEdgeSegmentsForVertexLambda(!invertDirection); // normally upstream, unless inverted
    default:
      LOGGER.severe(String.format("Shortest path search type %s not supported by getEdgeSegmentsInDirectionLambda",
              shortestPathSearchType));
      return null;
    }
  }
}
