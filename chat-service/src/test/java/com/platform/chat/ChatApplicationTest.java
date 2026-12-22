package com.platform.chat;

import static org.assertj.core.api.Assertions.assertThat;

import com.platform.chat.repository.MessageRepository;
import com.platform.chat.service.ChatService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Boots the chat application context and verifies the core beans are wired.
 *
 * <p>The run is hermetic: the MongoDB auto-configurations are excluded (Boot 4 package names)
 * because the application.yml points at a MongoDB instance that is not up in the test
 * environment, and the MongoDB repository the service needs is mocked.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(
    properties = {
      "platform.app.jwtSecret=test-only-jwt-secret-0123456789abcdef0123456789abcdef",
      "eureka.client.enabled=false",
      "spring.autoconfigure.exclude="
          + "org.springframework.boot.mongodb.autoconfigure.MongoAutoConfiguration,"
          + "org.springframework.boot.data.mongodb.autoconfigure.DataMongoAutoConfiguration"
    })
class ChatApplicationTest {

  @MockitoBean private MessageRepository messageRepository;

  @Autowired private ChatService chatService;

  @Autowired private ApplicationContext applicationContext;

  @Test
  void testApplicationContextStarts() {

    assertThat(applicationContext).isNotNull();
  }

  @Test
  void testCoreBeansAreWired() {

    assertThat(chatService).isNotNull();
    assertThat(applicationContext.containsBean("chatServiceImpl")).isTrue();
  }
}
