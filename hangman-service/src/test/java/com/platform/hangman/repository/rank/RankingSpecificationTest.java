package com.platform.hangman.repository.rank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import com.platform.hangman.model.Ranking;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

/**
 * Unit tests for {@link RankingSpecification}: every search operation builds exactly one criteria
 * predicate and all predicates are combined with AND. The MATCH_START pattern quirk (no trailing
 * percent sign) is asserted as-is.
 */
@SuppressWarnings("unchecked")
class RankingSpecificationTest {

  private static final String KEY = "score";

  private static final String VALUE = "10";

  private static final String LOWERED_VALUE = "10";

  private static final String DATE_VALUE = "2026-12-18";

  private static final LocalDate PARSED_DATE = LocalDate.parse(DATE_VALUE);

  private static final String MATCH_PATTERN = "%" + LOWERED_VALUE + "%";

  private static final String MATCH_END_PATTERN = LOWERED_VALUE + "%";

  private static final String MATCH_START_PATTERN = "%" + LOWERED_VALUE;

  @Mock private Root<Ranking> root;

  @Mock private CriteriaQuery<?> query;

  @Mock private CriteriaBuilder criteriaBuilder;

  @Mock private Path path;

  @Mock private Predicate predicate;

  @Mock private Predicate combinedPredicate;

  @Mock private Predicate notPredicate;

  @Mock private CriteriaBuilder.In<Object> inClause;

  @Mock private Expression<String> lowerExpression;

  private RankingSpecification rankingSpecification;

  @BeforeEach
  void setUp() {
    MockitoAnnotations.openMocks(this);
    rankingSpecification = new RankingSpecification();
    doReturn(path).when(root).get(KEY);
    when(criteriaBuilder.and(any(Predicate[].class))).thenReturn(combinedPredicate);
  }

  @Test
  void shouldBuildPredicateForEmptyCriteria() {

    Predicate result = rankingSpecification.toPredicate(root, query, criteriaBuilder);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForGreaterThan() {

    when(criteriaBuilder.greaterThan(path, VALUE)).thenReturn(predicate);

    Predicate result = buildPredicate(SearchOperation.GREATER_THAN);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForLessThan() {

    when(criteriaBuilder.lessThan(path, VALUE)).thenReturn(predicate);

    Predicate result = buildPredicate(SearchOperation.LESS_THAN);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForGreaterThanOrEqualTo() {

    when(criteriaBuilder.greaterThanOrEqualTo(path, PARSED_DATE)).thenReturn(predicate);

    Predicate result = buildPredicate(DATE_VALUE, SearchOperation.GREATER_THAN_EQUAL);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForLessThanOrEqualTo() {

    when(criteriaBuilder.lessThanOrEqualTo(path, PARSED_DATE)).thenReturn(predicate);

    Predicate result = buildPredicate(DATE_VALUE, SearchOperation.LESS_THAN_EQUAL);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForNotEqual() {

    when(criteriaBuilder.notEqual(path, VALUE)).thenReturn(predicate);

    Predicate result = buildPredicate(SearchOperation.NOT_EQUAL);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForEqual() {

    when(criteriaBuilder.equal(path, VALUE)).thenReturn(predicate);

    Predicate result = buildPredicate(SearchOperation.EQUAL);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForMatch() {

    when(criteriaBuilder.lower(path)).thenReturn(lowerExpression);
    when(criteriaBuilder.like(lowerExpression, MATCH_PATTERN)).thenReturn(predicate);

    Predicate result = buildPredicate(SearchOperation.MATCH);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForMatchEnd() {

    when(criteriaBuilder.lower(path)).thenReturn(lowerExpression);
    when(criteriaBuilder.like(lowerExpression, MATCH_END_PATTERN)).thenReturn(predicate);

    Predicate result = buildPredicate(SearchOperation.MATCH_END);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForMatchStartWithThePreservedPatternQuirk() {

    when(criteriaBuilder.lower(path)).thenReturn(lowerExpression);
    when(criteriaBuilder.like(lowerExpression, MATCH_START_PATTERN)).thenReturn(predicate);

    Predicate result = buildPredicate(SearchOperation.MATCH_START);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForIn() {

    when(criteriaBuilder.in(path)).thenReturn(inClause);
    when(inClause.value(VALUE)).thenReturn(inClause);

    Predicate result = buildPredicate(SearchOperation.IN);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldBuildPredicateForNotIn() {

    when(criteriaBuilder.not(path)).thenReturn(notPredicate);
    when(notPredicate.in(VALUE)).thenReturn(predicate);

    Predicate result = buildPredicate(SearchOperation.NOT_IN);

    assertEquals(combinedPredicate, result);
  }

  @Test
  void shouldCombineEveryCriterionWithAnd() {

    SearchCriteria firstCriteria = new SearchCriteria(KEY, VALUE, SearchOperation.EQUAL);
    SearchCriteria secondCriteria = new SearchCriteria(KEY, VALUE, SearchOperation.NOT_EQUAL);
    rankingSpecification.add(firstCriteria);
    rankingSpecification.add(secondCriteria);

    when(criteriaBuilder.equal(path, VALUE)).thenReturn(predicate);
    when(criteriaBuilder.notEqual(path, VALUE)).thenReturn(predicate);

    Predicate result = rankingSpecification.toPredicate(root, query, criteriaBuilder);

    assertEquals(combinedPredicate, result);
  }

  private Predicate buildPredicate(SearchOperation operation) {

    return buildPredicate(VALUE, operation);
  }

  private Predicate buildPredicate(String value, SearchOperation operation) {

    SearchCriteria criteria = new SearchCriteria(KEY, value, operation);
    rankingSpecification.add(criteria);
    return rankingSpecification.toPredicate(root, query, criteriaBuilder);
  }
}
