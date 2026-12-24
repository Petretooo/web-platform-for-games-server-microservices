package com.platform.dotsandboxes.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.platform.dotsandboxes.repository.dot.DotRepository;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link BoardSeeder}: the 7×7 dot grid is seeded through the coordinate MERGE
 * (DB-06), with a deterministic id per coordinate and no find-then-insert check that two
 * concurrent startups could race.
 */
@ExtendWith(MockitoExtension.class)
class BoardSeederTest {

  private static final int GRID_SIZE = 7;

  @Mock private DotRepository dotRepository;

  @InjectMocks private BoardSeeder boardSeeder;

  @Test
  void testSeedsTheWholeDotGridThroughTheMerge() {

    boardSeeder.run(null);

    ArgumentCaptor<String> xCaptor = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<String> yCaptor = ArgumentCaptor.forClass(String.class);
    ArgumentCaptor<String> idCaptor = ArgumentCaptor.forClass(String.class);
    verify(dotRepository, times(GRID_SIZE * GRID_SIZE))
        .seedDot(xCaptor.capture(), yCaptor.capture(), idCaptor.capture());

    Set<String> coordinates =
        java.util.stream.IntStream.range(0, GRID_SIZE * GRID_SIZE)
            .mapToObj(
                index -> xCaptor.getAllValues().get(index) + yCaptor.getAllValues().get(index))
            .collect(Collectors.toSet());

    assertThat(coordinates).hasSize(GRID_SIZE * GRID_SIZE);
    assertThat(coordinates).contains("A1", "G7", "A7", "G1", "D4");
    assertThat(idCaptor.getAllValues())
        .containsExactlyInAnyOrderElementsOf(
            coordinates.stream().map(coordinate -> "dot-" + coordinate).toList());
  }

  @Test
  void testSeedingNeverChecksForExistingDots() {

    boardSeeder.run(null);
    boardSeeder.run(null);

    // Idempotency is the MERGE's job, not a find-then-insert race.
    verify(dotRepository, never()).findByXAxisAndYAxis(anyString(), anyString());
    verify(dotRepository, times(2 * GRID_SIZE * GRID_SIZE))
        .seedDot(anyString(), anyString(), anyString());
  }
}
