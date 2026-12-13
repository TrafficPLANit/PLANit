package org.goplanit.assignment.ltm.sltm;

import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.logging.Logger;

import org.goplanit.assignment.ltm.LtmAssignment;
import org.goplanit.assignment.ltm.sltm.input.StaticLtmSettings;
import org.goplanit.assignment.ltm.sltm.common.StaticLtmSimulationData;
import org.goplanit.assignment.ltm.sltm.common.StaticLtmType;
import org.goplanit.assignment.ltm.sltm.loading.StaticLtmLoadingScheme;
import org.goplanit.assignment.ltm.sltm.output.*;
import org.goplanit.cost.CostUtils;
import org.goplanit.interactor.LinkInflowOutflowAccessee;
import org.goplanit.network.MacroscopicNetwork;
import org.goplanit.network.transport.TransportModelNetwork;
import org.goplanit.output.adapter.OutputTypeAdapter;
import org.goplanit.output.enums.OutputType;
import org.goplanit.sdinteraction.smoothing.IterationBasedSmoothing;
import org.goplanit.sdinteraction.smoothing.MSRASmoothing;
import org.goplanit.utils.exceptions.PlanItException;
import org.goplanit.utils.exceptions.PlanItRunTimeException;
import org.goplanit.utils.functionalinterface.TriPredicate;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.misc.LoggingUtils;
import org.goplanit.utils.mode.Mode;
import org.goplanit.utils.network.layer.macroscopic.MacroscopicLinkSegment;
import org.goplanit.utils.network.virtual.VirtualNetwork;
import org.goplanit.utils.reflection.ReflectionUtils;
import org.goplanit.utils.time.RunTimesTracker;
import org.goplanit.utils.time.TimePeriod;

/**
 * Static Link Transmission Model implementation (sLTM) for network loading, based on the solution method presented in
 * Raadsen and Bliemer (2021), General solution scheme for the Static Link Transmission Model.
 * <p>
 * Defaults initiated via configurator:
 * <ul>
 * <li>Fundamental diagram: NEWELL</li>
 * <li>Node Model: TAMPERE</li>
 * </ul>
 *
 * @author markr
 *
 */
public class StaticLtm extends LtmAssignment implements LinkInflowOutflowAccessee {

  /** generated UID */
  private static final long serialVersionUID = 8485652038791612169L;

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(StaticLtm.class.getCanonicalName());

  /** settings used */
  StaticLtmSettings settings;

  /** the chosen equilibration approach is implemented by the concrete implementation of this class */
  private StaticLtmAssignmentStrategy assignmentStrategy;

  /** the tracked simulation data containing link costs and iteration */
  private StaticLtmSimulationData simulationData;

  /**
   * Factory method to create the desired assignment strategy to use
   *
   * @param compiledTurnIds implicit compiled turn ids used for turn based data indexing
   * @return created strategy, null if unsupported type is set
   */
  private StaticLtmAssignmentStrategy createAssignmentStrategy() {

    /* create the assignment solution to apply */
    StaticLtmAssignmentStrategy strategy;
    switch (settings.getSltmType()) {
      case CONJUGATE_DESTINATION_BUSH_BASED:

        strategy =  new StaticLtmConjugateBushStrategy(
                getIdGroupingToken(), getId(), getTransportNetwork(), settings, this);
        break;
      case PATH_BASED:

        strategy = new StaticLtmPathStrategy(
                getIdGroupingToken(), getId(), getTransportNetwork(), settings, this);
        break;
      default:
        LOGGER.warning(String.format("Unsupported static LTM type chosen %s, aborting",settings.getSltmType()));
        strategy = null;
    }

    return strategy;
  }


