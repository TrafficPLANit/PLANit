package org.goplanit.test.zoning;

import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.network.ServiceNetwork;
import org.goplanit.test.LayerTestBase;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.network.layer.macroscopic.MacroscopicLinkSegment;
import org.goplanit.utils.zoning.TransferZoneType;
import org.goplanit.utils.zoning.connectoid.ZoneConnectoidType;
import org.goplanit.zoning.Zoning;
import org.goplanit.utils.zoning.modifier.event.RemoveConnectoidAccessZoneEntryEvent;
import org.goplanit.utils.zoning.modifier.event.RemoveConnectoidEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Removing the transfer connectoids no service uses: at a node no service calls at, the entries serving public
 * transport vehicles are unused, entries on the same connectoid giving travellers access to or egress from another
 * zone are not. Then removing the dangling transfer zones: by default a zone no vehicle stops at, whatever access and
 * egress it has, as these serve no one without a vehicle to board or leave
 */
public class RemoveUnusedTransferConnectoidsTest extends LayerTestBase {

  /** zoning holding the transfer zones and connectoids */
  private Zoning zoning;

  /** service network whose only layer has no services */
  private ServiceNetwork serviceNetwork;

  /** the segment the connectoids give access to */
  private MacroscopicLinkSegment segment;

  /**
   * One layer with a one-way link A-&gt;B, a zoning, and a service network layer on top of it without services
   */
  @BeforeEach
  public void setUp() {
    var token = IdGroupingToken.collectGlobalToken();
    var network = new MacroscopicNetwork(token);
    layer = network.getTransportLayers().getFactory().registerNew();
    createNodes(2);
    oneWay(0, 1);
    segment = segment(0, 1);

    zoning = new Zoning(token, layer.getLayerIdGroupingToken());
    serviceNetwork = new ServiceNetwork(token, network);
    serviceNetwork.getTransportLayers().getFactory().registerNew(layer);
  }

  /** a stop no service calls at goes with all its entries, and its connectoid, serving nothing else, with it */
  @Test
  public void connectoidOfUnusedStopOnlyIsRemoved() {
    var busStop = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.POLE, true);
    var connectoid = zoning.getTransferConnectoids().getFactory().registerNewWithDirectedEntry(
        busStop, true, segment, ZoneConnectoidType.PT_VEHICLE_STOP);
    connectoid.createUndirectedAccessZoneEntry(busStop, ZoneConnectoidType.ZONE_ACCESS_EGRESS);

    zoning.getZoningModifier().removeUnusedTransferConnectoids(serviceNetwork.getTransportLayers(), false);

