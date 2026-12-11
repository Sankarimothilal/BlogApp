package com.blogsphere.service;

import com.blogsphere.repository.PostViewDedupRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class PostViewDedupCleanupService {

    @Autowired
    private PostViewDedupRepository postViewDedupRepository;

    @Value("${blogsphere.views.dedup-period:PT24H}")
    private Duration viewDedupPeriod;

    @Scheduled(fixedDelay = 21_600_000L)
    @Transactional
    public void deleteExpiredViewKeys() {
        postViewDedupRepository.deleteByViewedAtBefore(LocalDateTime.now().minus(viewDedupPeriod));
    }
}
