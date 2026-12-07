package org.hibernate.validator.engine;

import java.io.Serializable;
import java.lang.annotation.ElementType;

import javax.validation.ConstraintViolation;
import javax.validation.Path;
import javax.validation.metadata.ConstraintDescriptor;

public class ConstraintViolationImpl<T> implements ConstraintViolation<T>, Serializable {
  private static final long serialVersionUID = -4970067626703103139L;

  private final String interpolatedMessage;
  private final T rootBean;
  private final Object value;
  private final Path propertyPath;
  private final Object leafBeanInstance;
  private final ConstraintDescriptor<?> constraintDescriptor;
  private final String messageTemplate;
  private final Class<T> rootBeanClass;
  private final ElementType elementType;

  public ConstraintViolationImpl(final String messageTemplate,
                                 final String interpolatedMessage,
                                 final Class<T> rootBeanClass,
                                 final T rootBean,
                                 final Object leafBeanInstance,
                                 final Object value,
                                 final Path propertyPath,
                                 final ConstraintDescriptor<?> constraintDescriptor,
                                 final ElementType elementType) {
    this.messageTemplate = messageTemplate;
    this.interpolatedMessage = interpolatedMessage;
    this.rootBean = rootBean;
    this.value = value;
    this.propertyPath = propertyPath;
    this.leafBeanInstance = leafBeanInstance;
    this.constraintDescriptor = constraintDescriptor;
    this.rootBeanClass = rootBeanClass;
    this.elementType = elementType;
  }

  @Override
  public String getMessage() {
    return interpolatedMessage;
  }

  @Override
  public String getMessageTemplate() {
    return messageTemplate;
  }

  @Override
  public T getRootBean() {
    return rootBean;
  }

  @Override
  public Class<T> getRootBeanClass() {
    return rootBeanClass;
  }

  @Override
  public Object getLeafBean() {
    return leafBeanInstance;
  }

  @Override
  public Object getInvalidValue() {
    return value;
  }

  @Override
  public Path getPropertyPath() {
    return propertyPath;
  }

  @Override
  public ConstraintDescriptor<?> getConstraintDescriptor() {
    return constraintDescriptor;
  }
}
