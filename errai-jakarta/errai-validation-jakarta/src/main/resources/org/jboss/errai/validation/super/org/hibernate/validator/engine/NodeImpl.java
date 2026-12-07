package org.hibernate.validator.engine;

import java.io.Serializable;

import javax.validation.Path;

public class NodeImpl implements Path.Node, Serializable {
  private static final long serialVersionUID = 2075466571633860499L;

  public static final String INDEX_OPEN = "[";
  public static final String INDEX_CLOSE = "]";

  private String name;
  private boolean inIterable;
  private Integer index;
  private Object key;

  public NodeImpl(final String name) {
    this.name = name;
  }

  public NodeImpl(final Path.Node node) {
    this.name = node.getName();
    this.inIterable = node.isInIterable();
    this.index = node.getIndex();
    this.key = node.getKey();
  }

  public void setInIterable(final boolean inIterable) {
    this.inIterable = inIterable;
  }

  public void setIndex(final Integer index) {
    this.index = index;
  }

  public void setKey(final Object key) {
    this.key = key;
  }

  @Override
  public String getName() {
    return name;
  }

  @Override
  public boolean isInIterable() {
    return inIterable;
  }

  @Override
  public Integer getIndex() {
    return index;
  }

  @Override
  public Object getKey() {
    return key;
  }

  @Override
  public boolean equals(final Object o) {
    if (this == o) return true;
    if (!(o instanceof NodeImpl)) return false;
    final NodeImpl node = (NodeImpl) o;
    if (inIterable != node.inIterable) return false;
    if (name != null ? !name.equals(node.name) : node.name != null) return false;
    if (index != null ? !index.equals(node.index) : node.index != null) return false;
    return key != null ? key.equals(node.key) : node.key == null;
  }

  @Override
  public int hashCode() {
    int result = name != null ? name.hashCode() : 0;
    result = 31 * result + (inIterable ? 1 : 0);
    result = 31 * result + (index != null ? index.hashCode() : 0);
    result = 31 * result + (key != null ? key.hashCode() : 0);
    return result;
  }

  @Override
  public String toString() {
    final StringBuilder builder = new StringBuilder();
    builder.append(name);
    if (inIterable) {
      builder.append(INDEX_OPEN);
      if (index != null) {
        builder.append(index);
      }
      else if (key != null) {
        builder.append(key);
      }
      builder.append(INDEX_CLOSE);
    }
    return builder.toString();
  }
}
