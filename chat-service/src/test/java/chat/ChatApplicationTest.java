package chat;

import static org.assertj.core.api.Assertions.assertThat;

import chat.repository.MessageRepository;
import chat.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Boots the production chat application on a random port to prove the real configuration —
 * STOMP endpoint, broker destinations, MongoDB repository and the shared JWT handshake
 * interceptor — assembles cleanly.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatApplicationTest {

  @Autowired private ChatService chatService;

  @Autowired private MessageRepository messageRepository;

  @Test
  void testApplicationContextAssemblesTheChatServiceWiring() {

    assertThat(chatService).isNotNull();
    assertThat(messageRepository).isNotNull();
  }
}
