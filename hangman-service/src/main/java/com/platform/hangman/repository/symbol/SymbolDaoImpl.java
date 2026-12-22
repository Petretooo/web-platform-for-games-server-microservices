package com.platform.hangman.repository.symbol;

import com.platform.hangman.model.Symbol;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

/**
 * The EntityManager implementation of {@link SymbolDao}.
 */
@Repository
public class SymbolDaoImpl implements SymbolDao {

  @PersistenceContext private EntityManager entityManager;

  @Override
  public void save(Symbol entity) {
    entityManager.persist(entity);
  }
}
