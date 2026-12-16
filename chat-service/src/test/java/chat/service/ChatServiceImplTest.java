package chat.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import chat.dto.Message;
import chat.repository.MessageRepository;

class ChatServiceImplTest {

    private static final String SENDER = "sender";

	private static final String RECIPIENT = "recipient";

	private static final String MESSAGE = "message";

	private static final String ROOM_ID = "roomId";

	@Mock
    private MessageRepository messageRepository;

    @InjectMocks
    private ChatServiceImpl chatService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void testGetMessagesByGameRoom() {

        List<chat.model.Message> messages = List.of(persistedMessage(
                Instant.parse("2026-01-01T00:00:00Z")));

        when(messageRepository.findAllByRoomIdOrderByTimestampAsc(ROOM_ID)).thenReturn(messages);

        List<Message> result = chatService.getMessagesByGameRoom(ROOM_ID);

        verify(messageRepository).findAllByRoomIdOrderByTimestampAsc(ROOM_ID);

        assertEquals(1, result.size());
        Message resultMessage = result.get(0);
        assertEquals(MESSAGE, resultMessage.getMessage());
        assertEquals(RECIPIENT, resultMessage.getReceiverName());
        assertEquals(SENDER, resultMessage.getSenderName());
        // P1: timestamps are now returned to clients.
        assertEquals("2026-01-01T00:00:00Z", resultMessage.getDate());
    }

    @Test
    void testGetMessagesByGameRoomLegacyMessageWithoutTimestamp() {
        // Messages persisted before the P1 fix have no timestamp.
        when(messageRepository.findAllByRoomIdOrderByTimestampAsc(ROOM_ID))
                .thenReturn(List.of(persistedMessage(null)));

        List<Message> result = chatService.getMessagesByGameRoom(ROOM_ID);

        assertEquals(1, result.size());
        assertNull(result.get(0).getDate());
    }

    @Test
    void testAddMessageToGameRoomChat() {

        Message incoming = new Message();
        incoming.setSenderName(SENDER);
        incoming.setReceiverName(RECIPIENT);
        incoming.setMessage(MESSAGE);

        Message saved = chatService.addMessageToGameRoomChat(ROOM_ID, incoming);

        ArgumentCaptor<chat.model.Message> captor = ArgumentCaptor.forClass(chat.model.Message.class);
        verify(messageRepository).save(captor.capture());

        chat.model.Message persisted = captor.getValue();
        assertEquals(ROOM_ID, persisted.getRoomId());
        assertEquals(SENDER, persisted.getSender());
        assertEquals(RECIPIENT, persisted.getRecipient());
        assertEquals(MESSAGE, persisted.getMessage());
        // P1: the send time is persisted.
        assertNotNull(persisted.getTimestamp());

        // P1: the stored dto (with timestamp) is returned so the controller
        // can broadcast only the new message.
        assertEquals(SENDER, saved.getSenderName());
        assertEquals(RECIPIENT, saved.getReceiverName());
        assertEquals(MESSAGE, saved.getMessage());
        assertEquals(persisted.getTimestamp().toString(), saved.getDate());
    }

    @Test
    void testDeleteChatRemovesPersistedHistory() {

        chatService.deleteChat(ROOM_ID);

        // P1: LEAVE must delete the room's messages from MongoDB, not just an
        // unused in-memory map.
        verify(messageRepository).deleteByRoomId(ROOM_ID);
    }

    private static chat.model.Message persistedMessage(Instant timestamp) {
        chat.model.Message m = new chat.model.Message();
        m.setRoomId(ROOM_ID);
        m.setSender(SENDER);
        m.setRecipient(RECIPIENT);
        m.setMessage(MESSAGE);
        m.setTimestamp(timestamp);
        return m;
    }

}