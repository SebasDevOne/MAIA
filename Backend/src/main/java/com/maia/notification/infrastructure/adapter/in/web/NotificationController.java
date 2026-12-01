package com.maia.notification.infrastructure.adapter.in.web;

import com.maia.shared.error.NotFoundException;
import com.maia.shared.security.CurrentUser;
import com.maia.shared.web.PageParams;
import com.maia.shared.web.Paged;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Avisos del usuario actual (las crea la base, ver V7). Cada consulta filtra por el id del token, asi que nadie lee
 * ni marca avisos ajenos. El cliente los consulta por sondeo.
 */
@RestController
@RequestMapping("/api/notifications")
class NotificationController {

    private final JdbcClient jdbc;

    NotificationController(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    ResponseEntity<List<Notification>> list(Authentication authentication,
                                            @RequestParam(defaultValue = "false") boolean unread,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        long userId = CurrentUser.from(authentication).id();
        PageParams params = new PageParams(page, size);
        String where = " FROM notification WHERE user_id = :userId AND (NOT :unread OR NOT notification_is_read)";
        long total = jdbc.sql("SELECT count(*)" + where).param("userId", userId).param("unread", unread)
                .query(Long.class).single();
        List<Notification> items = jdbc.sql("""
                        SELECT notification_id, ticket_id, notification_type, notification_message,
                               notification_is_read, notification_created_at
                        """ + where + """
                         ORDER BY notification_created_at DESC, notification_id DESC
                        LIMIT :limit OFFSET :offset
                        """)
                .param("userId", userId).param("unread", unread)
                .param("limit", params.size()).param("offset", params.offset())
                .query((rs, row) -> {
                    long ticketId = rs.getLong("ticket_id");
                    Long ticket = rs.wasNull() ? null : ticketId;
                    return new Notification(rs.getLong("notification_id"), ticket,
                            rs.getString("notification_type"), rs.getString("notification_message"),
                            rs.getBoolean("notification_is_read"),
                            rs.getObject("notification_created_at", OffsetDateTime.class).toInstant());
                })
                .list();
        return new Paged<>(items, total).toResponse();
    }

    @GetMapping("/unread-count")
    UnreadCount unreadCount(Authentication authentication) {
        return new UnreadCount(jdbc.sql(
                        "SELECT count(*) FROM notification WHERE user_id = :userId AND NOT notification_is_read")
                .param("userId", CurrentUser.from(authentication).id())
                .query(Long.class).single());
    }

    @PutMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markRead(@PathVariable long id, Authentication authentication) {
        int updated = jdbc.sql("""
                        UPDATE notification SET notification_is_read = TRUE
                        WHERE notification_id = :id AND user_id = :userId
                        """)
                .param("id", id).param("userId", CurrentUser.from(authentication).id()).update();
        if (updated == 0) {
            throw new NotFoundException("No se encontro la notificacion " + id);
        }
    }

    @PutMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void markAllRead(Authentication authentication) {
        jdbc.sql("UPDATE notification SET notification_is_read = TRUE WHERE user_id = :userId AND NOT notification_is_read")
                .param("userId", CurrentUser.from(authentication).id()).update();
    }

    record Notification(long id, Long ticketId, String type, String message, boolean read, Instant createdAt) {
    }

    record UnreadCount(long unread) {
    }
}
