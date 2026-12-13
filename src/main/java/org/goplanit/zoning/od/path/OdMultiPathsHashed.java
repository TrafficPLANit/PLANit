package org.goplanit.zoning.od.path;

import org.checkerframework.checker.nullness.qual.NonNull;
import org.goplanit.utils.id.IdGroupingToken;
import org.goplanit.utils.zoning.zonetozone.ZoneToZoneHashedImpl;
import org.goplanit.utils.zoning.zonetozone.ZoneToZoneHashedIterator;
import org.goplanit.utils.path.ManagedDirectedPath;
import org.goplanit.utils.reflection.ReflectionUtils;
import org.goplanit.utils.zoning.OdZones;

import java.util.List;
import java.util.function.Function;

/**
 * Stores (multiple) paths per origin and destination, by a unique hash of the combined ids of the od zones. This is
 * memory efficient on the Od aspect of the data: a single hash based container instead of containers for each origin
 * (and or destination). It also takes only a single lookup despite the two keys (o and d).
 *
 * @author markr
 * @param <T> type of path
 * @param <U> type of list of paths
 */
public class OdMultiPathsHashed<T extends ManagedDirectedPath, U extends List<T>>
    extends ZoneToZoneHashedImpl<U> implements OdMultiPaths<T, U> {

  /**
   * Wrapper around hashed iterator for od paths
   *
   * @param <V> type of path
   * @param <W> type of list of path
   */
  public static class OdPathsHashedIterator<V extends ManagedDirectedPath, W extends List<V>>
      extends ZoneToZoneHashedIterator<W> implements OdMultiPathIterator<V,W> {

    /**
     * Constructor
     *
     * @param container to iterate over
     */
    public OdPathsHashedIterator(OdMultiPathsHashed<V,W> container) {
      super(container, container.zones);
    }

  }

  /**
   * Constructor
   *
   * @param groupId contiguous id generation within this group for instances of this class
   * @param multiPathContainerClass class of container
   * @param zones   the zones being used
   */
  @SuppressWarnings("unchecked")
  public OdMultiPathsHashed(
          final IdGroupingToken groupId, Class<? extends List> multiPathContainerClass, final OdZones zones) {
    super(OdMultiPathsHashed.class, groupId, (Class<U>) multiPathContainerClass, zones);
  }

  /**
   * Copy constructor
   *
   * @param other to copy from
   * @param deepCopy when true, create a deep copy, shallow copy otherwise
   */
  public OdMultiPathsHashed(final OdMultiPathsHashed<T,U> other, boolean deepCopy) {
    super(other);
    this.odHashed.clear();
    Function<ManagedDirectedPath, ManagedDirectedPath> cloneFunc =
            deepCopy ? ManagedDirectedPath::deepClone : ManagedDirectedPath::shallowClone;

    other.zones.forEach(
            origin -> other.zones.forEach(
                    destination -> other.odHashed.values().forEach(
                            original -> {
                              // create empty collection of same type as original
                              final U newCollecctionInstance =
                                      (U) ReflectionUtils.createInstance(
                                          original.getClass().getCanonicalName(), original.size());
                              // add all entries to the new container
                              original.forEach(e -> newCollecctionInstance.add((T) cloneFunc.apply(e)));
                              // place container on this class
                              setValue(origin, destination, newCollecctionInstance);
                            })));


  }


  /**
   * {@inheritDoc}
   */
  @Override
  public @NonNull OdPathsHashedIterator<T, U> iterator() {
    return new OdPathsHashedIterator<>(this);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public long determineTotalPaths() {
    return odHashed.values().stream().mapToLong(List::size).sum();
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public OdMultiPathsHashed<T, U> shallowClone() {
    return new OdMultiPathsHashed<>(this, false);
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public OdMultiPathsHashed<T, U> deepClone() {
    return new OdMultiPathsHashed<>(this, true);
  }

  // getters - setters

}
