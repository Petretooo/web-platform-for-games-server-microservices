package com.platform.chat.service;

import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import com.platform.chat.repository.MessageRepository;
import com.platform.chat.util.GameRoomStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

/**
 * Chat service backed by MongoDB as the single source of truth for room histories: it dispatches
 * the chat room status events and serves the persisted-history operations behind them.
 */
@Service
public class ChatServiceImpl implements ChatService {

  /**
   * Maximum number of messages one history page may carry (CHAT-04).
   */
  static final int MAX_PAGE_SIZE = 100;

  /**
   * Number of messages a JOIN catch-up broadcasts: the latest page of history, bounded so a
   * long-lived room never ships its entire history on every join (CHAT-04).
   */
  static final int JOIN_HISTORY_SIZE = 50;

  /**
   * Maximum length of a chat message in characters (CHAT-05). The frontend mirrors this bound
   * so the limit is enforced before sending as well as on the server.
   */
  static final int MAX_MESSAGE_LENGTH = 500;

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
  public MessageDiscussion handleMessage(String roomId, Message message) {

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
  public Page<Message> getMessagesPage(String roomId, int page, int size) {

    int boundedPage = Math.max(page, 0);
    int boundedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    PageRequest pageRequest =
        PageRequest.of(boundedPage, boundedSize, Sort.by("timestamp", "id").ascending());
    Page<com.platform.chat.model.Message> storedPage =
        messageRepository.findAllByRoomId(roomId, pageRequest);
    Page<Message> responsePage = storedPage.map(this::mapToResponseMessage);
    return responsePage;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public List<Message> getLatestMessages(String roomId, int size) {

    int boundedSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    long totalMessages = messageRepository.countByRoomId(roomId);
    if (totalMessages == 0) {
      return List.of();
    }
    int lastPage = (int) ((totalMessages - 1) / boundedSize);
    List<Message> latest =
        new ArrayList<>(getMessagesPage(roomId, lastPage, boundedSize).getContent());
    // The last page may be short (total not a multiple of the page size);
    // top it up from the tail of the previous page so callers always get
    // the most recent `boundedSize` messages, not just the last page.
    while (latest.size() < boundedSize && lastPage > 0) {
      lastPage--;
      List<Message> previousPage = getMessagesPage(roomId, lastPage, boundedSize).getContent();
      if (previousPage.isEmpty()) {
        break;
      }
      int needed = Math.min(boundedSize - latest.size(), previousPage.size());
      latest.addAll(0, previousPage.subList(previousPage.size() - needed, previousPage.size()));
    }
    return latest;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public Message addMessage(String roomId, Message message) {

    com.platform.chat.model.Message storedMessage = new com.platform.chat.model.Message();
    storedMessage.setRoomId(roomId);
    storedMessage.setSender(message.getSenderName());
    storedMessage.setRecipient(message.getReceiverName());
    storedMessage.setMessage(message.getMessage());
    Instant sendTime = Instant.now();
    storedMessage.setTimestamp(sendTime);

    com.platform.chat.model.Message persistedMessage = messageRepository.save(storedMessage);
    Message savedMessage =
        mapToResponseMessage(persistedMessage != null ? persistedMessage : storedMessage);
    return savedMessage;
  }

  /**
   * {@inheritDoc}
   */
  @Override
  public void deleteMessagesByRoomId(String roomId) {
    messageRepository.deleteByRoomId(roomId);
  }

  private MessageDiscussion messageDiscussionForNewMessage(String roomId, Message message) {

    validateMessage(message);
    message.setMessage(message.getMessage().trim());
    Message savedMessage = addMessage(roomId, message);
    List<Message> newMessages = List.of(savedMessage);
    MessageDiscussion discussion = buildMessageDiscussion(GameRoomStatus.MESSAGE, newMessages);
    return discussion;
  }

  private MessageDiscussion messageDiscussionForRoomHistory(String roomId) {

    List<Message> roomHistory = getLatestMessages(roomId, JOIN_HISTORY_SIZE);
    MessageDiscussion discussion = buildMessageDiscussion(GameRoomStatus.JOIN, roomHistory);
    return discussion;
  }

  private MessageDiscussion messageDiscussionAfterLeave(String roomId) {

    // CHAT-03: a participant leaving is not a room closure. Persisted history is
    // preserved for the remaining players; only an explicit deleteMessagesByRoomId() call
    // (room closure / retention) may remove it. Broadcast an empty LEAVE so
    // subscribers know a participant left without clearing their history.
    List<Message> noMessages = List.of();
    MessageDiscussion discussion = buildMessageDiscussion(GameRoomStatus.LEAVE, noMessages);
    return discussion;
  }

  /**
   * Validates a MESSAGE event's text (CHAT-05): it must be present, non-blank after trimming and
   * within {@link #MAX_MESSAGE_LENGTH}. JOIN and LEAVE events carry no text and are not validated.
   *
   * @param message the incoming message
   * @throws ChatValidationException when the text is missing, blank or too long
   */
  private static void validateMessage(Message message) {

    String text = message.getMessage();
    if (text == null || text.isBlank()) {
      throw new ChatValidationException("Chat message must not be blank");
    }
    if (text.trim().length() > MAX_MESSAGE_LENGTH) {
      throw new ChatValidationException(
          "Chat message must not exceed " + MAX_MESSAGE_LENGTH + " characters");
    }
  }

  private MessageDiscussion buildMessageDiscussion(GameRoomStatus status, List<Message> messages) {

    MessageDiscussion discussion = new MessageDiscussion(status, messages);
    return discussion;
  }

  private Message mapToResponseMessage(com.platform.chat.model.Message storedMessage) {

    Instant timestamp = storedMessage.getTimestamp();
    String date = toDateString(timestamp);

    Message responseMessage = new Message();
    responseMessage.setId(storedMessage.getId());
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
