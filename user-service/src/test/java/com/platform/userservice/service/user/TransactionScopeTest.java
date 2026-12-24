package com.platform.userservice.service.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionAttribute;

/**
 * DB-05: read methods must run in read-only transactions and writers in read-write ones, so a
 * future blanket {@code @Transactional} (or a read method losing its read-only scope) fails here
 * instead of silently holding locks and flushing on reads.
 */
class TransactionScopeTest {

  private final AnnotationTransactionAttributeSource attributeSource =
      new AnnotationTransactionAttributeSource();

  private boolean isReadOnly(String methodName, Class<?>... parameterTypes) throws Exception {
    TransactionAttribute attribute =
        attributeSource.getTransactionAttribute(
            UserServiceImpl.class.getMethod(methodName, parameterTypes), UserServiceImpl.class);
    assertThat(attribute).as("transaction attribute for %s", methodName).isNotNull();
    return attribute.isReadOnly();
  }

  @Test
  void readMethodsAreReadOnly() throws Exception {
    assertThat(isReadOnly("getAllUsers")).isTrue();
    assertThat(isReadOnly("findUserById", String.class)).isTrue();
    assertThat(isReadOnly("findUserByUsername", String.class)).isTrue();
  }

  @Test
  void writersAreReadWrite() throws Exception {
    assertThat(isReadOnly("createUser", com.platform.userservice.model.User.class)).isFalse();
    assertThat(isReadOnly("removeUser", String.class)).isFalse();
  }
}
