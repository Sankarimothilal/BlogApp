package com.blogsphere.repository;

import com.blogsphere.entity.PostViewDedup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
public interface PostViewDedupRepository extends JpaRepository<PostViewDedup, Long> {

    Optional<PostViewDedup> findByPost_IdAndViewerKey(Long postId, String viewerKey);

    @Transactional
    long deleteByViewedAtBefore(java.time.LocalDateTime cutoff);

    @Transactional
    void deleteByPost_Id(Long postId);
}
