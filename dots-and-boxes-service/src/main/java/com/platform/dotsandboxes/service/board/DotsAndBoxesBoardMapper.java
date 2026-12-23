package com.platform.dotsandboxes.service.board;

import com.platform.dotsandboxes.dto.BoxDetailsDto;
import com.platform.dotsandboxes.dto.EdgeDetailsDto;
import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Edge;
import com.platform.dotsandboxes.rules.DotsAndBoxesRules;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The single board-to-DTO mapping for dots and boxes (CODE-02): boxes and edges are rendered
 * into the client payloads with the same ordering and colors everywhere. Previously the
 * {@code mapEdges} / {@code mapToEdgeDetailsDto} / {@code mapToBoxDetails} / color logic was
 * duplicated verbatim between {@code GameRoomServiceImpl} and
 * {@code DotsAndBoxesMultiplayerServiceImpl}; both now delegate here. Pure functions of their
 * arguments — no persistence, no Spring.
 */
public final class DotsAndBoxesBoardMapper {

  private DotsAndBoxesBoardMapper() {}

  /**
   * Maps the game's boxes to their render DTOs, sorted by box order.
   *
   * @param boxes every box of the game
   * @param firstPlayerId id of the first player
   * @param secondPlayerId id of the second player
   * @return the box render DTOs, sorted by box order
   */
  public static List<BoxDetailsDto> mapBoxes(
      List<Box> boxes, String firstPlayerId, String secondPlayerId) {

    return boxes.stream()
        .map(box -> mapToBoxDetails(box, firstPlayerId, secondPlayerId))
        .sorted(Comparator.comparingInt(BoxDetailsDto::getOrderBox))
        .toList();
  }

  /**
   * Maps the game's edges to their render DTOs in board order: for each box, its top and left
   * edges, the right edge on the last column and the bottom edges last, sorted by edge order.
   *
   * @param edgesByGame every edge of the game
   * @param boxDetailsDtos the mapped boxes, used to walk the board in order
   * @param firstPlayerId id of the first player
   * @param secondPlayerId id of the second player
   * @return the edge render DTOs, sorted by edge order
   */
  public static List<EdgeDetailsDto> mapEdges(
      List<Edge> edgesByGame,
      List<BoxDetailsDto> boxDetailsDtos,
      String firstPlayerId,
      String secondPlayerId) {

    List<EdgeDetailsDto> edges = new ArrayList<>();

    int orderEdge = 0;

    int orderBox = 1;

    List<Edge> lastLines = new ArrayList<>();

    for (int i = 1; i <= DotsAndBoxesRules.BOARD_SIZE; i++) {
      for (int j = 1; j <= DotsAndBoxesRules.BOARD_SIZE; j++) {

        final int order = orderBox;

        BoxDetailsDto box =
            boxDetailsDtos.stream()
                .filter(edge -> edge.getOrderBox() == order)
                .findFirst()
                // orElse(null) is deliberate: tolerate games with fewer than 36 boxes
                // (test fixtures); production always materializes the full 6x6 board.
                .orElse(null);

        if (box == null) {
          orderBox++;
          continue;
        }

        List<Edge> boxEdges =
            edgesByGame.stream()
                .filter(edge -> edge.getBox().getBoxName().equals(box.getBoxName()))
                .toList();

        Edge topEdge =
            boxEdges.stream()
                .filter(edge -> edge.getOrderEdge() == DotsAndBoxesRules.TOP_EDGE_ORDER)
                .findFirst()
                .orElse(null);
        Edge leftEdge =
            boxEdges.stream()
                .filter(edge -> edge.getOrderEdge() == DotsAndBoxesRules.LEFT_EDGE_ORDER)
                .findFirst()
                .orElse(null);

        edges.add(mapToEdgeDetailsDto(topEdge, orderEdge, firstPlayerId, secondPlayerId));
        orderEdge++;
        edges.add(mapToEdgeDetailsDto(leftEdge, orderEdge, firstPlayerId, secondPlayerId));
        orderEdge++;

        if (j == DotsAndBoxesRules.BOARD_SIZE) {
          Edge rightEdge =
              boxEdges.stream()
                  .filter(edge -> edge.getOrderEdge() == DotsAndBoxesRules.RIGHT_EDGE_ORDER)
                  .findFirst()
                  .orElse(null);
          edges.add(mapToEdgeDetailsDto(rightEdge, orderEdge, firstPlayerId, secondPlayerId));
          orderEdge++;
        }

        if (i == DotsAndBoxesRules.BOARD_SIZE) {
          Edge bottomEdge =
              boxEdges.stream()
                  .filter(edge -> edge.getOrderEdge() == DotsAndBoxesRules.BOTTOM_EDGE_ORDER)
                  .findFirst()
                  .orElse(null);
          lastLines.add(bottomEdge);
        }

        orderBox++;
      }

      if (i == DotsAndBoxesRules.BOARD_SIZE) {
        for (Edge bottomEdge : lastLines) {
          edges.add(mapToEdgeDetailsDto(bottomEdge, orderEdge, firstPlayerId, secondPlayerId));

          // Bottom edges must increment orderEdge, not orderBox - otherwise all 6 bottom
          // edges share one orderEdge value and the sorted payload renders them on top of
          // each other.
          orderEdge++;
        }
      }
    }

    return edges.stream().sorted(Comparator.comparingInt(EdgeDetailsDto::getOrderEdge)).toList();
  }

  /**
   * Maps one edge to its render DTO with the given render order and owner color.
   *
   * @param edge the edge to map
   * @param orderEdge the render order of the edge
   * @param firstPlayerId id of the first player
   * @param secondPlayerId id of the second player
   * @return the edge render DTO
   */
  public static EdgeDetailsDto mapToEdgeDetailsDto(
      Edge edge, int orderEdge, String firstPlayerId, String secondPlayerId) {

    EdgeDetailsDto edgeDetailsDto = new EdgeDetailsDto();
    edgeDetailsDto.setEdgeAvailable(edge.isEdgeAvailable());
    edgeDetailsDto.setFromDot(edge.getFromDot().getXAxis() + edge.getFromDot().getYAxis());
    edgeDetailsDto.setToDot(edge.getToDot().getXAxis() + edge.getToDot().getYAxis());
    edgeDetailsDto.setUserId(edge.getUserId());
    edgeDetailsDto.setOrderEdge(orderEdge);

    String edgeColor =
        DotsAndBoxesRules.resolveEdgeColor(
            edgeDetailsDto.getUserId(), firstPlayerId, secondPlayerId);
    edgeDetailsDto.setEdgeColor(edgeColor);

    return edgeDetailsDto;
  }

  /**
   * Maps one box to its render DTO with the owner color.
   *
   * @param box the box to map
   * @param firstPlayerId id of the first player
   * @param secondPlayerId id of the second player
   * @return the box render DTO
   */
  public static BoxDetailsDto mapToBoxDetails(
      Box box, String firstPlayerId, String secondPlayerId) {

    BoxDetailsDto boxDetailsDto = new BoxDetailsDto();
    boxDetailsDto.setBoxName(box.getBoxName());
    boxDetailsDto.setBoxAvailable(box.isBoxAvailable());
    boxDetailsDto.setOrderBox(box.getOrderBox());
    boxDetailsDto.setUserId(box.getUserId());
    String boxColor =
        DotsAndBoxesRules.resolveBoxColor(box.getUserId(), firstPlayerId, secondPlayerId);
    boxDetailsDto.setBoxColor(boxColor);

    return boxDetailsDto;
  }
}
