package aggregation.config;

/**
 * The Kafka topic names shared by the topic provisioning and the streaming topology. The values
 * are a wire contract with the multiplayer game services producing the records, so they must not
 * change.
 */
final class KafkaTopics {

  /**
   * The tic-tac-toe game records produced by tictactoe-multiplayer-service.
   */
  static final String TIC_TAC_TOE = "ticTacToeStatsDataTopic";

  /**
   * The dots-and-boxes game records produced by dots-and-boxes-multiplayer-service.
   */
  static final String DOTS_AND_BOXES = "dotsAndBoxesStatsDataTopic";

  /**
   * The hangman game records produced by hangman-multiplayer-service.
   */
  static final String HANGMAN = "hangmanStatsDataTopic";

  /**
   * The SUCCESS/FAILURE status records this service reports per persisted event.
   */
  static final String DATA_AGGREGATION = "dataAggregationDataTopic";

  /**
   * Constructs the topic constants holder; no instances.
   */
  private KafkaTopics() {}
}
