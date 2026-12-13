package org.goplanit.zoning.zonetozone;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.math.RoundUtils;
import org.goplanit.utils.unit.Unit;
import org.goplanit.utils.zoning.zonetozone.ZoneToZonePrimitiveMatrix;
import org.goplanit.utils.zoning.zonetozone.ZoneToZonePrimitiveMatrixIterator;
import org.goplanit.utils.zoning.OdZone;
import org.goplanit.utils.zoning.OdZones;
import org.ojalgo.array.Array2D;
import org.ojalgo.function.UnaryFunction;
import org.ojalgo.function.aggregator.Aggregator;

import java.util.Arrays;
import java.util.Random;
import java.util.concurrent.atomic.LongAdder;
import java.util.logging.Logger;

/**
 * This class handles the OD demand matrix.
 * 
 * @author gman6028, markr
 *
 */
public class OdDemandMatrix extends ZoneToZonePrimitiveMatrix<Double> implements OdDemands {

  /** logger to use */
  private static final Logger LOGGER = Logger.getLogger(OdDemandMatrix.class.getCanonicalName());

  /**
   * Wrapper around primitive matrix iterator
   * 
   * @author markr
   */
  public class OdDemandMatrixIterator extends ZoneToZonePrimitiveMatrixIterator<Double> {

    /**
     * Constructor
     *
     * @param OdDemandMatrix to iterate over
     */
    public OdDemandMatrixIterator(final OdDemandMatrix OdDemandMatrix) {
      super(OdDemandMatrix.matrixContainer, (OdZones) OdDemandMatrix.getZones());
    }
  }

  /**
   * Constructor, the values in pcu per hour, the unit a PLANit demand holds OD demand in
   *
   * @param zones holds the zones defined in the network
   */
  public OdDemandMatrix(OdZones zones) {
    this(zones, Unit.PCU_HOUR);
  }

  /**
   * Constructor
   *
   * @param zones holds the zones defined in the network
   * @param unit of the values, such as none for a count of person trips
   */
  public OdDemandMatrix(OdZones zones, Unit unit) {
    super(OdDemandMatrix.class,
            IdGroupingToken.collectGlobalToken(),
            Double.class,
            zones,
            Array2D.PRIMITIVE32.makeZero(zones.size(),
            zones.size()),
            unit);
  }

  /**
   * Copy constructor
   * 
   * @param odDemandMatrix to copy
   */
  public OdDemandMatrix(final OdDemandMatrix odDemandMatrix) {
    super(odDemandMatrix, Array2D.PRIMITIVE32);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull OdDemandMatrixIterator iterator() {
    return new OdDemandMatrixIterator(this);
  }

  /**
   * Multiply all entries with given factor
   * 
   * @param factor to multiply with
   */
  public void multiply(final double factor) {
    var unary = new UnaryFunction<Double>() {
      @Override
      public double invoke(double arg) {
        return arg * factor;
      }

      @Override
      public Double invoke(Double arg) {
        return arg * factor;
      }
    };

    matrixContainer.modifyAll(unary);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public OdDemandMatrix shallowClone() {
    return new OdDemandMatrix(this);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public OdDemandMatrix deepClone() {
    /* primitive wrapper so deep clone and clone are the same */
    return shallowClone();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void applyStochasticRounding(double upperBound, int seed, boolean logStats) {
    final var rand = new Random(seed);

    LongAdder roundedKeptCount = new LongAdder();
    LongAdder notRoundedKeptCount = new LongAdder();
    LongAdder nonZeroCount = new LongAdder();
    LongAdder totalCount = new LongAdder();
    var stochasticallyRoundUnary = new UnaryFunction<Double>() {

      private double stochasticallyRounded(double arg){
        totalCount.increment();
        if(arg <= 0.0){
          return arg;
        }else if(arg > upperBound){
          nonZeroCount.increment();
          notRoundedKeptCount.increment();
          return arg;
        }else{
          nonZeroCount.increment();
        }

        double rounded = RoundUtils.roundStochastically(arg, upperBound, rand::nextDouble);
        if(rounded > 0){
          roundedKeptCount.increment();
        }
        return rounded;
      }

      @Override
      public double invoke(double arg) {
        return stochasticallyRounded(arg);
      }

      @Override
      public Double invoke(Double arg) {
        return stochasticallyRounded(arg);
      }
    };

    matrixContainer.modifyAll(stochasticallyRoundUnary);

    if(logStats) {
      LOGGER.info(String.format(
              "Stochastic rounding applied - total entries: %d, original non-zero: %d (%.2f%%), " +
                      "new-non-zero: %d (%.2f%%) [not-rounded-kept: %d, rounded-kept: %d,  rounded-zero: %d]",
              totalCount.intValue(),
              nonZeroCount.intValue(),
              nonZeroCount.intValue() / totalCount.doubleValue(),
              notRoundedKeptCount.intValue() + roundedKeptCount.intValue(),
              (notRoundedKeptCount.intValue() + roundedKeptCount.intValue()) / totalCount.doubleValue(),
              notRoundedKeptCount.intValue(),
              roundedKeptCount.intValue(),
              (nonZeroCount.intValue() - notRoundedKeptCount.intValue()) - roundedKeptCount.longValue()));
    }
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public double sum() {
    return matrixContainer.aggregateRange(0, matrixContainer.count(), Aggregator.SUM);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void removeAllDestinationsExcept(final OdZone... destinations) {
    getZones().forEach(destination -> {
      if(Arrays.stream(destinations).noneMatch(d -> d.equals(destination))) {
        matrixContainer.fillColumn(destination.getId(), 0.0);
      }
    });
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void removeAllOriginsExcept(OdZone... origins) {
    getZones().forEach(origin -> {
      if(Arrays.stream(origins).noneMatch(o -> o.equals(origin))) {
        matrixContainer.fillRow(origin.getId(), 0.0);
      }
    });
  }

}
