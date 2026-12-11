package com.blogsphere.service;

import com.blogsphere.entity.Notification;
import com.blogsphere.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class NotificationSseServiceTest {

    @Test
    void sendsOnlyToRecipientSessionsAndClosesOnlyTheLoggedOutToken() throws Exception {
        RecordingNotificationSseService service = new RecordingNotificationSseService();
        SseEmitter firstSession = service.subscribe(1L, service.fingerprintToken("token-one"), () -> 0, List::of);
        SseEmitter secondSession = service.subscribe(1L, service.fingerprintToken("token-two"), () -> 0, List::of);
        SseEmitter otherUserSession = service.subscribe(2L, service.fingerprintToken("token-three"), () -> 0, List::of);

        service.publish(notification(1L, 42L));
        verify(firstSession, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        verify(secondSession, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        verify(otherUserSession, times(1)).send(any(SseEmitter.SseEventBuilder.class));

        service.closeConnectionsForToken("token-one");
        verify(firstSession).complete();
        verify(secondSession, times(0)).complete();

        service.publish(notification(1L, 43L));
        verify(firstSession, times(2)).send(any(SseEmitter.SseEventBuilder.class));
        verify(secondSession, times(3)).send(any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    void replaysMissedRecipientEventsAndDisconnectsBrokenStreamsWithoutThrowing() throws Exception {
        RecordingNotificationSseService service = new RecordingNotificationSseService();
        Notification missedNotification = notification(5L, 100L);
        SseEmitter replaySession = service.subscribe(5L, service.fingerprintToken("replay-token"),
                () -> 2, () -> List.of(missedNotification));
        verify(replaySession, times(2)).send(any(SseEmitter.SseEventBuilder.class));

        SseEmitter brokenSession = service.subscribe(6L, service.fingerprintToken("broken-token"), () -> 0, List::of);
        doThrow(new IOException("client disconnected"))
                .when(brokenSession).send(any(SseEmitter.SseEventBuilder.class));

        service.publish(notification(6L, 101L));
        verify(brokenSession).complete();
    }

    private Notification notification(long recipientId, long id) {
        User recipient = new User();
        recipient.setId(recipientId);
        User actor = new User();
        actor.setId(999L);
        Notification notification = new Notification(recipient, actor, "LIKE", "A post was liked.", "/post");
        notification.setId(id);
        return notification;
    }

    private static class RecordingNotificationSseService extends NotificationSseService {
        private final List<SseEmitter> createdEmitters = new ArrayList<>();

        @Override
        protected SseEmitter createEmitter() {
            SseEmitter emitter = mock(SseEmitter.class);
            createdEmitters.add(emitter);
            return emitter;
        }
    }
}
