package chat.service;

import chat.dto.Message;
import chat.dto.MessageDiscussion;
import chat.repository.MessageRepository;
import chat.util.GameRoomStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Chat service backed by MongoDB as the single source of truth for room histories: it dispatches
 * the chat room status events and serves the persisted-history operations behind them.
 */
@Service
public class ChatServiceImpl implements ChatService {

  /**
   * Repository persisting and deleting the room chat histories.
   */
  private final MessageRepository messageRepository;

  /**
   * Constructs the chat service over the repository that persists the room histories.
   *
   * @param messageRepository the repository storing and deleting room chat histories
   */
  public ChatServiceImpl(MessageRepository messageRepository) {
    this.messageRepository = messageRepository;
  }

  /**
   * {@inheritDoc}
   *
   * <p>A null status is ignored: the message is dropped and nothing is broadcast.
   */
  @Override
  public MessageDiscussion handleChatMessage(String roomId, Message message) {

    GameRoomStatus status = message.getStatus();

    if (status == GameRoomStatus.MESSAGE) {
      return messageDiscussionForNewMessage(roomId, message);
    }

    if (status == GameRoomStatus.JOIN) {
      return messageDiscussionForRoomHistory(roomId);
    }

    if (status == GameRoomStatus.LEAVE) {
      return messageDiscussionAfterLeave(roomId);
    }

    // Null status: the message is ignored and nothing is broadcast.
    return null;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<Message> getMessagesByGameRoom(String roomId) {

    List<chat.model.Message> storedMessages =
        messageRepository.findAllByRoomIdOrderByTimestampAsc(roomId);
    List<Message> responseMessages =
        storedMessages.stream().map(this::mapToResponseMessage).toList();
    return responseMessages;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Message addMessageToGameRoomChat(String roomId, Message message) {

    chat.model.Message storedMessage = new chat.model.Message();
    storedMessage.setRoomId(roomId);
    storedMessage.setSender(message.getSenderName());
    storedMessage.setRecipient(message.getReceiverName());
    storedMessage.setMessage(message.getMessage());
    Instant sendTime = Instant.now();
    storedMessage.setTimestamp(sendTime);

    messageRepository.save(storedMessage);
    Message savedMessage = mapToResponseMessage(storedMessage);
    return savedMessage;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void deleteChat(String roomId) {
    messageRepository.deleteByRoomId(roomId);
  }

  private MessageDiscussion messageDiscussionForNewMessage(String roomId, Message message) {

    Message savedMessage = addMessageToGameRoomChat(roomId, message);
    List<Message> newMessages = List.of(savedMessage);
    MessageDiscussion discussion = buildMessageDiscussion(GameRoomStatus.MESSAGE, newMessages);
    return discussion;
  }

  private MessageDiscussion messageDiscussionForRoomHistory(String roomId) {

    List<Message> roomHistory = getMessagesByGameRoom(roomId);
    MessageDiscussion discussion = buildMessageDiscussion(GameRoomStatus.JOIN, roomHistory);
    return discussion;
  }

  private MessageDiscussion messageDiscussionAfterLeave(String roomId) {

    deleteChat(roomId);
    List<Message> noMessages = List.of();
    MessageDiscussion discussion = buildMessageDiscussion(GameRoomStatus.LEAVE, noMessages);
    return discussion;
  }

  private MessageDiscussion buildMessageDiscussion(GameRoomStatus status, List<Message> messages) {

    MessageDiscussion discussion = new MessageDiscussion(status, messages);
    return discussion;
  }

  private Message mapToResponseMessage(chat.model.Message storedMessage) {

    Instant timestamp = storedMessage.getTimestamp();
    String date = toDateString(timestamp);

    Message responseMessage = new Message();
    responseMessage.setMessage(storedMessage.getMessage());
    responseMessage.setSenderName(storedMessage.getSender());
    responseMessage.setReceiverName(storedMessage.getRecipient());
    responseMessage.setDate(date);
    return responseMessage;
  }

  private static String toDateString(Instant timestamp) {

    if (timestamp == null) {
      return null;
    }

    String date = timestamp.toString();
    return date;
  }
}
