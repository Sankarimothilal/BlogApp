package com.blogsphere.repository;

import com.blogsphere.entity.Post;
import com.blogsphere.entity.ReadingHistory;
import com.blogsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReadingHistoryRepository extends JpaRepository<ReadingHistory, Long> {
    Optional<ReadingHistory> findByUserAndPost(User user, Post post);
    List<ReadingHistory> findByUserOrderByViewedAtDesc(User user);
    List<ReadingHistory> findTop5ByUserAndPost_StatusOrderByViewedAtDesc(User user, String status);
    long countByUser(User user);
    void deleteByUser(User user);

    @Modifying
    @Query("DELETE FROM ReadingHistory h WHERE h.post.id = :postId")
    void deleteForPost(@Param("postId") Long postId);
}
