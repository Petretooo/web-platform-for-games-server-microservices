package com.platform.dotsandboxes.repository.edge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.platform.dotsandboxes.model.Edge;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Tests the read path of {@link EdgeRepository}: {@code findAllByGameId} must load the edges
 * through the CRUD read path — the only path materialising the {@code BOUNDS}, {@code FROM} and
 * {@code TO} relationships of the edges — and never through the bare scalar id query alone.
 */
class EdgeRepositoryTest {

  /**
   * The id of the game whose edges are read.
   */
  private static final String GAME_ID = "game-1";

  /**
   * The id of one edge of the game.
   */
  private static final String EDGE_ID = "edge-1";

  /**
   * A game with edges reads them through the CRUD read path, which materialises their
   * relationships.
   */
  @Test
  void testFindAllByGameIdLoadsTheEdgesThroughTheCrudReadPath() {

    EdgeRepository repository = mock(EdgeRepository.class, CALLS_REAL_METHODS);
    List<Edge> loadedEdges = List.of(new Edge());
    when(repository.findEdgeIdsByGameId(GAME_ID)).thenReturn(List.of(EDGE_ID));
    when(repository.findAllById(List.of(EDGE_ID))).thenReturn(loadedEdges);

    List<Edge> result = repository.findAllByGameId(GAME_ID);

    assertThat(result).isEqualTo(loadedEdges);
    verify(repository).findAllById(List.of(EDGE_ID));
  }

  /**
   * A game without edges skips the CRUD read entirely — an empty id list must not be queried.
   */
  @Test
  void testFindAllByGameIdSkipsTheReadWhenTheGameHasNoEdges() {

    EdgeRepository repository = mock(EdgeRepository.class, CALLS_REAL_METHODS);
    when(repository.findEdgeIdsByGameId(GAME_ID)).thenReturn(List.of());

    List<Edge> result = repository.findAllByGameId(GAME_ID);

    assertThat(result).isEmpty();
    verify(repository, never()).findAllById(any());
  }
}