  /**
   * Initialize time period assigment and construct the network loading instance to use
   *
   * @param timePeriod the time period
   * @param modes    used in this time period
   * @return simulationData initialised for time period
   */
  private StaticLtmSimulationData initialiseTimePeriodSpecificData(TimePeriod timePeriod, final Set<Mode> modes) {

    /* register new time period on costs */
    getPhysicalCost().updateTimePeriod(timePeriod);
    getVirtualCost().updateTimePeriod(timePeriod);

    var simulationData = new StaticLtmSimulationData(timePeriod, modes, getTotalNumberOfNetworkSegments());
    assignmentStrategy.updateTimePeriod(timePeriod, modes, getDemands());


    /* for now only a single mode is supported (although written for more), todo: https://github.com/TrafficPLANit/PLANit/issues/112 */
    for(var mode : modes){

      /* empty entries for all link segments by mode */
      final double[] initialLinkSegmentCosts =
          CostUtils.createEmptyLinkSegmentCostArray(getInfrastructureNetwork(), getZoning());

      /* virtual component */
      CostUtils.populateModalVirtualLinkSegmentCosts(
          mode, getVirtualCost(), getZoning().getVirtualNetwork(), initialLinkSegmentCosts);

      /* physical component (including initial costs if present)*/
      if(populateWithPhysicalInitialCostIfAvailable(
          mode, timePeriod, getUsedNetworkLayer().getLinkSegments(), initialLinkSegmentCosts)) {
        LOGGER.info(String.format("%sPrepared sLTM initial costs for traffic assignment time period (%s)",
            LoggingUtils.runIdPrefix(getId()), timePeriod.getIdsAsString()));
        simulationData.setInitialCostsAppliedInFirstIteration(mode, true);
      }else{
        LOGGER.info(String.format("%sNo initial costs for traffic assignment time period (%s), " +
            "utilising free flow costs",LoggingUtils.runIdPrefix(getId()), timePeriod.getIdsAsString()));
        CostUtils.populateModalPhysicalLinkSegmentCosts(
            mode, getPhysicalCost(), getInfrastructureNetwork(), initialLinkSegmentCosts);
      }
      simulationData.setLinkSegmentTravelTimePcuH(mode, initialLinkSegmentCosts);

      // use to create initial starting solution
      assignmentStrategy.createInitialSolution(
          mode, getZoning().getOdZones(), initialLinkSegmentCosts, simulationData.getIterationIndex());
      LOGGER.info("Created initial solution, proceeding with iterative procedure");
    }

    return simulationData;
  }

  /**
   * Before invoking to performing the iteration on the underlying static LTM assignment strategy, this method is called
   * to allow all relevant traffic assignment components to prepare for the upcoming iterations.
   */
  private void prepareComponentsBeforePerformIteration() {

    // Smoothing: depending on supported smoothing types, prepare their state
    var smoothing = getSmoothing();
    if (smoothing instanceof IterationBasedSmoothing) {
      ((IterationBasedSmoothing) smoothing).updateIteration(simulationData.getIterationIndex());
      if(smoothing instanceof MSRASmoothing) {
        ((MSRASmoothing)smoothing).updateIsBadIteration(getGapFunction().getPreviousGap(), getGapFunction().getGap());
        if(settings.isDetailedLogging() && ((MSRASmoothing)smoothing).isBadIteration()){
          ((MSRASmoothing)smoothing).logStepSize();
        }
      }
      smoothing.updateStepSize();
    }

    // Gap function: reset internal state for tracking anything else but gaps (those are only reet when calling reset())
    getGapFunction().resetIteration();

    // Loading: reset to initial state
    assignmentStrategy.getLoading().resetIteration();
  }

