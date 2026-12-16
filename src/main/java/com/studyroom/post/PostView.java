package com.studyroom.post;

import java.time.LocalDateTime;
import java.util.List;

public record PostView(Long id, Long version, String title, String author, String content,
                       Category category, List<String> images,
                       LocalDateTime createdAt, LocalDateTime updatedAt) {
    public static PostView from(Post post) {
        return new PostView(post.getId(), post.getVersion(), post.getTitle(), post.getAuthor(),
                post.getContent(), post.getCategory(), List.copyOf(post.getImages()),
                post.getCreatedAt(), post.getUpdatedAt());
    }
    public String getExcerpt() {
        String text = content.replaceAll("\\s+", " ").trim();
        return text.codePointCount(0, text.length()) > 110
                ? text.substring(0, text.offsetByCodePoints(0, 110)) + "…" : text;
    }
}

