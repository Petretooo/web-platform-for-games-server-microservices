package com.platform.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.platform.chat.dto.Message;
import com.platform.chat.dto.MessageDiscussion;
import com.platform.chat.repository.MessageRepository;
import com.platform.chat.service.ChatService;
import com.platform.chat.service.ChatValidationException;
import com.platform.chat.util.GameRoomStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Integration tests against a real MongoDB container (QA-03): persistence, CHAT-04 paging and
 * ordering, JOIN catch-up and CHAT-05 validation are exercised against the actual store.
 * Skipped automatically when Docker is unavailable.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "eureka.client.enabled=false"
    })
class ChatServiceIntegrationTest {

  private static final MongoDBContainer MONGO = new MongoDBContainer("mongo:7");

  static {
    // Start eagerly: DynamicPropertySource is resolved while the Spring
    // context bootstraps, before @Testcontainers' @BeforeAll would run.
    MONGO.start();
  }

  @DynamicPropertySource
  static void mongoProperties(DynamicPropertyRegistry registry) {
    registry.add("spring.data.mongodb.uri", MONGO::getReplicaSetUrl);
  }

  @Autowired private ChatService chatService;

  @Autowired private MessageRepository messageRepository;

  @BeforeEach
  void cleanCollection() {
    messageRepository.deleteAll();
  }

  @Test
  void addMessagePersistsWithIdAndTimestamp() {
    Message saved = chatService.addMessage("room-it-1", message("hello"));

    assertThat(saved.getId()).isNotBlank();
    assertThat(saved.getDate()).isNotBlank();
    assertThat(messageRepository.countByRoomId("room-it-1")).isEqualTo(1);
  }

  @Test
  void historyPagesAreOldestFirstAndBounded() {
    for (int i = 0; i < 5; i++) {
      chatService.addMessage("room-it-2", message("msg-" + i));
    }

    var firstPage = chatService.getMessagesPage("room-it-2", 0, 2);
    var secondPage = chatService.getMessagesPage("room-it-2", 1, 2);

    assertThat(firstPage.getTotalElements()).isEqualTo(5);
    assertThat(firstPage.getContent())
        .extracting(Message::getMessage)
        .containsExactly("msg-0", "msg-1");
    assertThat(secondPage.getContent())
        .extracting(Message::getMessage)
        .containsExactly("msg-2", "msg-3");
  }

  @Test
  void latestMessagesReturnsTheLastBoundedPage() {
    for (int i = 0; i < 5; i++) {
      chatService.addMessage("room-it-3", message("msg-" + i));
    }

    assertThat(chatService.getLatestMessages("room-it-3", 2))
        .extracting(Message::getMessage)
        .containsExactly("msg-3", "msg-4");
  }

  @Test
  void joinBroadcastsThePersistedHistory() {
    chatService.addMessage("room-it-4", message("earlier"));

    MessageDiscussion discussion = chatService.handleMessage("room-it-4", joinEvent());

    assertThat(discussion.getMessages()).extracting(Message::getMessage).containsExactly("earlier");
  }

  @Test
  void blankAndOverlongMessagesAreRejectedBeforePersisting() {
    assertThatThrownBy(() -> chatService.handleMessage("room-it-5", messageEvent("   ")))
        .isInstanceOf(ChatValidationException.class);
    assertThatThrownBy(() -> chatService.handleMessage("room-it-5", messageEvent("x".repeat(501))))
        .isInstanceOf(ChatValidationException.class);
    assertThat(messageRepository.countByRoomId("room-it-5")).isZero();
  }

  @Test
  void deleteByRoomIdRemovesOnlyThatRoom() {
    chatService.addMessage("room-it-6", message("one"));
    chatService.addMessage("room-it-7", message("two"));

    chatService.deleteMessagesByRoomId("room-it-6");

    assertThat(messageRepository.countByRoomId("room-it-6")).isZero();
    assertThat(messageRepository.countByRoomId("room-it-7")).isEqualTo(1);
  }

  private static Message message(String text) {
    Message message = new Message();
    message.setSenderName("alice");
    message.setReceiverName("bob");
    message.setMessage(text);
    return message;
  }

  private static Message messageEvent(String text) {
    Message message = message(text);
    message.setStatus(GameRoomStatus.MESSAGE);
    return message;
  }

  private static Message joinEvent() {
    Message message = message("");
    message.setStatus(GameRoomStatus.JOIN);
    return message;
  }
}
