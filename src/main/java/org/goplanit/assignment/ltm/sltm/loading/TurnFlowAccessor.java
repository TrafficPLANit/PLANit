package org.goplanit.assignment.ltm.sltm.loading;

import org.goplanit.utils.graph.directed.EdgeSegment;

/**
 * Interface to abstract out how turn flows are stored. Allows users to access
 * Network level turn flows based on original entry exit segment pairs and returns
 * the relevant turn flow information
 *
 * @author markr
 */
public interface TurnFlowAccessor {

  /**
   * Turn flow from the given entry segment to the given exit segment
   *
   * @param from entry segment of the turn
   * @param to exit segment of the turn
   * @return turn flow
   */
  public double getTurnFlow(EdgeSegment from, EdgeSegment to);
}
