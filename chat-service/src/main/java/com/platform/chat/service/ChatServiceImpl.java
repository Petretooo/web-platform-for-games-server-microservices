package com.platform.chat.service;

import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import com.platform.chat.repository.MessageRepository;
import com.platform.chat.util.GameRoomStatus;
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

    // Switch expression over the status enum; a null status is ignored and nothing is broadcast.
    return switch (message.getStatus()) {
      case MESSAGE -> messageDiscussionForNewMessage(roomId, message);
      case JOIN -> messageDiscussionForRoomHistory(roomId);
      case LEAVE -> messageDiscussionAfterLeave(roomId);
      case null -> null;
    };
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<Message> getMessagesByGameRoom(String roomId) {

    List<com.platform.chat.model.Message> storedMessages =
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

    com.platform.chat.model.Message storedMessage = new com.platform.chat.model.Message();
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

    // CHAT-03: a participant leaving is not a room closure. Persisted history is
    // preserved for the remaining players; only an explicit deleteChat() call
    // (room closure / retention) may remove it. Broadcast an empty LEAVE so
    // subscribers know a participant left without clearing their history.
    List<Message> noMessages = List.of();
    MessageDiscussion discussion = buildMessageDiscussion(GameRoomStatus.LEAVE, noMessages);
    return discussion;
  }

  private MessageDiscussion buildMessageDiscussion(GameRoomStatus status, List<Message> messages) {

    MessageDiscussion discussion = new MessageDiscussion(status, messages);
    return discussion;
  }

  private Message mapToResponseMessage(com.platform.chat.model.Message storedMessage) {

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
    return timestamp == null ? null : timestamp.toString();
  }
}
