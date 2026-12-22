package com.platform.common.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link PageSlice}: pages are 1-based, bounded by the
 * collection size, and out-of-range pages are empty.
 */
class PageSliceTest {

  private static final List<String> ITEMS = List.of("a", "b", "c", "d", "e");

  @Test
  void firstPageReturnsTheFirstItems() {

    assertThat(PageSlice.slice(ITEMS, 1, 2)).containsExactly("a", "b");
  }

  @Test
  void secondPageReturnsTheNextItems() {

    assertThat(PageSlice.slice(ITEMS, 2, 2)).containsExactly("c", "d");
  }

  @Test
  void lastPartialPageReturnsTheRemainder() {

    assertThat(PageSlice.slice(ITEMS, 3, 2)).containsExactly("e");
  }

  @Test
  void outOfRangePageIsEmpty() {

    assertThat(PageSlice.slice(ITEMS, 4, 2)).isEmpty();
  }

  @Test
  void emptyCollectionYieldsEmptyPage() {

    assertThat(PageSlice.slice(List.of(), 1, PageSlice.DEFAULT_SIZE)).isEmpty();
  }

  @Test
  void defaultsCoverTheWholeCollection() {

    assertThat(PageSlice.slice(ITEMS, PageSlice.DEFAULT_PAGE, PageSlice.DEFAULT_SIZE))
        .containsExactlyElementsOf(ITEMS);
  }
}