  /**
   * Execute for a specific time period
   * 
   * @param timePeriod to execute traffic assignment for
   * @param modes      used for time period
   */
  private void executeTimePeriod(TimePeriod timePeriod, Set<Mode> modes){

    /* prep */
    setTimePeriod(timePeriod);
    this.simulationData = initialiseTimePeriodSpecificData(timePeriod, modes);
    var runTimeTracker = simulationData.getRunTimesTracker().get(RunTimesTracker.GENERAL);
    if (simulationData.getSupportedModes().size() != 1) {
      LOGGER.warning(
          String.format("%ssLTM only supports a single mode for now, found %d, aborting assignment for time period %s",
                  LoggingUtils.runIdPrefix(getId()), simulationData.getSupportedModes().size(), timePeriod.getXmlId()));
      return;
    }

    boolean convergedOrStop = false;
    Calendar iterationStartTime = Calendar.getInstance();
    /* ASSIGNMENT LOOP */
    do {
      runTimeTracker.resetIterationTime();
      simulationData.incrementIterationIndex();

      // prep/reset TA components (smoothing, gap, loading) so they are ready for upcoming iteration
      prepareComponentsBeforePerformIteration();

      /* LOADING UPDATE + PATH/BUSH ROUTE CHOICE UPDATE */
      for(var mode : simulationData.getSupportedModes()) {
        double[] prevCosts = simulationData.getLinkSegmentTravelTimePcuH(mode);
        double[] costsToUpdate = Arrays.copyOf(prevCosts, prevCosts.length);
        boolean success = assignmentStrategy.performIteration(mode, prevCosts, costsToUpdate, simulationData);
        if (!success) {
          LOGGER.severe("Unable to continue PLANit sLTM run, aborting");
          throw new PlanItRunTimeException("Aborting PLANit assignment");
        }
        // COST UPDATE
        simulationData.setLinkSegmentTravelTimePcuH(mode, costsToUpdate);
      }

      // CONVERGENCE CHECK
      convergedOrStop = assignmentStrategy.hasConverged(getGapFunction(), simulationData.getIterationIndex());

      var iterationEndTime = Calendar.getInstance();
      var iterationRunTime = iterationEndTime.getTimeInMillis() - iterationStartTime.getTimeInMillis();
      runTimeTracker.addTimeInMillis(iterationRunTime);
      iterationStartTime = iterationEndTime;

      // PERSIST
      persistIterationResults(convergedOrStop);

      LOGGER.info(String.format("%sGap: %.15f (%d ms)",
              createLoggingPrefix(getIterationIndex()), getGapFunction().getGap(), iterationRunTime));

    } while (!convergedOrStop);
  }

