package com.platform.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import com.platform.chat.repository.MessageRepository;
import com.platform.chat.util.GameRoomStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link ChatServiceImpl}: the status-event dispatch, the persisted-history
 * operations and the entity-to-dto mapping, all against a mocked repository.
 */
@ExtendWith(MockitoExtension.class)
class ChatServiceImplTest {

  private static final String SENDER = "sender";

  private static final String RECIPIENT = "recipient";

  private static final String MESSAGE = "message";

  private static final String ROOM_ID = "roomId";

  private static final Instant TIMESTAMP = Instant.parse("2026-01-01T00:00:00Z");

  private static final String TIMESTAMP_STRING = "2026-01-01T00:00:00Z";

  private static final int SINGLE_MESSAGE_COUNT = 1;

  private static final int NO_MESSAGES = 0;

  private static final int FIRST_MESSAGE_INDEX = 0;

  @Mock private MessageRepository messageRepository;

  @InjectMocks private ChatServiceImpl chatService;

  @Test
  void testHandleChatMessagePersistsAndReturnsTheNewMessage() {

    Message incomingMessage = incomingMessage(GameRoomStatus.MESSAGE);

    MessageDiscussion discussion = chatService.handleChatMessage(ROOM_ID, incomingMessage);

    GameRoomStatus discussionStatus = discussion.getStatus();
    assertThat(discussionStatus).isEqualTo(GameRoomStatus.MESSAGE);

    List<Message> discussionMessages = discussion.getMessages();
    int messageCount = discussionMessages.size();
    assertThat(messageCount).isEqualTo(SINGLE_MESSAGE_COUNT);

    Message broadcastMessage = discussionMessages.get(FIRST_MESSAGE_INDEX);
    assertThat(broadcastMessage.getSenderName()).isEqualTo(SENDER);
    assertThat(broadcastMessage.getDate()).isNotNull();

    ArgumentCaptor<com.platform.chat.model.Message> storedMessageCaptor =
        ArgumentCaptor.forClass(com.platform.chat.model.Message.class);
    verify(messageRepository).save(storedMessageCaptor.capture());

    com.platform.chat.model.Message savedMessage = storedMessageCaptor.getValue();
    assertThat(savedMessage.getRoomId()).isEqualTo(ROOM_ID);
    assertThat(savedMessage.getTimestamp()).isNotNull();
  }

  @Test
  void testHandleChatMessageJoinReturnsTheRoomHistory() {

    com.platform.chat.model.Message storedMessage = persistedMessage(TIMESTAMP);
    List<com.platform.chat.model.Message> storedMessages = List.of(storedMessage);
    when(messageRepository.findAllByRoomIdOrderByTimestampAsc(ROOM_ID)).thenReturn(storedMessages);

    Message incomingMessage = incomingMessage(GameRoomStatus.JOIN);

    MessageDiscussion discussion = chatService.handleChatMessage(ROOM_ID, incomingMessage);

    GameRoomStatus discussionStatus = discussion.getStatus();
    assertThat(discussionStatus).isEqualTo(GameRoomStatus.JOIN);

    List<Message> discussionMessages = discussion.getMessages();
    int messageCount = discussionMessages.size();
    assertThat(messageCount).isEqualTo(SINGLE_MESSAGE_COUNT);

    Message historyMessage = discussionMessages.get(FIRST_MESSAGE_INDEX);
    assertThat(historyMessage.getDate()).isEqualTo(TIMESTAMP_STRING);
  }

  @Test
  void testHandleChatMessageLeavePreservesTheRoomHistory() {

    Message incomingMessage = incomingMessage(GameRoomStatus.LEAVE);

    MessageDiscussion discussion = chatService.handleChatMessage(ROOM_ID, incomingMessage);

    // CHAT-03: a participant leaving must not delete the room's persisted history.
    verifyNoInteractions(messageRepository);

    GameRoomStatus discussionStatus = discussion.getStatus();
    assertThat(discussionStatus).isEqualTo(GameRoomStatus.LEAVE);

    List<Message> discussionMessages = discussion.getMessages();
    int messageCount = discussionMessages.size();
    assertThat(messageCount).isEqualTo(NO_MESSAGES);
  }

  @Test
  void testHandleChatMessageWithNullStatusIsIgnored() {

    Message incomingMessage = incomingMessage(null);

    MessageDiscussion discussion = chatService.handleChatMessage(ROOM_ID, incomingMessage);

    assertThat(discussion).isNull();
    verifyNoInteractions(messageRepository);
  }

