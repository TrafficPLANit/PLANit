package org.goplanit.test.demands;

import org.goplanit.demands.discrete.DiscreteDemands;
import org.goplanit.demands.discrete.trip.Trip;
import org.goplanit.demands.discrete.util.DirectionBound;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.utils.id.IdGenerator;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.mode.PredefinedModeType;
import org.goplanit.utils.zoning.OdZone;
import org.goplanit.zoning.Zoning;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests that the copies of a trip, its own and those in a copy of the discrete demands, hold its start time, origin and
 * destination
 */
public class TripCopyTest {

  private DiscreteDemands discreteDemands;

  private OdZone origin;

  private OdZone destination;

  private Trip trip;

  @BeforeEach
  public void setUp() {
    IdGenerator.reset(IdGroupingToken.collectGlobalToken());
    var network = new MacroscopicNetwork(IdGroupingToken.collectGlobalToken());
    var car = network.getModes().getFactory().registerNew(PredefinedModeType.CAR);
    var zoning = new Zoning(IdGroupingToken.collectGlobalToken(), network);
    origin = zoning.getOdZones().getFactory().registerNew();
    destination = zoning.getOdZones().getFactory().registerNew();

    discreteDemands = new DiscreteDemands(IdGroupingToken.collectGlobalToken());
    var person = discreteDemands.getPersons().getFactory().registerNew();
    var tour = discreteDemands.getTours().getFactory().registerNew(person, true);
    trip = discreteDemands.getTrips().getFactory().registerNew(tour, DirectionBound.OUTBOUND, true);
    trip.setMode(car);
    trip.setStartTime(LocalTime.of(8, 15, 30));
    trip.setOrigin(origin);
    trip.setDestination(destination);
  }

  /** A shallow and a deep copy of a trip hold its start time, origin and destination */
  @Test
  public void testTripCopiesKeepStartTimeOriginAndDestination() {
    for (Trip copy : List.of((Trip) trip.shallowClone(), (Trip) trip.deepClone())) {
      assertEquals(LocalTime.of(8, 15, 30), copy.getStartTime());
      assertSame(origin, copy.getOrigin(false));
      assertSame(destination, copy.getDestination(false));
    }
  }

  /**
   * The trip in a deep copy of the discrete demands holds the trip's start time, origin and destination, the zones
   * being shared as the zoning is not part of the discrete demands
   */
  @Test
  public void testDiscreteDemandsDeepCopyKeepsTripStartTimeOriginAndDestination() {
    var copiedTrip = discreteDemands.deepClone().getTrips().get(trip.getId());
    assertEquals(LocalTime.of(8, 15, 30), copiedTrip.getStartTime());
    assertSame(origin, copiedTrip.getOrigin(false));
    assertSame(destination, copiedTrip.getDestination(false));
  }
}
