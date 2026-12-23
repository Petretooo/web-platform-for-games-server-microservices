package com.platform.dotsandboxes.rules;

import com.platform.dotsandboxes.model.Box;
import com.platform.dotsandboxes.model.Dot;
import com.platform.dotsandboxes.model.Edge;
import java.util.List;

/**
 * The pure rules of dots and boxes (CODE-01): edge-position validation, edge identity, box
 * completion, scoring, turn advancement and render colors. No persistence, no clients, no
 * Spring — every method is a function of its arguments, so the rules are unit-testable in
 * isolation and the multiplayer service only orchestrates loading the room, applying a
 * validated move and persisting the result.
 */
public final class DotsAndBoxesRules {

  /**
   * The size of the board rendered by the clients (dots per row and column).
   */
  public static final int GAME_SIZE = 7;

  /**
   * The number of boxes per board row and column.
   */
  public static final int BOARD_SIZE = 6;

  /**
   * The render order of the top edge of a box.
   */
  public static final int TOP_EDGE_ORDER = 1;

  /**
   * The render order of the bottom edge of a box.
   */
  public static final int BOTTOM_EDGE_ORDER = 2;

  /**
   * The render order of the left edge of a box.
   */
  public static final int LEFT_EDGE_ORDER = 3;

  /**
   * The render order of the right edge of a box.
   */
  public static final int RIGHT_EDGE_ORDER = 4;

  /**
   * The render color of an undrawn edge.
   */
  public static final String EDGE_WHITE_SMOKE_COLOR_DEFAULT = "whitesmoke";

  /**
   * The render color of an edge drawn by the first player.
   */
  public static final String EDGE_RED_COLOR_FIRST_PLAYER = "red";

  /**
   * The render color of an edge drawn by the second player.
   */
  public static final String EDGE_BLUE_COLOR_SECOND_PLAYER = "blue";

  /**
   * The render color of an unowned box.
   */
  public static final String BOX_TRANSPERENT_GREY_DEFAULT_COLOR = "#ffffff46";

  /**
   * The render color of a box owned by the first player.
   */
  public static final String BOX_TRANSPERENT_RED_COLOR_FIRST_PLAYER = "#e74a4a6c";

  /**
   * The render color of a box owned by the second player.
   */
  public static final String BOX_TRANSPERENT_BLUE_COLOR_SECOND_PLAYER = "#4a4de76c";

  /**
   * The index of the letter of the from-dot inside an edge position.
   */
  private static final int FROM_DOT_LETTER_INDEX = 0;

  /**
   * The index of the number of the from-dot inside an edge position.
   */
  private static final int FROM_DOT_NUMBER_INDEX = 1;

  /**
   * The index of the separator inside an edge position.
   */
  private static final int SEPARATOR_INDEX = 2;

  /**
   * The index of the letter of the to-dot inside an edge position.
   */
  private static final int TO_DOT_LETTER_INDEX = 3;

  /**
   * The index of the number of the to-dot inside an edge position.
   */
  private static final int TO_DOT_NUMBER_INDEX = 4;

  /**
   * The separator between the two dots of an edge position.
   */
  private static final char DOT_SEPARATOR = '-';

  /**
   * The minimal length of an edge position carrying both dots.
   */
  private static final int MIN_EDGE_POSITION_LENGTH = 5;

  private DotsAndBoxesRules() {}