  @Test
  void testGetMessagesByGameRoomReturnsHistoryOldestFirst() {

    com.platform.chat.model.Message storedMessage = persistedMessage(TIMESTAMP);
    List<com.platform.chat.model.Message> storedMessages = List.of(storedMessage);
    when(messageRepository.findAllByRoomIdOrderByTimestampAsc(ROOM_ID)).thenReturn(storedMessages);

    List<Message> resultMessages = chatService.getMessagesByGameRoom(ROOM_ID);

    verify(messageRepository).findAllByRoomIdOrderByTimestampAsc(ROOM_ID);

    int messageCount = resultMessages.size();
    assertThat(messageCount).isEqualTo(SINGLE_MESSAGE_COUNT);

    Message resultMessage = resultMessages.get(FIRST_MESSAGE_INDEX);
    assertThat(resultMessage.getMessage()).isEqualTo(MESSAGE);
    assertThat(resultMessage.getReceiverName()).isEqualTo(RECIPIENT);
    assertThat(resultMessage.getSenderName()).isEqualTo(SENDER);
    assertThat(resultMessage.getDate()).isEqualTo(TIMESTAMP_STRING);
  }

  @Test
  void testGetMessagesHandlesLegacyMessagesWithoutTimestamp() {

    com.platform.chat.model.Message legacyMessage = persistedMessage(null);
    List<com.platform.chat.model.Message> storedMessages = List.of(legacyMessage);
    when(messageRepository.findAllByRoomIdOrderByTimestampAsc(ROOM_ID)).thenReturn(storedMessages);

    List<Message> resultMessages = chatService.getMessagesByGameRoom(ROOM_ID);

    int messageCount = resultMessages.size();
    assertThat(messageCount).isEqualTo(SINGLE_MESSAGE_COUNT);

    Message resultMessage = resultMessages.get(FIRST_MESSAGE_INDEX);
    assertThat(resultMessage.getDate()).isNull();
  }

  @Test
  void testAddMessageToGameRoomChatPersistsAndReturnsTheStoredMessage() {

    Message incomingMessage = incomingMessage(GameRoomStatus.MESSAGE);

    Message savedMessage = chatService.addMessageToGameRoomChat(ROOM_ID, incomingMessage);

    ArgumentCaptor<com.platform.chat.model.Message> storedMessageCaptor =
        ArgumentCaptor.forClass(com.platform.chat.model.Message.class);
    verify(messageRepository).save(storedMessageCaptor.capture());

    com.platform.chat.model.Message persistedMessage = storedMessageCaptor.getValue();
    assertThat(persistedMessage.getRoomId()).isEqualTo(ROOM_ID);
    assertThat(persistedMessage.getSender()).isEqualTo(SENDER);
    assertThat(persistedMessage.getRecipient()).isEqualTo(RECIPIENT);
    assertThat(persistedMessage.getMessage()).isEqualTo(MESSAGE);
    assertThat(persistedMessage.getTimestamp()).isNotNull();

    assertThat(savedMessage.getSenderName()).isEqualTo(SENDER);
    assertThat(savedMessage.getReceiverName()).isEqualTo(RECIPIENT);
    assertThat(savedMessage.getMessage()).isEqualTo(MESSAGE);

    Instant persistedTimestamp = persistedMessage.getTimestamp();
    String persistedDateString = persistedTimestamp.toString();
    assertThat(savedMessage.getDate()).isEqualTo(persistedDateString);
  }

  @Test
  void testDeleteChatRemovesThePersistedHistory() {

    chatService.deleteChat(ROOM_ID);

    verify(messageRepository).deleteByRoomId(ROOM_ID);
  }

  private static Message incomingMessage(GameRoomStatus status) {

    Message message = new Message();
    message.setSenderName(SENDER);
    message.setReceiverName(RECIPIENT);
    message.setMessage(MESSAGE);
    message.setStatus(status);
    return message;
  }

  private static com.platform.chat.model.Message persistedMessage(Instant timestamp) {

    com.platform.chat.model.Message storedMessage = new com.platform.chat.model.Message();
    storedMessage.setRoomId(ROOM_ID);
    storedMessage.setSender(SENDER);
    storedMessage.setRecipient(RECIPIENT);
    storedMessage.setMessage(MESSAGE);
    storedMessage.setTimestamp(timestamp);
    return storedMessage;
  }
}
