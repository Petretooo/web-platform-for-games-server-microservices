package com.platform.dotsandboxes.service.board;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.dotsandboxes.dto.BoxDetailsDto;
import com.platform.dotsandboxes.dto.EdgeDetailsDto;
import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Dot;
import com.platform.dotsandboxes.model.Edge;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for {@link DotsAndBoxesBoardMapper}: the single board-to-DTO mapping shared by the
 * room and multiplayer services (CODE-02), exercised without any repository or client.
 */
class DotsAndBoxesBoardMapperTest {

  private static final String FIRST_USER_ID = "first-user";

  private static final String SECOND_USER_ID = "second-user";

  @Test
  void testMapBoxesSortsByOrderAndColorsByOwner() {

    Box secondBox = box("box-2", 2, SECOND_USER_ID);
    Box firstBox = box("box-1", 1, FIRST_USER_ID);
    Box unclaimed = box("box-3", 3, null);

    List<BoxDetailsDto> mapped =
        DotsAndBoxesBoardMapper.mapBoxes(
            List.of(secondBox, firstBox, unclaimed), FIRST_USER_ID, SECOND_USER_ID);

    assertThat(mapped)
        .extracting(BoxDetailsDto::getBoxName)
        .containsExactly("box-1", "box-2", "box-3");
    assertThat(mapped.get(0).getBoxColor()).isEqualTo("#e74a4a6c");
    assertThat(mapped.get(1).getBoxColor()).isEqualTo("#4a4de76c");
    assertThat(mapped.get(2).getBoxColor()).isEqualTo("#ffffff46");
  }

  @Test
  void testMapToEdgeDetailsDtoRendersDotsAndOwnerColor() {

    Edge edge = edge(dot("A", "1"), dot("A", "2"), FIRST_USER_ID, true);

    EdgeDetailsDto mapped =
        DotsAndBoxesBoardMapper.mapToEdgeDetailsDto(edge, 7, FIRST_USER_ID, SECOND_USER_ID);

    assertThat(mapped.getFromDot()).isEqualTo("A1");
    assertThat(mapped.getToDot()).isEqualTo("A2");
    assertThat(mapped.getOrderEdge()).isEqualTo(7);
    assertThat(mapped.isEdgeAvailable()).isTrue();
    assertThat(mapped.getEdgeColor()).isEqualTo("red");
  }

  @Test
  void testMapEdgesWalksBoxesInOrderAndAssignsSequentialEdgeOrders() {

    Box box = box("box-1", 1, null);
    Edge top = edge(dot("A", "1"), dot("B", "1"), null, true);
    top.setOrderEdge(1);
    top.setBox(box);
    Edge left = edge(dot("A", "1"), dot("A", "2"), null, true);
    left.setOrderEdge(3);
    left.setBox(box);

    List<BoxDetailsDto> boxDetails =
        DotsAndBoxesBoardMapper.mapBoxes(List.of(box), FIRST_USER_ID, SECOND_USER_ID);

    List<EdgeDetailsDto> mapped =
        DotsAndBoxesBoardMapper.mapEdges(
            List.of(top, left), boxDetails, FIRST_USER_ID, SECOND_USER_ID);

    // Top edge first, then left edge, with sequential render orders.
    assertThat(mapped).extracting(EdgeDetailsDto::getFromDot).containsExactly("A1", "A1");
    assertThat(mapped).extracting(EdgeDetailsDto::getOrderEdge).containsExactly(0, 1);
    assertThat(mapped)
        .extracting(EdgeDetailsDto::getEdgeColor)
        .containsExactly("whitesmoke", "whitesmoke");
  }

  private static Box box(String boxName, int orderBox, String userId) {

    Box box = new Box();
    box.setBoxName(boxName);
    box.setOrderBox(orderBox);
    box.setUserId(userId);
    box.setBoxAvailable(userId == null);
    return box;
  }

  private static Edge edge(Dot fromDot, Dot toDot, String userId, boolean available) {

    Edge edge = new Edge();
    edge.setFromDot(fromDot);
    edge.setToDot(toDot);
    edge.setUserId(userId);
    edge.setEdgeAvailable(available);
    return edge;
  }

  private static Dot dot(String xAxis, String yAxis) {

    Dot dot = new Dot();
    dot.setXAxis(xAxis);
    dot.setYAxis(yAxis);
    return dot;
  }
}
