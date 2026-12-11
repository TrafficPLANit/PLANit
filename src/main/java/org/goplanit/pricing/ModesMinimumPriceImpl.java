package org.goplanit.pricing;

import org.goplanit.utils.network.layer.macroscopic.tollroad.PricedModeInfo;
import org.goplanit.utils.pricing.ModesMinimumPrice;

/**
 * The least one use of a scheme costs, for some of the modes it charges or all of them
 * <p>
 * For example a toll road whose short trips still cost 1.00. What a use costs is added up by whoever prices the trip,
 * so the minimum is held here and applied there.
 * </p>
 *
 * @author markr
 */
public class ModesMinimumPriceImpl implements ModesMinimumPrice {

  /** generated UID */
  private static final long serialVersionUID = 5513069847028143265L;

  /** the least one use costs */
  private final double amountInCurrency;

  /** the modes it is for */
  private final PricedModeInfo pricedModeInfo;

  /**
   * Constructor
   *
   * @param amountInCurrency the least one use costs
   * @param pricedModeInfo the modes it is for, implicitly priced for every mode the scheme charges
   */
  public ModesMinimumPriceImpl(double amountInCurrency, PricedModeInfo pricedModeInfo) {
    this.amountInCurrency = amountInCurrency;
    this.pricedModeInfo = pricedModeInfo;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public double getAmountInCurrency() {
    return amountInCurrency;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public PricedModeInfo getPricedModeInfo() {
    return pricedModeInfo;
  }
}