  /**
   * Whether the edge position is exactly {@code "L1-L2"} with in-bounds dots (A-G, 1-7) joined
   * by one step — diagonals, out-of-bounds and trailing characters are rejected (GAME-09).
   *
   * @param edgePosition the move text as sent by the client
   * @return true when the position names a real board edge
   */
  public static boolean isValidEdgePosition(String edgePosition) {

    if (edgePosition == null || edgePosition.length() != MIN_EDGE_POSITION_LENGTH) {
      return false;
    }
    if (edgePosition.charAt(SEPARATOR_INDEX) != DOT_SEPARATOR) {
      return false;
    }
    char fromLetter = edgePosition.charAt(FROM_DOT_LETTER_INDEX);
    char fromDigit = edgePosition.charAt(FROM_DOT_NUMBER_INDEX);
    char toLetter = edgePosition.charAt(TO_DOT_LETTER_INDEX);
    char toDigit = edgePosition.charAt(TO_DOT_NUMBER_INDEX);
    boolean inBounds =
        isDotLetter(fromLetter)
            && isDotDigit(fromDigit)
            && isDotLetter(toLetter)
            && isDotDigit(toDigit);
    if (!inBounds) {
      return false;
    }
    boolean sameRow = fromLetter == toLetter;
    boolean sameColumn = fromDigit == toDigit;
    boolean adjacent =
        (sameRow && Math.abs(fromDigit - toDigit) == 1)
            || (sameColumn && Math.abs(fromLetter - toLetter) == 1);
    return adjacent;
  }

  /**
   * Whether the edge position names the given edge, in either endpoint orientation: {@code
   * "A2-A1"} is the same edge as the stored {@code "A1-A2"} (GAME-09).
   *
   * @param edgePosition the move text
   * @param fromDot the stored from-dot of the edge
   * @param toDot the stored to-dot of the edge
   * @return true when the position matches the edge in either orientation
   */
  public static boolean isCorrectEdge(String edgePosition, Dot fromDot, Dot toDot) {

    if (fromDot == null || toDot == null) {
      return false;
    }
    String fromDotXAxis = String.valueOf(edgePosition.charAt(FROM_DOT_LETTER_INDEX));
    String fromDotYAxis = String.valueOf(edgePosition.charAt(FROM_DOT_NUMBER_INDEX));
    String toDotXAxis = String.valueOf(edgePosition.charAt(TO_DOT_LETTER_INDEX));
    String toDotYAxis = String.valueOf(edgePosition.charAt(TO_DOT_NUMBER_INDEX));
    boolean forward =
        fromDot.getXAxis().equalsIgnoreCase(fromDotXAxis)
            && fromDot.getYAxis().equalsIgnoreCase(fromDotYAxis)
            && toDot.getXAxis().equalsIgnoreCase(toDotXAxis)
            && toDot.getYAxis().equalsIgnoreCase(toDotYAxis);
    boolean reverse =
        fromDot.getXAxis().equalsIgnoreCase(toDotXAxis)
            && fromDot.getYAxis().equalsIgnoreCase(toDotYAxis)
            && toDot.getXAxis().equalsIgnoreCase(fromDotXAxis)
            && toDot.getYAxis().equalsIgnoreCase(fromDotYAxis);
    return forward || reverse;
  }

  /**
   * The boundary edges of one box from the game's edge list.
   *
   * @param edgesByGame every edge of the game
   * @param box the box whose boundary edges are wanted
   * @return the edges belonging to the box
   */
  public static List<Edge> edgesOfBox(List<Edge> edgesByGame, Box box) {

    return edgesByGame.stream()
        .filter(edge -> edge.getBox() != null && edge.getBox().getBoxId().equals(box.getBoxId()))
        .toList();
  }

  /**
   * Whether the move completed a box: one of the box's boundary edges is the moved edge.
   *
   * @param claimedBoxes the boxes claimed by the move
   * @param edgesByGame every edge of the game
   * @param edgePosition the move text
   * @return true when the move completed at least one box
   */
  public static boolean moveCompletedABox(
      List<Box> claimedBoxes, List<Edge> edgesByGame, String edgePosition) {

    return claimedBoxes.stream()
        .anyMatch(box -> completesBoxWithMove(edgesOfBox(edgesByGame, box), edgePosition));
  }

