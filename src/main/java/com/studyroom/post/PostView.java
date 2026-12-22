package com.studyroom.post;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

public record PostView(Long id, Long version, String title, String author, String content,
                       Category category, List<String> images,
                       LocalDateTime createdAt, LocalDateTime updatedAt) {
    private static final Pattern GRAPHEME = Pattern.compile("\\X");

    public String getAvatar() {
        var initial = GRAPHEME.matcher(author);
        return initial.find() ? initial.group() : "?";
    }

    public static PostView from(Post post) {
        return new PostView(post.getId(), post.getVersion(), post.getTitle(), post.getAuthor(),
                post.getContent(), post.getCategory(), List.copyOf(post.getImages()),
                post.getCreatedAt(), post.getUpdatedAt());
    }
    public String getExcerpt() {
        String text = content.replaceAll("\\s+", " ").trim();
        var characters = GRAPHEME.matcher(text);
        int end = 0;
        for (int count = 0; count < 110; count++) {
            if (!characters.find()) {
                return text;
            }
            end = characters.end();
        }
        return end < text.length() ? text.substring(0, end) + "…" : text;
    }
}

