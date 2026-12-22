package com.platform.hangman.repository.rank;

/**
 * The comparison operations a {@link SearchCriteria} can apply to a leaderboard field.
 */
public enum SearchOperation {

  /** The field value is greater than the criterion value. */
  GREATER_THAN,

  /** The field value is less than the criterion value. */
  LESS_THAN,

  /** The field value is greater than or equal to the criterion date. */
  GREATER_THAN_EQUAL,

  /** The field value is less than or equal to the criterion date. */
  LESS_THAN_EQUAL,

  /** The field value differs from the criterion value. */
  NOT_EQUAL,

  /** The field value equals the criterion value. */
  EQUAL,

  /** The field value contains the criterion value. */
  MATCH,

  /** The field value starts with the criterion value. */
  MATCH_START,

  /** The field value ends with the criterion value. */
  MATCH_END,

  /** The field value is one of the criterion values. */
  IN,

  /** The field value is none of the criterion values. */
  NOT_IN
}