    assertTrue(zoning.getTransferConnectoids().isEmpty());
  }

  /** a stop no service calls at shares its connectoid with the egress of a station, only the stop's entry goes */
  @Test
  public void egressOfOtherZoneOnConnectoidOfUnusedStopIsKept() {
    var busStop = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.POLE, true);
    var station = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.STATION, true);
    var connectoid = zoning.getTransferConnectoids().getFactory().registerNewWithDirectedEntry(
        busStop, true, segment, ZoneConnectoidType.PT_VEHICLE_STOP);
    connectoid.createUndirectedAccessZoneEntry(busStop, ZoneConnectoidType.ZONE_ACCESS_EGRESS);
    connectoid.createUndirectedAccessZoneEntry(station, ZoneConnectoidType.ZONE_EGRESS);

    zoning.getZoningModifier().removeUnusedTransferConnectoids(serviceNetwork.getTransportLayers(), false);

    assertEquals(1, zoning.getTransferConnectoids().size());
    assertFalse(connectoid.hasAccessZoneEntry(busStop));
    assertTrue(connectoid.hasAccessZoneEntry(station, ZoneConnectoidType.ZONE_EGRESS));
    assertEquals(1, connectoid.getNumberOfAccessZoneEntries());
  }

  /** the connectoid of an unused stop serving nothing else is reported once, as the connectoid removed */
  @Test
  public void connectoidOfUnusedStopOnlyIsReportedOnce() {
    var busStop = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.POLE, true);
    var connectoid = zoning.getTransferConnectoids().getFactory().registerNewWithDirectedEntry(
        busStop, true, segment, ZoneConnectoidType.PT_VEHICLE_STOP);
    connectoid.createUndirectedAccessZoneEntry(busStop, ZoneConnectoidType.ZONE_ACCESS_EGRESS);
    var recorder = new ZoningLossEventRecorder(zoning);

    zoning.getZoningModifier().removeUnusedTransferConnectoids(serviceNetwork.getTransportLayers(), false);

    assertEquals(List.of(RemoveConnectoidEvent.EVENT_TYPE), recorder.getHeardTypes());
  }

  /** the two entries of an unused stop on a connectoid that also serves a station are each reported once */
  @Test
  public void entriesOfUnusedStopAreEachReportedOnce() {
    var busStop = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.POLE, true);
    var station = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.STATION, true);
    var connectoid = zoning.getTransferConnectoids().getFactory().registerNewWithDirectedEntry(
        busStop, true, segment, ZoneConnectoidType.PT_VEHICLE_STOP);
    connectoid.createUndirectedAccessZoneEntry(busStop, ZoneConnectoidType.ZONE_ACCESS_EGRESS);
    connectoid.createUndirectedAccessZoneEntry(station, ZoneConnectoidType.ZONE_EGRESS);
    var recorder = new ZoningLossEventRecorder(zoning);

    zoning.getZoningModifier().removeUnusedTransferConnectoids(serviceNetwork.getTransportLayers(), false);

    assertEquals(List.of(RemoveConnectoidAccessZoneEntryEvent.EVENT_TYPE,
        RemoveConnectoidAccessZoneEntryEvent.EVENT_TYPE),
        recorder.getHeardTypes());
  }

  /** a zone with access and egress only, no vehicle stopping at it, is dangling by default, its connectoid going too */
  @Test
  public void zoneWithoutVehicleStopIsDanglingByDefault() {
    var station = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.STATION, true);
    zoning.getTransferConnectoids().getFactory().registerNewWithDirectedEntry(
        station, true, segment, ZoneConnectoidType.ZONE_ACCESS_EGRESS);

    zoning.getZoningModifier().removeDanglingTransferZones(false);

    assertTrue(zoning.getTransferZones().isEmpty());
    assertTrue(zoning.getTransferConnectoids().isEmpty());
  }

  /** asked to remove only zones without any entry, a zone with access and egress only stays */
  @Test
  public void zoneWithoutVehicleStopStaysWhenAskedForZonesWithoutEntriesOnly() {
    var station = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.STATION, true);
    zoning.getTransferConnectoids().getFactory().registerNewWithDirectedEntry(
        station, true, segment, ZoneConnectoidType.ZONE_ACCESS_EGRESS);

    zoning.getZoningModifier().removeDanglingTransferZones(false, false);

    assertEquals(1, zoning.getTransferZones().size());
    assertEquals(1, zoning.getTransferConnectoids().size());
  }

  /** a zone a vehicle stops at is not dangling, its access and egress staying with it */
  @Test
  public void zoneWithVehicleStopIsNotDangling() {
    var busStop = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.POLE, true);
    var connectoid = zoning.getTransferConnectoids().getFactory().registerNewWithDirectedEntry(
        busStop, true, segment, ZoneConnectoidType.PT_VEHICLE_STOP);
    connectoid.createUndirectedAccessZoneEntry(busStop, ZoneConnectoidType.ZONE_ACCESS_EGRESS);

    zoning.getZoningModifier().removeDanglingTransferZones(false);

    assertEquals(1, zoning.getTransferZones().size());
    assertEquals(2, connectoid.getNumberOfAccessZoneEntries());
  }

  /**
   * a zone with access and egress only, on the connectoid of another zone's vehicle stop, is dangling, the connectoid
   * staying with the other zone's entry
   */
  @Test
  public void zoneWithoutVehicleStopOnConnectoidOfOtherZoneIsDangling() {
    var busStop = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.POLE, true);
    var station = zoning.getTransferZones().getFactory().registerNew(TransferZoneType.STATION, true);
    var connectoid = zoning.getTransferConnectoids().getFactory().registerNewWithDirectedEntry(
        busStop, true, segment, ZoneConnectoidType.PT_VEHICLE_STOP);
    connectoid.createUndirectedAccessZoneEntry(station, ZoneConnectoidType.ZONE_ACCESS_EGRESS);

    zoning.getZoningModifier().removeDanglingTransferZones(false);

    assertEquals(1, zoning.getTransferZones().size());
    assertTrue(zoning.getTransferZones().containsValue(busStop));
    assertEquals(1, zoning.getTransferConnectoids().size());
    assertFalse(connectoid.hasAccessZoneEntry(station));
    assertTrue(connectoid.hasAccessZoneEntry(busStop, ZoneConnectoidType.PT_VEHICLE_STOP));
  }
}
