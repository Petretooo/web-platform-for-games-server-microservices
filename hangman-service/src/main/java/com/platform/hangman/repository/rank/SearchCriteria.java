package com.platform.hangman.repository.rank;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One filter criterion for the {@link RankingSpecification}: which field to filter, the value to
 * compare it with, and how to compare it.
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SearchCriteria {

  /** The name of the field to filter on. */
  private String key;

  /** The value the field is compared with. */
  private Object value;

  /** The comparison operation. */
  private SearchOperation operation;
}
