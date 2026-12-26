package com.platform.hangman.repository.rank;

import com.platform.hangman.model.Ranking;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * The specification behind the leaderboard filters: every added {@link SearchCriteria} becomes one
 * predicate, and all predicates are combined with AND.
 *
 * <p>Known quirk (preserved on purpose): {@code MATCH_START} builds the pattern
 * {@code "%" + value} without the trailing percent sign, so it behaves like a contains-match from
 * the value onwards only. Changing the pattern would change the filter results, so it is reported
 * instead.
 */
public class RankingSpecification implements Specification<Ranking> {

  private static final long serialVersionUID = 1L;

  /** The filter criteria added so far, combined with AND. */
  private transient List<SearchCriteria> criteriaList;

  /**
   * Constructs an empty specification.
   */
  public RankingSpecification() {
    criteriaList = new ArrayList<>();
  }

  // SearchCriteria is not serializable, so the criteria list is transient;
  // restore an empty list on deserialization (CI-04 SpotBugs SE_BAD_FIELD).
  private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
    in.defaultReadObject();
    criteriaList = new ArrayList<>();
  }

  /**
   * Adds one filter criterion to the specification.
   *
   * @param criteria the criterion to add
   */
  public void add(SearchCriteria criteria) {
    criteriaList.add(criteria);
  }

  /**
   * Builds the combined predicate over one ranking row for every added criterion.
   *
   * @param root the root of the ranking query
   * @param query the query the predicate belongs to (unused)
   * @param criteriaBuilder the criteria builder producing the predicates
   * @return the predicate matching rows that satisfy every criterion
   */
  @Override
  public Predicate toPredicate(
      Root<Ranking> root, CriteriaQuery<?> query, CriteriaBuilder criteriaBuilder) {

    List<Predicate> predicates = new ArrayList<>();

    for (SearchCriteria criteria : criteriaList) {
      predicates.add(toPredicate(root, criteriaBuilder, criteria));
    }

    return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
  }

  private Predicate toPredicate(
      Root<Ranking> root, CriteriaBuilder criteriaBuilder, SearchCriteria criteria) {
    String key = criteria.getKey();
    Object value = criteria.getValue();

    return switch (criteria.getOperation()) {
      case GREATER_THAN -> criteriaBuilder.greaterThan(root.get(key), value.toString());
      case LESS_THAN -> criteriaBuilder.lessThan(root.get(key), value.toString());
      case GREATER_THAN_EQUAL ->
          criteriaBuilder.greaterThanOrEqualTo(root.get(key), LocalDate.parse(value.toString()));
      case LESS_THAN_EQUAL ->
          criteriaBuilder.lessThanOrEqualTo(root.get(key), LocalDate.parse(value.toString()));
      case NOT_EQUAL -> criteriaBuilder.notEqual(root.get(key), value);
      case EQUAL -> criteriaBuilder.equal(root.get(key), value);
      case MATCH ->
          criteriaBuilder.like(
              criteriaBuilder.lower(root.get(key)),
              "%" + value.toString().toLowerCase(Locale.ROOT) + "%");
      case MATCH_END ->
          criteriaBuilder.like(
              criteriaBuilder.lower(root.get(key)),
              value.toString().toLowerCase(Locale.ROOT) + "%");
      case MATCH_START ->
          criteriaBuilder.like(
              criteriaBuilder.lower(root.get(key)),
              "%" + value.toString().toLowerCase(Locale.ROOT));
      case IN -> criteriaBuilder.in(root.get(key)).value(value);
      case NOT_IN -> criteriaBuilder.not(root.get(key)).in(value);
    };
  }
}
