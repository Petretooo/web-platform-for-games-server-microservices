package com.platform.tictactoe.rules;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The pure rules of tic-tac-toe (CODE-01): board geometry, turn derivation, move validation and
 * win/draw evaluation. No persistence, no clients, no Spring — every method is a function of its
 * arguments, so the rules are unit-testable in isolation and the multiplayer service only
 * orchestrates loading the room, applying a validated move and closing the room.
 */
public final class TicTacToeRules {

  /**
   * The number of squares of the tic-tac-toe board.
   */
  public static final int BOARD_SIZE = 9;

  /**
   * The mark of an empty square on the board string.
   */
  public static final char EMPTY_SQUARE = '.';

  /**
   * The mark the first player of a room plays.
   */
  public static final char FIRST_PLAYER_MARK = 'X';

  /**
   * The mark the second player of a room plays.
   */
  public static final char SECOND_PLAYER_MARK = 'O';

  /**
   * The pattern a valid move must match: a single digit.
   */
  private static final Pattern SQUARE_PATTERN = Pattern.compile("\\d");

  /**
   * The eight winning lines of the board as square indices.
   */
  private static final int[][] WINNER_LINES = {
    {0, 1, 2},
    {3, 4, 5},
    {6, 7, 8},
    {0, 3, 6},
    {1, 4, 7},
    {2, 5, 8},
    {0, 4, 8},
    {2, 4, 6}
  };

  private TicTacToeRules() {}

  /**
   * Whether the raw move text is a single digit naming a square of the board.
   *
   * @param rawSquare the move text as sent by the client
   * @return true when the move is well-formed and in range
   */
  public static boolean isValidSquare(String rawSquare) {

    if (rawSquare == null || rawSquare.isBlank()) {
      return false;
    }
    String trimmed = rawSquare.trim();
    if (!SQUARE_PATTERN.matcher(trimmed).matches()) {
      return false;
    }
    int squareIndex = Integer.parseInt(trimmed);
    return squareIndex >= 0 && squareIndex < BOARD_SIZE;
  }

  /**
   * The id of the player whose turn it is, derived from the server-side board: X (the first
   * player) starts and turns alternate, so equal mark counts mean the first player moves.
   *
   * @param board the server-side board string
   * @param firstUserId id of the first player
   * @param secondUserId id of the second player
   * @return the id of the player expected to move
   */
  public static String expectedPlayerId(String board, String firstUserId, String secondUserId) {

    long xCount = countMark(board, FIRST_PLAYER_MARK);
    long oCount = countMark(board, SECOND_PLAYER_MARK);
    return xCount == oCount ? firstUserId : secondUserId;
  }

  /**
   * Whether the board already carries a completed winning line.
   *
   * @param board the board as a character array
   * @return true when some line holds three equal, non-empty marks
   */
  public static boolean hasWinningLine(char... board) {

    for (int[] winnerPositions : WINNER_LINES) {
      char first = board[winnerPositions[0]];
      boolean lineComplete =
          first != EMPTY_SQUARE
              && first == board[winnerPositions[1]]
              && first == board[winnerPositions[2]];
      if (lineComplete) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether every square of the board is filled.
   *
   * @param board the board string
   * @return true when no square is empty
   */
  public static boolean isBoardFull(String board) {

    return board.chars().noneMatch(squareMark -> squareMark == EMPTY_SQUARE);
  }

  /**
   * Whether the game is already in a terminal state: a winner recorded, a full board or a
   * completed winning line.
   *
   * @param board the board string
   * @param winnerUsername the recorded winner, or null when none
   * @return true when no further move may be applied
   */
  public static boolean isTerminal(String board, String winnerUsername) {

    return winnerUsername != null || isBoardFull(board) || hasWinningLine(board.toCharArray());
  }

  /**
   * Applies a move to the board, returning the new board string.
   *
   * @param board the current board string
   * @param squareIndex the square to mark
   * @param mark the mark of the player moving
   * @return the board with the square marked
   */
  public static String applyMove(String board, int squareIndex, char mark) {

    char[] squares = board.toCharArray();
    squares[squareIndex] = mark;
    return new String(squares);
  }

  /**
   * Evaluates a rendered board (the {@code squares} list form): a completed winning line is a
   * win for the mark on the line, a full board without a winner is a draw, anything else is
   * ongoing. A ninth-move win is a win only — a full board with a winner is not a draw.
   *
   * @param board the rendered board, one entry per square (null for empty)
   * @return the outcome of the board
   */
  public static Outcome evaluateSquares(List<String> board) {

    for (int[] winnerPositions : WINNER_LINES) {
      if (isLineComplete(board, winnerPositions)) {
        return new Outcome(Outcome.OutcomeKind.WIN, board.get(winnerPositions[0]));
      }
    }
    boolean full = board.stream().allMatch(square -> square != null);
    return full
        ? new Outcome(Outcome.OutcomeKind.DRAW, null)
        : new Outcome(Outcome.OutcomeKind.ONGOING, null);
  }

  /**
   * Renders a board string as the squares list clients consume: null for empty squares.
   *
   * @param board the board string
   * @return one entry per square
   */
  public static List<String> toSquares(String board) {

    return board
        .chars()
        .mapToObj(
            squareMark -> squareMark == EMPTY_SQUARE ? null : String.valueOf((char) squareMark))
        .toList();
  }

  private static boolean isLineComplete(List<String> board, int... winnerPositions) {

    String first = board.get(winnerPositions[0]);
    String second = board.get(winnerPositions[1]);
    String third = board.get(winnerPositions[2]);
    return first != null && first.equalsIgnoreCase(second) && first.equalsIgnoreCase(third);
  }

  private static long countMark(String board, char mark) {

    return board.chars().filter(squareMark -> squareMark == mark).count();
  }

  /**
   * The outcome of a rendered board.
   *
   * @param kind whether the board is won, drawn or still ongoing
   * @param winningMark the mark on the winning line, or null when there is no winner
   */
  public record Outcome(OutcomeKind kind, String winningMark) {

    /**
     * Whether the board is won, drawn or still ongoing.
     */
    public enum OutcomeKind {
      WIN,
      DRAW,
      ONGOING
    }
  }
}
