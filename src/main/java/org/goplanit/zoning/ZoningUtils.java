package org.goplanit.zoning;

import org.goplanit.converter.utils.ProjectedBoundingAreaHelper;
import org.goplanit.converter.zoning.AccessEgressInjectionSettings;
import org.goplanit.converter.zoning.TransferZoningInjectAccessEgressExecutor;
import org.goplanit.converter.zoning.ZoningConverterCommonData;
import org.goplanit.converter.zoning.connectoid.OdConnectoidCreationExecutor;
import org.goplanit.converter.zoning.connectoid.OdConnectoidCreationResult;
import org.goplanit.converter.zoning.connectoid.OdConnectoidCreationSettings;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.misc.Pair;
import org.goplanit.utils.network.layer.MacroscopicNetworkLayer;
import org.goplanit.utils.network.layer.macroscopic.MacroscopicLink;
import org.goplanit.utils.network.layer.macroscopic.MacroscopicLinkSegmentType;
import org.goplanit.utils.network.layer.physical.Node;
import org.goplanit.utils.zoning.connectoid.Connectoid;
import org.goplanit.utils.zoning.OdZone;
import org.goplanit.utils.zoning.connectoid.ZoneConnectoidType;

/**
 * Utilities for Zoning
 *
 * @author markr
 */
public class ZoningUtils {

  /** Default constructor */
  public ZoningUtils() {
  }

  /**
   * Inject access/egress connections between the transfer zones of a zoning and the physical network, for example so
   * pedestrians can reach a rail platform or ferry terminal from the road network.
   * <p>
   * Readers do this during parsing when configured for it, see the reader's public transport settings. This is the
   * equivalent for a network and zoning already in memory, for example read back from disk, where the connections
   * were never made or the reader had them switched off.
   * </p>
   * <p>
   * No bounding area is assumed, so no spatial warning is suppressed. A bounding area only exists while parsing an
   * extract, where it tells us whether an unconnectable stop is a genuine problem or merely one that continues
   * beyond the boundary.
   * </p>
   *
   * @param network to connect to
   * @param zoning holding the transfer zones to connect
   * @param settings determining which stop types are connected and within what search radius
   */
  public static void injectTransferZoneAccessEgress(
      MacroscopicNetwork network, Zoning zoning, AccessEgressInjectionSettings settings) {
    PlanItRunTimeException.throwIfNull(network, "Network to inject transfer zone access/egress for is null");
    PlanItRunTimeException.throwIfNull(zoning, "Zoning to inject transfer zone access/egress for is null");
    PlanItRunTimeException.throwIfNull(settings, "Settings to inject transfer zone access/egress with are null");

    new TransferZoningInjectAccessEgressExecutor(
        ProjectedBoundingAreaHelper.empty(), new ZoningConverterCommonData(network, zoning)).execute(settings);
  }

  /**
   * Create OD connectoids for the OD zones of a zoning that have none, so the network can be reached from each zone for
   * the modes asked for, see {@link OdConnectoidCreationExecutor}
   * <p>
   * A zoning read without connectoids, such as zones from a shapefile, is unreachable once the network and zoning are
   * integrated for a shortest path search or an assignment. This gives each zone the number of connectoids asked for,
   * spread around it on nodes the modes can use, within a distance scaled to the zone's size. For example, with the
   * defaults each zone gets one connectoid at the nearest node on a road of 60 km/h or less, on the main network, no
   * further than 5 km away.
   * </p>
   *
   * @param network to connect to
   * @param zoning holding the OD zones to connect
   * @param settings determining the modes, the number per zone, the distances and where connectoids attach
   * @return what was created
   */
  public static OdConnectoidCreationResult createOdConnectoids(
      MacroscopicNetwork network, Zoning zoning, OdConnectoidCreationSettings settings) {
    PlanItRunTimeException.throwIfNull(network, "Network to create OD connectoids on is null");
    PlanItRunTimeException.throwIfNull(zoning, "Zoning to create OD connectoids for is null");
    PlanItRunTimeException.throwIfNull(settings, "Settings to create OD connectoids with are null");

    return new OdConnectoidCreationExecutor(new ZoningConverterCommonData(network, zoning)).execute(settings);
  }

  /**
   * To make sure a connectoid is not directly attached to a physical node, create a stub
   * based on provided parameters and then overlay new connectoid on upstream vertex
   * @param zoning to create connectoid one
   * @param zone connectoid is attached to
   * @param connectoidLengthKm length of connectoid
   * @param networkLayer layer to attach stub to
   * @param stubNode physical node to attach stub link to
   * @param stubLinkLengthKm stub link length
   * @param numberOfLanesPerDirection lanes for one or both directional link segments
   * @param linkSegmentType type to use for link segments
   * @param towardStub when true create segment towards stub node
   * @param towardConnectoid when true create segment away from stub node toward connectoid
   * @return created connectoid and stub link. NodeA is the node the connectoid is overlayed on
   */
  public static Pair<Connectoid, MacroscopicLink> createOdConnectoidOnNewPhysicalStub(
      Zoning zoning,
      OdZone zone,
      double connectoidLengthKm,
      MacroscopicNetworkLayer networkLayer,
      Node stubNode,
      double stubLinkLengthKm,
      int numberOfLanesPerDirection,
      MacroscopicLinkSegmentType linkSegmentType,
      boolean towardStub,
      boolean towardConnectoid){

    var upstreamNodeFromStub = networkLayer.getNodes().getFactory().registerNew();
    upstreamNodeFromStub.setXmlId(upstreamNodeFromStub.getId());

    var stubLink = networkLayer.getLinks().getFactory().registerNew(
        upstreamNodeFromStub, stubNode, stubLinkLengthKm, true /* registerOnNodes */);

    if(towardStub) {
      var linkSegmentToStub = networkLayer.getLinkSegments().getFactory().registerNew(
          stubLink, true, true);
      linkSegmentToStub.setNumberOfLanes(numberOfLanesPerDirection);
      linkSegmentToStub.setLinkSegmentType(linkSegmentType);
    }
    if(towardConnectoid) {
      var linkSegmentToConnectoid = networkLayer.getLinkSegments().getFactory().registerNew(
          stubLink, false, true);
      linkSegmentToConnectoid.setNumberOfLanes(numberOfLanesPerDirection);
      linkSegmentToConnectoid.setLinkSegmentType(linkSegmentType);
    }

    var odConnectoid = zoning.getOdConnectoids().getFactory().registerNewWithUndirectedEntry(
        zone, upstreamNodeFromStub, ZoneConnectoidType.ZONE_ACCESS_EGRESS, connectoidLengthKm);
    return Pair.of(odConnectoid, stubLink);
  }
}
