package com.studyroom.post;

import jakarta.validation.constraints.*;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public class PostForm {
    @NotBlank(message = "제목을 입력해 주세요.")
    @Size(max = 80, message = "제목은 80자까지 쓸 수 있어요.")
    private String title = "";
    @NotBlank(message = "닉네임을 입력해 주세요.")
    @Size(max = 20, message = "닉네임은 20자까지 쓸 수 있어요.")
    private String author = "";
    @NotBlank(message = "내용을 입력해 주세요.")
    @Size(max = 5000, message = "내용은 5,000자까지 쓸 수 있어요.")
    private String content = "";
    @NotNull(message = "게시판을 선택해 주세요.")
    private Category category = Category.FREE;
    @NotBlank(message = "글 비밀번호를 입력해 주세요.")
    @Size(min = 4, max = 60, message = "비밀번호는 4~60자로 입력해 주세요.")
    private String password = "";
    private Long version;
    private List<MultipartFile> images = new ArrayList<>();
    private List<String> removeImages = new ArrayList<>();

    public static PostForm from(PostView post) {
        PostForm form = new PostForm();
        form.title = post.title();
        form.author = post.author();
        form.content = post.content();
        form.category = post.category();
        form.version = post.version();
        return form;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public List<MultipartFile> getImages() { return images; }
    public void setImages(List<MultipartFile> images) { this.images = images; }
    public List<String> getRemoveImages() { return removeImages; }
    public void setRemoveImages(List<String> removeImages) { this.removeImages = removeImages; }
}

