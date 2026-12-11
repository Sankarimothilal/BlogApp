package com.blogsphere.repository;

import com.blogsphere.entity.Post;
import com.blogsphere.entity.Role;
import com.blogsphere.entity.User;
import com.blogsphere.entity.PostViewDedup;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:viewdedup;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
        "spring.sql.init.mode=never"
})
class PostViewDedupRepositoryTest {

    @Autowired
    private PostViewDedupRepository postViewDedupRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private org.springframework.transaction.PlatformTransactionManager transactionManager;

    private Long postId;

    @BeforeEach
    void createPostWithExistingViews() {
        User author = userRepository.save(new User("Author", UUID.randomUUID() + "@example.test", "hash", Role.ROLE_AUTHOR));
        Post post = new Post();
        post.setAuthor(author);
        post.setTitle("Historical views");
        post.setSlug("historical-views-" + UUID.randomUUID());
        post.setContentHtml("<p>Content</p>");
        post.setStatus("PUBLISHED");
        post.setViewCount(17L);
        postId = postRepository.saveAndFlush(post).getId();
    }

    @Test
    void suppressesRepeatViewsUntilTheRollingPeriodExpiresAndPreservesExistingCount() {
        LocalDateTime firstView = LocalDateTime.now();
        assertTrue(recordView("viewer-hash", firstView));
        assertTrue(!recordView("viewer-hash", firstView.plusMinutes(2)));
        assertEquals(18L, postRepository.findById(postId).orElseThrow().getViewCount());

        assertTrue(recordView("viewer-hash", firstView.plusHours(25)));
        assertEquals(19L, postRepository.findById(postId).orElseThrow().getViewCount());
    }

    @Test
    void countsDifferentViewersIndependently() {
        LocalDateTime now = LocalDateTime.now();
        assertTrue(recordView("viewer-one", now));
        assertTrue(recordView("viewer-two", now));
        assertEquals(19L, postRepository.findById(postId).orElseThrow().getViewCount());
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentRequestsFromOneViewerCreateOnlyOneDedupRecord() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        int workerCount = 12;
        CountDownLatch ready = new CountDownLatch(workerCount);
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(workerCount);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (int i = 0; i < workerCount; i++) {
                results.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return recordView("concurrent-viewer", now);
                }));
            }
            ready.await();
            start.countDown();
            long acceptedViews = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) acceptedViews++;
            }
            assertEquals(1, acceptedViews);
            assertEquals(18L, postRepository.findById(postId).orElseThrow().getViewCount());
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean recordView(String viewerKey, LocalDateTime now) {
        return new TransactionTemplate(transactionManager).execute(status -> {
            Post lockedPost = postRepository.lockByIdForViewCounting(postId).orElseThrow();
            LocalDateTime cutoff = now.minusHours(24);
            var previous = postViewDedupRepository.findByPost_IdAndViewerKey(postId, viewerKey);
            if (previous.isPresent() && previous.get().getViewedAt().isAfter(cutoff)) return false;
            PostViewDedup record = previous.orElseGet(() -> new PostViewDedup(lockedPost, viewerKey, now));
            record.setViewedAt(now);
            postViewDedupRepository.save(record);
            postRepository.incrementViewCount(postId);
            return true;
        });
    }
}
