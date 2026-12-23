package com.platform.chat.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/**
 * Unit tests for {@link ChatServiceImpl}: the status-event dispatch, the persisted-history
 * operations (paged, oldest first, id tie-break — CHAT-04) and the entity-to-dto mapping, all
 * against a mocked repository.
 */
@ExtendWith(MockitoExtension.class)
class ChatServiceImplTest {

  private static final String SENDER = "sender";

  private static final String RECIPIENT = "recipient";

  private static final String MESSAGE = "message";

  private static final String ROOM_ID = "roomId";

  private static final String MESSAGE_ID = "64b64c2f9f1b2a3c4d5e6f70";

  private static final Instant TIMESTAMP = Instant.parse("2026-01-01T00:00:00Z");

  private static final String TIMESTAMP_STRING = "2026-01-01T00:00:00Z";

  private static final int SINGLE_MESSAGE_COUNT = 1;

  private static final int NO_MESSAGES = 0;

  private static final int FIRST_MESSAGE_INDEX = 0;

  private static final int FIRST_PAGE = 0;

  private static final int PAGE_SIZE = 20;

  @Mock private MessageRepository messageRepository;

  @InjectMocks private ChatServiceImpl chatService;

  @Test
  void testHandleChatMessagePersistsAndReturnsTheNewMessage() {

    stubSaveReturnsThePersistedEntity();
    Message incomingMessage = incomingMessage(GameRoomStatus.MESSAGE);

    MessageDiscussion discussion = chatService.handleMessage(ROOM_ID, incomingMessage);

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
  void testHandleChatMessageJoinReturnsTheLatestBoundedHistoryPage() {

    com.platform.chat.model.Message storedMessage = persistedMessage(TIMESTAMP);
    Page<com.platform.chat.model.Message> storedPage =
        new PageImpl<>(List.of(storedMessage), PageRequest.of(FIRST_PAGE, PAGE_SIZE), 1);
    when(messageRepository.countByRoomId(ROOM_ID)).thenReturn(1L);
    when(messageRepository.findAllByRoomId(any(), any())).thenReturn(storedPage);

    Message incomingMessage = incomingMessage(GameRoomStatus.JOIN);

    MessageDiscussion discussion = chatService.handleMessage(ROOM_ID, incomingMessage);

    GameRoomStatus discussionStatus = discussion.getStatus();
    assertThat(discussionStatus).isEqualTo(GameRoomStatus.JOIN);

    List<Message> discussionMessages = discussion.getMessages();
    int messageCount = discussionMessages.size();
    assertThat(messageCount).isEqualTo(SINGLE_MESSAGE_COUNT);

    Message historyMessage = discussionMessages.get(FIRST_MESSAGE_INDEX);
    assertThat(historyMessage.getDate()).isEqualTo(TIMESTAMP_STRING);
    assertThat(historyMessage.getId()).isEqualTo(MESSAGE_ID);
  }

  @Test
  void testHandleChatMessageJoinWithEmptyHistoryBroadcastsNoMessages() {

    when(messageRepository.countByRoomId(ROOM_ID)).thenReturn(0L);

    MessageDiscussion discussion =
        chatService.handleMessage(ROOM_ID, incomingMessage(GameRoomStatus.JOIN));

    assertThat(discussion.getStatus()).isEqualTo(GameRoomStatus.JOIN);
    assertThat(discussion.getMessages()).isEmpty();
  }

  @Test
  void testHandleChatMessageLeavePreservesTheRoomHistory() {

    Message incomingMessage = incomingMessage(GameRoomStatus.LEAVE);

    MessageDiscussion discussion = chatService.handleMessage(ROOM_ID, incomingMessage);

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

    MessageDiscussion discussion = chatService.handleMessage(ROOM_ID, incomingMessage);

    assertThat(discussion).isNull();
    verifyNoInteractions(messageRepository);
  }

  @Test
  void testGetMessagesPageReturnsHistoryOldestFirstWithIdTieBreak() {

    com.platform.chat.model.Message storedMessage = persistedMessage(TIMESTAMP);
    Page<com.platform.chat.model.Message> storedPage =
        new PageImpl<>(List.of(storedMessage), PageRequest.of(FIRST_PAGE, PAGE_SIZE), 1);
    when(messageRepository.findAllByRoomId(any(), any())).thenReturn(storedPage);

    Page<Message> resultPage = chatService.getMessagesPage(ROOM_ID, FIRST_PAGE, PAGE_SIZE);

    ArgumentCaptor<org.springframework.data.domain.Pageable> pageableCaptor =
        ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
    verify(messageRepository).findAllByRoomId(any(), pageableCaptor.capture());
    Sort sort = pageableCaptor.getValue().getSort();
    assertThat(sort.getOrderFor("timestamp")).isNotNull();
    assertThat(sort.getOrderFor("id")).isNotNull();

    List<Message> resultMessages = resultPage.getContent();
    int messageCount = resultMessages.size();
    assertThat(messageCount).isEqualTo(SINGLE_MESSAGE_COUNT);

    Message resultMessage = resultMessages.get(FIRST_MESSAGE_INDEX);
    assertThat(resultMessage.getMessage()).isEqualTo(MESSAGE);
    assertThat(resultMessage.getReceiverName()).isEqualTo(RECIPIENT);
    assertThat(resultMessage.getSenderName()).isEqualTo(SENDER);
    assertThat(resultMessage.getDate()).isEqualTo(TIMESTAMP_STRING);
    assertThat(resultMessage.getId()).isEqualTo(MESSAGE_ID);
  }

  @Test
  void testGetMessagesPageClampsOutOfRangePageAndSize() {

    Page<com.platform.chat.model.Message> emptyPage =
        new PageImpl<>(List.of(), PageRequest.of(FIRST_PAGE, 1), 0);
    when(messageRepository.findAllByRoomId(any(), any())).thenReturn(emptyPage);

    chatService.getMessagesPage(ROOM_ID, -1, 10_000);

    ArgumentCaptor<org.springframework.data.domain.Pageable> pageableCaptor =
        ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
    verify(messageRepository).findAllByRoomId(any(), pageableCaptor.capture());
    assertThat(pageableCaptor.getValue().getPageNumber()).isZero();
    assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(ChatServiceImpl.MAX_PAGE_SIZE);
  }

  @Test
  void testGetMessagesHandlesLegacyMessagesWithoutTimestamp() {

    com.platform.chat.model.Message legacyMessage = persistedMessage(null);
    Page<com.platform.chat.model.Message> storedPage =
        new PageImpl<>(List.of(legacyMessage), PageRequest.of(FIRST_PAGE, PAGE_SIZE), 1);
    when(messageRepository.findAllByRoomId(any(), any())).thenReturn(storedPage);

    Page<Message> resultPage = chatService.getMessagesPage(ROOM_ID, FIRST_PAGE, PAGE_SIZE);

    Message resultMessage = resultPage.getContent().get(FIRST_MESSAGE_INDEX);
    assertThat(resultMessage.getDate()).isNull();
  }

  @Test
  void testGetLatestMessagesAddressesTheLastPage() {

    com.platform.chat.model.Message storedMessage = persistedMessage(TIMESTAMP);
    when(messageRepository.countByRoomId(ROOM_ID)).thenReturn(61L);
    // Page 3 holds the single last message; page 2 is full. The latest
    // PAGE_SIZE messages span both pages (CHAT-04 top-up).
    when(messageRepository.findAllByRoomId(any(), any()))
        .thenAnswer(invocation -> {
          org.springframework.data.domain.Pageable pageable = invocation.getArgument(1);
          int pageNumber = pageable.getPageNumber();
          List<com.platform.chat.model.Message> content =
              pageNumber == 3
                  ? List.of(storedMessage)
                  : java.util.Collections.nCopies(PAGE_SIZE, storedMessage);
          return new PageImpl<>(content, PageRequest.of(pageNumber, PAGE_SIZE), 61);
        });

    List<Message> resultMessages = chatService.getLatestMessages(ROOM_ID, PAGE_SIZE);

    ArgumentCaptor<org.springframework.data.domain.Pageable> pageableCaptor =
        ArgumentCaptor.forClass(org.springframework.data.domain.Pageable.class);
    verify(messageRepository, org.mockito.Mockito.atLeastOnce())
        .findAllByRoomId(any(), pageableCaptor.capture());
    assertThat(pageableCaptor.getAllValues())
        .extracting(org.springframework.data.domain.Pageable::getPageNumber)
        .containsExactly(3, 2);

    assertThat(resultMessages).hasSize(PAGE_SIZE);
  }

  @Test
  void testAddMessageToGameRoomChatPersistsAndReturnsTheStoredMessage() {

    stubSaveReturnsThePersistedEntity();
    Message incomingMessage = incomingMessage(GameRoomStatus.MESSAGE);

    Message savedMessage = chatService.addMessage(ROOM_ID, incomingMessage);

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
  void testBlankMessageIsRejectedWithoutPersisting() {

    Message blankMessage = incomingMessage(GameRoomStatus.MESSAGE);
    blankMessage.setMessage("   ");

    assertThatThrownBy(() -> chatService.handleMessage(ROOM_ID, blankMessage))
        .isInstanceOf(ChatValidationException.class)
        .hasMessageContaining("blank");
    verifyNoInteractions(messageRepository);
  }

  @Test
  void testNullMessageIsRejectedWithoutPersisting() {

    Message nullMessage = incomingMessage(GameRoomStatus.MESSAGE);
    nullMessage.setMessage(null);

    assertThatThrownBy(() -> chatService.handleMessage(ROOM_ID, nullMessage))
        .isInstanceOf(ChatValidationException.class);
    verifyNoInteractions(messageRepository);
  }

  @Test
  void testOverLengthMessageIsRejectedWithoutPersisting() {

    Message longMessage = incomingMessage(GameRoomStatus.MESSAGE);
    longMessage.setMessage("x".repeat(ChatServiceImpl.MAX_MESSAGE_LENGTH + 1));

    assertThatThrownBy(() -> chatService.handleMessage(ROOM_ID, longMessage))
        .isInstanceOf(ChatValidationException.class)
        .hasMessageContaining(String.valueOf(ChatServiceImpl.MAX_MESSAGE_LENGTH));
    verifyNoInteractions(messageRepository);
  }

  @Test
  void testMessageAtMaximumLengthIsAccepted() {

    stubSaveReturnsThePersistedEntity();
    Message maxMessage = incomingMessage(GameRoomStatus.MESSAGE);
    maxMessage.setMessage("x".repeat(ChatServiceImpl.MAX_MESSAGE_LENGTH));

    MessageDiscussion discussion = chatService.handleMessage(ROOM_ID, maxMessage);

    assertThat(discussion.getMessages()).hasSize(SINGLE_MESSAGE_COUNT);
  }

  @Test
  void testMessageTextIsTrimmedBeforePersisting() {

    stubSaveReturnsThePersistedEntity();
    Message paddedMessage = incomingMessage(GameRoomStatus.MESSAGE);
    paddedMessage.setMessage("  " + MESSAGE + "  ");

    chatService.handleMessage(ROOM_ID, paddedMessage);

    ArgumentCaptor<com.platform.chat.model.Message> storedMessageCaptor =
        ArgumentCaptor.forClass(com.platform.chat.model.Message.class);
    verify(messageRepository).save(storedMessageCaptor.capture());
    assertThat(storedMessageCaptor.getValue().getMessage()).isEqualTo(MESSAGE);
  }

  @Test
  void testDeleteChatRemovesThePersistedHistory() {

    chatService.deleteMessagesByRoomId(ROOM_ID);

    verify(messageRepository).deleteByRoomId(ROOM_ID);
  }

  private void stubSaveReturnsThePersistedEntity() {

    // MongoDB assigns the document id on save; mirror that so the dto carries the id.
    when(messageRepository.save(any(com.platform.chat.model.Message.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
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
    storedMessage.setId(MESSAGE_ID);
    storedMessage.setRoomId(ROOM_ID);
    storedMessage.setSender(SENDER);
    storedMessage.setRecipient(RECIPIENT);
    storedMessage.setMessage(MESSAGE);
    storedMessage.setTimestamp(timestamp);
    return storedMessage;
  }
}
