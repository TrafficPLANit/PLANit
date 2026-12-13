package org.goplanit.converter.idmapping;

import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.id.IdMapperType;

/** All id mappers of the PLANit components in one container */
public class PlanitComponentIdMappers {

  /** id mappers for network entities */
  private NetworkIdMapper networkIdMappers;

  /** id mappers for zoning entities */
  private ZoningIdMapper zoningIdMappers;

  /** id mappers for virtual network entities */
  private VirtualNetworkIdMapper virtualNetworkIdMapper;

  /** id mappers for service network entities */
  private ServiceNetworkIdMapper serviceNetworkIdMapper;

  /** id mappers for routed services entities */
  private RoutedServicesIdMapper routedServicesIdMapper;

  /** id mappers for demands entities */
  private DemandsIdMapper demandsIdMapper;

  /** id mappers for discrete demands entities */
  private DiscreteDemandsIdMapper discreteDemandsIdMapper;

  /** id mappers for network pricing entities */
  private NetworkPricingIdMapper networkPricingIdMapper;

  /**
   * Constructor
   */
  public PlanitComponentIdMappers(){
  }

  /**
   * Explicitly set an id mapper to an instance, overwrites any existing mapper that already has been set
   *
   * @param componentIdMapper to set
   */
  public void setDedicatedIdMapper(PlanitComponentIdMapper componentIdMapper){
    if(componentIdMapper instanceof  NetworkIdMapper){
      networkIdMappers = (NetworkIdMapper)componentIdMapper;
    }else if(componentIdMapper instanceof  ZoningIdMapper){
      zoningIdMappers = (ZoningIdMapper)componentIdMapper;
    }else if(componentIdMapper instanceof  DemandsIdMapper){
      demandsIdMapper = (DemandsIdMapper)componentIdMapper;
    }else if(componentIdMapper instanceof  DiscreteDemandsIdMapper){
      discreteDemandsIdMapper = (DiscreteDemandsIdMapper)componentIdMapper;
    }else if(componentIdMapper instanceof NetworkPricingIdMapper){
      networkPricingIdMapper = (NetworkPricingIdMapper)componentIdMapper;
    }else if(componentIdMapper instanceof  ServiceNetworkIdMapper){
      serviceNetworkIdMapper = (ServiceNetworkIdMapper)componentIdMapper;
    }else if(componentIdMapper instanceof  RoutedServicesIdMapper){
      routedServicesIdMapper = (RoutedServicesIdMapper)componentIdMapper;
    }else if(componentIdMapper instanceof  VirtualNetworkIdMapper){
      virtualNetworkIdMapper = (VirtualNetworkIdMapper)componentIdMapper;
    }else{
      throw new PlanItRunTimeException("Unsupported id mapper provided as override");
    }
  }

  /**
   * All non-explicitly set id mappers for each component will be initialised with the given id mapper type
   *
   * @param idMapperType to use
   */
  public void populateMissingIdMappers(IdMapperType idMapperType){
    if(networkIdMappers == null) {
      networkIdMappers = new NetworkIdMapper(idMapperType);
    }
    if(zoningIdMappers == null) {
      zoningIdMappers = new ZoningIdMapper(idMapperType);
    }
    if(serviceNetworkIdMapper == null){
      serviceNetworkIdMapper = new ServiceNetworkIdMapper(idMapperType);
    }
    if(routedServicesIdMapper == null) {
      routedServicesIdMapper = new RoutedServicesIdMapper(idMapperType);
    }
    if(demandsIdMapper == null) {
      demandsIdMapper = new DemandsIdMapper(idMapperType);
    }
    if(discreteDemandsIdMapper == null) {
      discreteDemandsIdMapper = new DiscreteDemandsIdMapper(idMapperType);
    }
    if(networkPricingIdMapper == null) {
      networkPricingIdMapper = new NetworkPricingIdMapper(idMapperType);
    }
    if(virtualNetworkIdMapper == null) {
      virtualNetworkIdMapper = new VirtualNetworkIdMapper(idMapperType);
    }
  }

  /**
   * Get the id mappers for network entities
   *
   * @return id mappers
   */
  public NetworkIdMapper getNetworkIdMappers() {
    return networkIdMappers;
  }

  /**
   * Get the id mappers for zoning entities
   *
   * @return id mappers
   */
  public ZoningIdMapper getZoningIdMappers() {
    return zoningIdMappers;
  }

  /**
   * Get the id mappers for service network entities
   *
   * @return id mappers
   */
  public ServiceNetworkIdMapper getServiceNetworkIdMapper() {
    return serviceNetworkIdMapper;
  }

  /**
   * Get the id mappers for routed services entities
   *
   * @return id mappers
   */
  public RoutedServicesIdMapper getRoutedServicesIdMapper() {
    return routedServicesIdMapper;
  }

  /**
   * Get the id mappers for demands entities
   *
   * @return id mappers
   */
  public DemandsIdMapper getDemandsIdMapper() {
    return demandsIdMapper;
  }

  /**
   * Get the id mappers for discrete demands entities
   *
   * @return id mappers
   */
  public DiscreteDemandsIdMapper getDiscreteDemandsIdMapper() {
    return discreteDemandsIdMapper;
  }

  /**
   * Get the id mappers for network pricing entities
   *
   * @return id mappers
   */
  public NetworkPricingIdMapper getNetworkPricingIdMapper() {
    return networkPricingIdMapper;
  }

  /**
   * Get the id mappers for virtual network entities
   *
   * @return id mappers
   */
  public VirtualNetworkIdMapper getVirtualNetworkIdMapper() {
    return virtualNetworkIdMapper;
  }
}
