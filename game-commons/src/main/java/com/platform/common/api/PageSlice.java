package com.platform.common.api;

import java.util.List;

/**
 * Bounded pagination for list endpoints (API-03): every list response
 * is sliced to one page instead of returning the whole collection.
 * Controllers declare {@code page} (1-based, default {@link #DEFAULT_PAGE})
 * and {@code size} (default {@link #DEFAULT_SIZE}, capped at
 * {@link #MAX_SIZE}) as validated request parameters and slice the
 * service result with {@link #slice}; out-of-range pages return an
 * empty list, never an error.
 */
public final class PageSlice {

  /** Default page number (1-based). */
  public static final int DEFAULT_PAGE = 1;

  /** Default page size. */
  public static final int DEFAULT_SIZE = 20;

  /** Largest page size a client may request. */
  public static final int MAX_SIZE = 100;

  private PageSlice() {}

  /**
   * Returns the requested 1-based page of the items.
   *
   * @param items the full, already-ordered collection
   * @param page the 1-based page number (validated {@code >= 1})
   * @param size the page size (validated {@code 1..100})
   * @return the items of the page, empty when the page is out of range
   */
  public static <T> List<T> slice(List<T> items, int page, int size) {

    int from = Math.min((page - 1) * size, items.size());
    int to = Math.min(from + size, items.size());
    return items.subList(from, to);
  }
}
