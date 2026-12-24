package com.platform.aggregation.service.consumer;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.aggregation.model.Stats;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionAttribute;

/**
 * DB-05: read methods must run in read-only transactions and writers in read-write ones.
 */
class TransactionScopeTest {

  private final AnnotationTransactionAttributeSource attributeSource =
      new AnnotationTransactionAttributeSource();

  private boolean isReadOnly(String methodName, Class<?>... parameterTypes) throws Exception {
    TransactionAttribute attribute =
        attributeSource.getTransactionAttribute(
            StatsServiceImpl.class.getMethod(methodName, parameterTypes), StatsServiceImpl.class);
    assertThat(attribute).as("transaction attribute for %s", methodName).isNotNull();
    return attribute.isReadOnly();
  }

  @Test
  void readsAreReadOnlyAndWritesAreReadWrite() throws Exception {
    assertThat(isReadOnly("findAll")).isTrue();
    assertThat(isReadOnly("findAllByGameTitle", String.class)).isTrue();
    assertThat(isReadOnly("saveStats", Stats.class)).isFalse();
  }
}
