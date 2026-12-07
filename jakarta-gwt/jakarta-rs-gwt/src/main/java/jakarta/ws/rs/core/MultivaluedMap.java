/*
 * Minimal GWT-compatible stub for jakarta.ws.rs.core.MultivaluedMap.
 */
package jakarta.ws.rs.core;

import java.util.List;
import java.util.Map;

public interface MultivaluedMap<K, V> extends Map<K, List<V>> {
  void putSingle(K key, V value);

  void add(K key, V value);

  void addAll(K key, V... newValues);

  void addAll(K key, List<V> valueList);

  void addFirst(K key, V value);

  V getFirst(K key);

  boolean equalsIgnoreValueOrder(MultivaluedMap<K, V> other);
}