  /**
   * The number of boxes owned by a player (unclaimed boxes have a null owner).
   *
   * @param boxes every box of the game
   * @param playerId the player whose boxes are counted
   * @return the number of boxes owned by the player
   */
  public static long countBoxesOwnedBy(List<Box> boxes, String playerId) {

    return boxes.stream()
        .filter(box -> box.getUserId() != null && box.getUserId().equalsIgnoreCase(playerId))
        .count();
  }

  /**
   * The player whose turn follows a move: a rejected move keeps the turn, completing a box
   * keeps the turn with the mover, otherwise the turn passes to the opponent.
   *
   * @param roomFirstUserId id of the first player
   * @param roomSecondUserId id of the second player
   * @param senderId id of the player who moved
   * @param edgeApplied whether the move drew an edge
   * @param playAgain whether the move completed a box
   * @return the id of the player to move next, or null when the turn is unchanged
   */
  public static String nextTurnUserId(
      String roomFirstUserId,
      String roomSecondUserId,
      String senderId,
      boolean edgeApplied,
      boolean playAgain) {

    if (!edgeApplied) {
      return null;
    }
    if (playAgain) {
      return senderId;
    }
    return senderId.equalsIgnoreCase(roomFirstUserId) ? roomSecondUserId : roomFirstUserId;
  }

  /**
   * The winner of a finished game from the two box scores.
   *
   * @param firstUserScore boxes owned by the first player
   * @param secondUserScore boxes owned by the second player
   * @return the game outcome
   */
  public static GameOutcome decideWinner(long firstUserScore, long secondUserScore) {

    return switch (Long.compare(firstUserScore, secondUserScore)) {
      case 1 -> GameOutcome.FIRST_PLAYER_WINS;
      case -1 -> GameOutcome.SECOND_PLAYER_WINS;
      default -> GameOutcome.DRAW;
    };
  }

  /**
   * The render color of an edge for its owner.
   *
   * @param userId the edge's owner, or null when undrawn
   * @param firstPlayerId id of the first player
   * @param secondPlayerId id of the second player
   * @return the edge color
   */
  public static String resolveEdgeColor(
      String userId, String firstPlayerId, String secondPlayerId) {

    if (userId != null && userId.equalsIgnoreCase(firstPlayerId)) {
      return EDGE_RED_COLOR_FIRST_PLAYER;
    }
    if (userId != null && userId.equalsIgnoreCase(secondPlayerId)) {
      return EDGE_BLUE_COLOR_SECOND_PLAYER;
    }
    return EDGE_WHITE_SMOKE_COLOR_DEFAULT;
  }

  /**
   * The render color of a box for its owner.
   *
   * @param userId the box's owner, or null when unclaimed
   * @param firstPlayerId id of the first player
   * @param secondPlayerId id of the second player
   * @return the box color
   */
  public static String resolveBoxColor(String userId, String firstPlayerId, String secondPlayerId) {

    if (userId != null && userId.equalsIgnoreCase(firstPlayerId)) {
      return BOX_TRANSPERENT_RED_COLOR_FIRST_PLAYER;
    }
    if (userId != null && userId.equalsIgnoreCase(secondPlayerId)) {
      return BOX_TRANSPERENT_BLUE_COLOR_SECOND_PLAYER;
    }
    return BOX_TRANSPERENT_GREY_DEFAULT_COLOR;
  }

  private static boolean completesBoxWithMove(List<Edge> edges, String edgePosition) {

    for (Edge edge : edges) {
      boolean isMovedEdge = isCorrectEdge(edgePosition, edge.getFromDot(), edge.getToDot());
      if (isMovedEdge) {
        return true;
      }
    }
    return false;
  }

  private static boolean isDotLetter(char letter) {
    return letter >= 'A' && letter < 'A' + GAME_SIZE;
  }

  private static boolean isDotDigit(char digit) {
    return digit >= '1' && digit < '1' + GAME_SIZE;
  }

  /**
   * The outcome of a finished game from the two box scores.
   */
  public enum GameOutcome {
    FIRST_PLAYER_WINS,
    SECOND_PLAYER_WINS,
    DRAW
  }
}
