package com.platform.dotsandboxes.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.dotsandboxes.model.Dot;
import com.platform.dotsandboxes.repository.dot.DotRepository;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link BoardSeeder}: the 7×7 dot grid is seeded once, and an already stored dot
 * is never duplicated.
 */
@ExtendWith(MockitoExtension.class)
class BoardSeederTest {

  private static final int GRID_SIZE = 7;

  @Mock private DotRepository dotRepository;

  @InjectMocks private BoardSeeder boardSeeder;

  @Test
  void testSeedsTheWholeDotGrid() {

    when(dotRepository.findByXAxisAndYAxis(anyString(), anyString())).thenReturn(Optional.empty());

    boardSeeder.run(null);

    ArgumentCaptor<Dot> dotCaptor = ArgumentCaptor.forClass(Dot.class);
    verify(dotRepository, times(GRID_SIZE * GRID_SIZE)).save(dotCaptor.capture());

    Set<String> coordinates =
        dotCaptor.getAllValues().stream()
            .map(dot -> dot.getXAxis() + dot.getYAxis())
            .collect(Collectors.toSet());

    assertThat(coordinates).hasSize(GRID_SIZE * GRID_SIZE);
    assertThat(coordinates).contains("A1", "G7", "A7", "G1", "D4");
  }

  @Test
  void testSkipsDotsThatAreAlreadySeeded() {

    when(dotRepository.findByXAxisAndYAxis(anyString(), anyString()))
        .thenReturn(Optional.of(new Dot()));

    boardSeeder.run(null);

    verify(dotRepository, never()).save(any(Dot.class));
  }
}
