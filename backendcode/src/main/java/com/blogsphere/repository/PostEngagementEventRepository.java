package com.blogsphere.repository;

import com.blogsphere.entity.PostEngagementEvent;
import com.blogsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;

public interface PostEngagementEventRepository extends JpaRepository<PostEngagementEvent, Long> {

    long countByPost_IdAndEventType(Long postId, String eventType);

    interface DailyAggregate {
        LocalDate getEventDay();
        String getEventType();
        Long getEventCount();
    }

    interface PostAggregate {
        Long getPostId();
        String getEventType();
        Long getEventCount();
    }

    @Query(value = "SELECT DATE(e.created_at) AS eventDay, e.event_type AS eventType, COUNT(*) AS eventCount " +
            "FROM post_engagement_events e JOIN posts p ON p.id = e.post_id " +
            "WHERE p.author_id = :authorId AND p.status = 'PUBLISHED' " +
            "AND e.created_at >= :start AND e.created_at < :end " +
            "GROUP BY DATE(e.created_at), e.event_type ORDER BY eventDay", nativeQuery = true)
    List<DailyAggregate> findDailyAuthorEngagement(@Param("authorId") Long authorId,
                                                    @Param("start") LocalDateTime start,
                                                    @Param("end") LocalDateTime end);

    @Query(value = "SELECT p.id AS postId, e.event_type AS eventType, COUNT(*) AS eventCount " +
            "FROM post_engagement_events e JOIN posts p ON p.id = e.post_id " +
            "WHERE p.author_id = :authorId AND p.status = 'PUBLISHED' " +
            "AND e.created_at >= :start AND e.created_at < :end " +
            "GROUP BY p.id, e.event_type", nativeQuery = true)
    List<PostAggregate> findAuthorPostEngagement(@Param("authorId") Long authorId,
                                                  @Param("start") LocalDateTime start,
                                                  @Param("end") LocalDateTime end);

    @Modifying
    @Query("DELETE FROM PostEngagementEvent e WHERE e.post.id = :postId")
    void deleteByPostId(@Param("postId") Long postId);
}
