package com.studyroom.post;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "posts")
public class Post {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version
    private Long version;
    @Column(nullable = false, length = 80)
    private String title;
    @Column(nullable = false, length = 20)
    private String author;
    @Column(nullable = false, length = 5000)
    private String content;
    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Category category;
    @Column(nullable = false)
    private String passwordHash;
    @ElementCollection
    @CollectionTable(name = "post_images", joinColumns = @JoinColumn(name = "post_id"))
    @OrderColumn(name = "image_position")
    @Column(name = "filename", nullable = false)
    private List<String> images = new ArrayList<>();
    @Column(nullable = false)
    private LocalDateTime createdAt;
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    protected Post() {}

    public Post(String title, String author, String content, Category category, String passwordHash) {
        this.title = title;
        this.author = author;
        this.content = content;
        this.category = category;
        this.passwordHash = passwordHash;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = this.createdAt;
    }

    public void revise(PostForm form) {
        title = form.getTitle().trim();
        content = form.getContent().trim();
        category = form.getCategory();
        updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getVersion() { return version; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public String getContent() { return content; }
    public Category getCategory() { return category; }
    public String getPasswordHash() { return passwordHash; }
    public List<String> getImages() { return images; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}

