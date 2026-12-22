package com.platform.hangman.repository.symbol;

import static org.mockito.Mockito.verify;

import com.platform.hangman.model.Symbol;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Unit tests for {@link SymbolDaoImpl}: saving a symbol persists it through the injected
 * EntityManager.
 */
class SymbolDaoImplTest {

  @Mock private EntityManager entityManager;

  private SymbolDaoImpl symbolDao;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    symbolDao = new SymbolDaoImpl();
    ReflectionTestUtils.setField(symbolDao, "entityManager", entityManager);
  }

  @Test
  void shouldPersistSymbol() {

    Symbol symbol = new Symbol();
    symbol.setLetter('a');

    symbolDao.save(symbol);

    verify(entityManager).persist(symbol);
  }
}
