package com.blogsphere.dto.response;

import java.time.LocalDateTime;

public record ReaderHistoryItemDTO(PostSummaryDTO article, LocalDateTime viewedAt) {}