  /**
   * Persist the results for this iteration. In case the results require additional actions because the loading has been
   * optimised this is adjusted here before persisting
   * 
   * @param converged  true when converged, false otherwise
   */
  private void persistIterationResults(boolean converged){
    var timePeriod = simulationData.getTimePeriod();
    var modes = simulationData.getSupportedModes();
    if (getOutputManager().isPersistAnyOutput(timePeriod, modes, converged)) {

      if(getAssignmentStrategy().isUpdateOnlyPotentiallyBlockingNodeCosts()) {
        // for full node tracking the stepSixFinaliseForAnalysis is already done before cost update (maybe we shouldn't
        // though) for now though doing it here again AFTER bush flow shifts causes problems for some reason, so
        // implemented this ugly hack around it for now let's leave it TODO: streamline this as it is ugly
        assignmentStrategy.getLoading().stepSixFinaliseForAnalysis(modes.iterator().next());
      }
      getOutputManager().persistOutputData(timePeriod, modes, converged);
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  protected void verifyComponentCompatibility(){
    super.verifyComponentCompatibility();
  }

  /**
   * When we have a conjugate bush based approach the transport model network remains in regular form, so
   * we never require a conjugate transport model network as our base network. We'll create the conjugate version
   * within the strategy when needed locally instead.
   *
   * @return false always
   */
  @Override
  protected boolean isRequireConjugateNetwork() {
    return false;
  }

  /**
   * Initialise the components before we start any assignment + create the assignment strategy (bush or path based)
   *
   * @param resetAndRecreateManagedIds when true, reset and then recreate (and rest) all internal managed ids of
   *                                   transport model network components (links, nodes, connectoids etc.), when false do not.
   */
  @Override
  protected void initialiseBeforeExecution(boolean resetAndRecreateManagedIds) throws PlanItException {
    super.initialiseBeforeExecution(resetAndRecreateManagedIds);

    this.assignmentStrategy = createAssignmentStrategy();
    assignmentStrategy.verifyComponentCompatibility();
    LOGGER.info(String.format("%sstrategy: %s", LoggingUtils.runIdPrefix(getId()), assignmentStrategy.getDescription()));
  }

  /**
   * {@inheritDoc}
   */
  @Override
  protected void executeEquilibration() throws PlanItException {
    // perform assignment per period
    final var timePeriods = getDemands().timePeriods.asSortedSetByStartTime();
    LOGGER.info(LoggingUtils.runIdPrefix(getId()) + "total time periods: " + timePeriods.size());
    for (final TimePeriod timePeriod : timePeriods) {
      Calendar startTime = Calendar.getInstance();
      final Calendar initialStartTime = startTime;
      LOGGER.info(LoggingUtils.runIdPrefix(getId()) + LoggingUtils.timePeriodPrefix(timePeriod) + timePeriod);
      executeTimePeriod(timePeriod, getDemands().getRegisteredModesForTimePeriod(timePeriod));
      LOGGER.info(LoggingUtils.runIdPrefix(getId()) + String.format("run time: %d milliseconds", startTime.getTimeInMillis() - initialStartTime.getTimeInMillis()));
    }
  }

  /**
   * Return the simulation data for the current iteration
   *
   * @return simulation data
   */
  public StaticLtmSimulationData getIterationData() {
    return simulationData;
  }

  /**
   * Constructor
   * 
   * @param groupId contiguous id generation within this group for instances of this class
   */
  public StaticLtm(IdGroupingToken groupId) {
    super(groupId);
    this.settings = new StaticLtmSettings();
  }

  /**
   * Copy Constructor
   * 
   * @param sltm to copy
   */
  public StaticLtm(StaticLtm sltm) {
    super(sltm, false);
    this.settings = sltm.settings.shallowClone();
    this.simulationData = sltm.simulationData.shallowClone();
  }

  /**
   * Get the TransportNetwork used in the current assignment
   *
   * @return TransportNetwork used in current assignment
   */
  @Override
  public TransportModelNetwork<MacroscopicNetwork, VirtualNetwork> getTransportNetwork() {
    return (TransportModelNetwork<MacroscopicNetwork, VirtualNetwork>) super.getTransportNetwork();
  }

  /**
   * Access to the assigment strategy. Only to be used by output adapter to access
   * or create results for persistence
   *
   * @return assignment strategy
   */
  public StaticLtmAssignmentStrategy getAssignmentStrategy(){
    return assignmentStrategy;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public MacroscopicNetwork getInfrastructureNetwork() {
    return (MacroscopicNetwork) super.getInfrastructureNetwork();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public OutputTypeAdapter createOutputTypeAdapter(OutputType outputType) {
    OutputTypeAdapter outputTypeAdapter = null;
    switch (outputType) {
    case LINK:
      outputTypeAdapter = new StaticLtmLinkOutputTypeAdapter(outputType, this);
      break;
    case OD:
      outputTypeAdapter = new StaticLtmOdOutputTypeAdapter(outputType, this);
      break;
    case PATH:
      if(settings.getSltmType().equals(StaticLtmType.PATH_BASED)){
        outputTypeAdapter = new StaticLtmPathOutputTypeAdapter(outputType, this);
      }else{
        LOGGER.warning("Path output type not available when static LTM assignment is not path based");
      }
      break;
    case SIMULATION:
      outputTypeAdapter = new StaticLtmSimulationOutputTypeAdapter(outputType, this);
      break;
    case BUSH:
      if(!settings.getSltmType().equals(StaticLtmType.PATH_BASED)){
        outputTypeAdapter = new StaticLtmBushLinkOutputTypeAdapter(outputType,this);
      }else{
        LOGGER.warning("Bush output type not available when static LTM assignment is path based");
      }
      break;
    default:
      LOGGER.warning(String.format("%s%s is not supported yet", LoggingUtils.runIdPrefix(getId()), outputType.value()));
    }
    return outputTypeAdapter;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public int getIterationIndex() {
    return simulationData.getIterationIndex();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public StaticLtm shallowClone() {
    return new StaticLtm(this);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public StaticLtm deepClone() {
    throw new PlanItRunTimeException("Deep clone not yet implemented");
  }

  // CONFIGURATOR GETTERS/SETTERS

  /**
   * Whether link storage constraints are disabled, passed on to the settings
   *
   * @return true when disabled, false otherwise
   */
  public boolean isDisableLinkStorageConstraints() {
    return settings.isDisableStorageConstraints();
  }

  /**
   * Set whether link storage constraints are disabled, passed on to the settings
   *
   * @param flag when true disabled, otherwise enabled
   */
  public void setDisableLinkStorageConstraints(boolean flag) {
    settings.setDisableStorageConstraints(flag);
  }

  /**
   * Set whether detailed logging is active, passed on to the settings
   *
   * @param flag when true active, otherwise not
   */
  public void setActivateDetailedLogging(boolean flag) {
    settings.setDetailedLogging(flag);
  }

  /**
   * Set the stop check for bush-based outer iterations in between network loadings, passed on to the settings
   *
   * @param outerIterationPredicate given the outer iteration and the global network gap, true when to stop
   */
  public void setBushBasedOuterIterationStopCheck(BiPredicate<Integer,Double> outerIterationPredicate){
    this.settings.setBushBasedOuterIterationStopCheck(outerIterationPredicate);
  }

  /**
   * Stop check for bush-based outer iterations in between network loadings, passed on to the settings
   *
   * @return stop check
   */
  public BiPredicate<Integer,Double> getBushBasedOuterIterationStopCheck(){
    return this.settings.getBushBasedOuterIterationStopCheck();
  }

  /**
   * Set the smoothing function for bush-based outer iterations in between network loadings, passed on to the
   * settings
   *
   * @param outerIterationSmoothingFunction given the outer iteration, the factor between zero and one to adjust
   *                                         flow shifts with
   */
  public void setBushBasedOuterIterationSmoothingFunction(Function<Integer,Double> outerIterationSmoothingFunction){
    this.settings.setBushBasedOuterIterationSmoothingFunction(outerIterationSmoothingFunction);
  }

  /**
   * Smoothing function for bush-based outer iterations in between network loadings, passed on to the settings
   *
   * @return smoothing function
   */
  public Function<Integer,Double> getBushBasedOuterIterationSmoothingFunction(){
    return this.settings.getBushBasedOuterIterationSmoothingFunction();
  }

  /**
   * Set the stop check for bush-based inner iterations, passed on to the settings
   *
   * @param innerIterationPredicate given the inner iteration, the PAS gap and the global gap stop criterion, true
   *                                when to stop
   */
  public void setBushBasedInnerIterationStopCheck(TriPredicate<Integer,Double, Double> innerIterationPredicate){
    this.settings.setBushBasedInnerIterationStopCheck(innerIterationPredicate);
  }

  /**
   * Stop check for bush-based inner iterations, passed on to the settings
   *
   * @return stop check
   */
  public TriPredicate<Integer,Double, Double> getBushBasedInnerIterationStopCheck(){
    return this.settings.getBushBasedInnerIterationStopCheck();
  }

  /**
   * Set the function smoothing the flow shift of a PAS by the PAS importance ordering, passed on to the settings
   *
   * @param pasImportanceSmoothingFunction given the index of the PAS and its relative location in the importance
   *                                       ordering, the factor between zero and one to smooth the flow shift with
   */
  public void setBushBasedPasImportanceSmoothingFunction(
      BiFunction<Integer,Double, Double> pasImportanceSmoothingFunction){
    this.settings.setBushBasedPasImportanceSmoothingFunction(pasImportanceSmoothingFunction);
  }

  /**
   * Function smoothing the flow shift of a PAS by the PAS importance ordering, passed on to the settings
   *
   * @return smoothing function
   */
  public BiFunction<Integer,Double, Double> getBushBasedPasImportanceSmoothingFunction(){
    return this.settings.getBushBasedPasImportanceSmoothingFunction();
  }

  /**
   * Set whether PASs are processed in ascending order of importance when conducting flow shifts, passed on to
   * the settings
   *
   * @param ascendingOrder when true ascending, otherwise descending
   */
  public void setBushBasedPasOrderDirectionAscending(Boolean ascendingOrder){
    this.settings.setBushBasedPasOrderDirectionAscending(ascendingOrder);
  }

  /**
   * Whether PASs are processed in ascending order of importance when conducting flow shifts, passed on to the
   * settings
   *
   * @return true when ascending, false when descending
   */
  public Boolean isBushBasedPasOrderDirectionAscending(){
    return this.settings.isBushBasedPasOrderDirectionAscending();
  }

  /**
   * Set the type of sLTM assignment, bush or path based, passed on to the settings
   *
   * @param type to use
   */
  public void setType(StaticLtmType type) {
    settings.setSltmType(type);
  }

  /**
   * Type of sLTM assignment, bush or path based, passed on to the settings
   *
   * @return type
   */
  public StaticLtmType getType() {
    return settings.getSltmType();
  }

  /**
   * Whether detailed logging is active, passed on to the settings
   *
   * @return true when active, false otherwise
   */
  public boolean isActivateDetailedLogging() {
    return settings.isDetailedLogging();
  }

  /**
   * Provide OD pair by id to track extended logging for, passed on to the settings
   *
   * @param originId origin id
   * @param destinationId destination id
   */
  public void addTrackOdForLoggingById(Integer originId, Integer destinationId){
    settings.addTrackOdForLoggingById(originId, destinationId);
  }

  /**
   * Provide OD pair by XML id to track extended logging for, passed on to the settings
   *
   * @param originId origin XML id
   * @param destinationId destination XML id
   */
  public void addTrackOdForLoggingByXmlId(String originId, String destinationId){
    settings.addTrackOdForLoggingByXmlId(originId, destinationId);
  }

  /**
   * Provide OD pair by external id to track extended logging for, passed on to the settings
   *
   * @param originId origin external id
   * @param destinationId destination external id
   */
  public void addTrackOdForLoggingByExternalId(String originId, String destinationId){
    settings.addTrackOdForLoggingByExternalId(originId, destinationId);
  }

  /**
   * Set the gap epsilon used to identify network loading convergence on flow acceptance factors, passed on to
   * the settings
   *
   * @param networkLoadingFlowAcceptanceGapEpsilon to use
   */
  public void setNetworkLoadingFlowAcceptanceGapEpsilon(Double networkLoadingFlowAcceptanceGapEpsilon) {
    this.settings.setNetworkLoadingFlowAcceptanceGapEpsilon(networkLoadingFlowAcceptanceGapEpsilon);
  }

  /**
   * Set the network loading gap epsilon on sending flows, only relevant when using the extended iterative
   * schedule of sLTM, passed on to the settings
   *
   * @param networkLoadingSendingFlowGapEpsilon to use
   */
  public void setNetworkLoadingSendingFlowGapEpsilon(Double networkLoadingSendingFlowGapEpsilon) {
    this.settings.setNetworkLoadingSendingFlowGapEpsilon(networkLoadingSendingFlowGapEpsilon);
  }

  /**
   * Set the network loading gap epsilon on receiving flows, only relevant when using the extended iterative
   * schedule of sLTM, passed on to the settings
   *
   * @param networkLoadingReceivingFlowGapEpsilon to use
   */
  public void setNetworkLoadingReceivingFlowGapEpsilon(Double networkLoadingReceivingFlowGapEpsilon) {
    this.settings.setNetworkLoadingReceivingFlowGapEpsilon(networkLoadingReceivingFlowGapEpsilon);
  }

  /**
   * Set the minimum number of network loading iterations to apply regardless of gap, passed on to the settings
   *
   * @param networkLoadingMinIterations to use
   */
  public void setNetworkLoadingMinIterations(Integer networkLoadingMinIterations) {
    this.settings.setNetworkLoadingMinIterations(networkLoadingMinIterations);
  }

  /**
   * Initial sLTM loading scheme to start with, passed on to the settings
   *
   * @return loading scheme
   */
  public StaticLtmLoadingScheme getNetworkLoadingInitialScheme() {
    return this.settings.getNetworkLoadingInitialScheme();
  }

  /**
   * Set the initial sLTM loading scheme to start with, passed on to the settings
   *
   * @param initialSltmLoadingScheme scheme to start with
   */
  public void setNetworkLoadingInitialScheme(StaticLtmLoadingScheme initialSltmLoadingScheme) {
    this.settings.setNetworkLoadingInitialScheme(initialSltmLoadingScheme);
  }

  /**
   * Path based only option. Iteration after which path generation is disabled, passed on to the settings
   *
   * @return iteration
   */
  public Integer getDisablePathGenerationAfterIteration() {
    return this.settings.getDisablePathGenerationAfterIteration();
  }

  /**
   * Path based only option. Set the iteration after which path generation is disabled, passed on to the
   * settings
   *
   * @param disablePathGenerationAfterIteration iteration after which path generation is disabled
   */
  public void setDisablePathGenerationAfterIteration(Integer disablePathGenerationAfterIteration) {
    this.settings.setDisablePathGenerationAfterIteration(disablePathGenerationAfterIteration);
  }

  /**
   * Path based only option. Set whether the scaling factor of path choice is made relative to the minimum
   * cost on each OD, passed on to the settings
   *
   * @param flag to set
   */
  public void setActivateRelativeScalingFactor(Boolean flag){
    this.settings.setActivateRelativeScalingFactor(flag);
  }

  /**
   * Path based only option. Whether the scaling factor of path choice is made relative to the minimum cost
   * on each OD, passed on to the settings
   *
   * @return flag set
   */
  public Boolean isActivateRelativeScalingFactor(){
    return this.settings.isActivateRelativeScalingFactor();
  }

  /**
   * Path based only option. Set the iteration after which the relative scaling factor is no longer updated,
   * passed on to the settings
   *
   * @param disableRelativeScalingFactorUpdateAfterIteration iteration after which the update is disabled
   */
  public void setDisableRelativeScalingFactorUpdateAfterIteration(Integer disableRelativeScalingFactorUpdateAfterIteration){
    this.settings.setDisableRelativeScalingFactorUpdateAfterIteration(disableRelativeScalingFactorUpdateAfterIteration);
  }

  /**
   * Path based only option. Iteration after which the relative scaling factor is no longer updated, passed on
   * to the settings
   *
   * @return iteration
   */
  public Integer getDisableRelativeScalingFactorUpdateAfterIteration(){
    return this.settings.getDisableRelativeScalingFactorUpdateAfterIteration();
  }

  // OVERRIDES

  /**
   * {@inheritDoc}
   */
  @Override
  public double[] getLinkSegmentInflowsPcuHour() {
    return this.assignmentStrategy.getLoading().getCurrentInflowsPcuH();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public double[] getLinkSegmentOutflowsPcuHour() {
    return this.assignmentStrategy.getLoading().getCurrentOutflowsPcuH();
  }

  /**
   * Provide access to the last known unconstrained flows in PCU/H for the given macroscopic link segment
   *
   * @param linkSegment to collect unconstrained flows for
   * @return unconstrained flows in pcu/h
   */
  public double getLinkSegmentUnconstrainedFlowPcuHour(MacroscopicLinkSegment linkSegment) {
    return this.assignmentStrategy.getLoading().getUnconstrainedFlowsPcuHour()[(int)linkSegment.getId()];
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void reset() {
    super.reset();
    this.simulationData.reset();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Map<String, String> collectSettingsAsKeyValueMap() {
    var privateFieldNameValues = ReflectionUtils.declaredFieldsNameValueMap(settings, i -> Modifier.isPrivate(i) && !Modifier.isStatic(i));
    var keyValueMap = new HashMap<String, String>();
    privateFieldNameValues.forEach((k, v) -> keyValueMap.put(k, v.toString()));
    return keyValueMap;
  }

}
