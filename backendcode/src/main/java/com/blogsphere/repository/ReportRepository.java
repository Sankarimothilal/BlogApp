package com.blogsphere.repository;

import com.blogsphere.entity.Report;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.blogsphere.entity.Post;
import com.blogsphere.entity.User;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.time.LocalDateTime;

@Repository
public interface ReportRepository extends JpaRepository<Report, Long> {
    List<Report> findByStatusOrderByCreatedAtDesc(String status);
    List<Report> findAllByOrderByCreatedAtDesc();
    long countByStatus(String status);

    Page<Report> findByReportedByOrderByCreatedAtDesc(User reportedBy, Pageable pageable);

    boolean existsByReportedByAndPostAndReasonAndCreatedAtAfter(
            User reportedBy, Post post, String reason, LocalDateTime createdAt);

    @Modifying
    @Query("DELETE FROM Report r WHERE r.post.id = :postId")
    void deleteForPost(@Param("postId") Long postId);
}
