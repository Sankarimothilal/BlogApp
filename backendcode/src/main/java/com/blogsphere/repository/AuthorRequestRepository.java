package com.blogsphere.repository;

import com.blogsphere.entity.AuthorRequest;
import com.blogsphere.entity.AuthorRequestStatus;
import com.blogsphere.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AuthorRequestRepository extends JpaRepository<AuthorRequest, Long> {
    boolean existsByUserAndStatus(User user, AuthorRequestStatus status);
    List<AuthorRequest> findByStatusOrderByCreatedAtAsc(AuthorRequestStatus status);
    Optional<AuthorRequest> findFirstByUserOrderByCreatedAtDesc(User user);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from AuthorRequest request where request.id = :id")
    Optional<AuthorRequest> findByIdForUpdate(@Param("id") Long id);
}
