package com.studyroom.post;

import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PostService {
    private final PostRepository repository;
    private final ImageStorage storage;
    private final BCryptPasswordEncoder passwords = new BCryptPasswordEncoder();

    public PostService(PostRepository repository, ImageStorage storage) {
        this.repository = repository;
        this.storage = storage;
    }

    @Transactional(readOnly = true)
    public Page<PostView> search(Category category, String keyword, int page) {
        String escaped = keyword.toLowerCase(Locale.ROOT).replace("\\", "\\\\")
                .replace("%", "\\%").replace("_", "\\_");
        Specification<Post> filter = (root, query, builder) -> {
            var text = builder.or(
                    builder.like(builder.lower(root.get("title")), "%" + escaped + "%", '\\'),
                    builder.like(builder.lower(root.get("content")), "%" + escaped + "%", '\\'));
            return category == null ? text : builder.and(text, builder.equal(root.get("category"), category));
        };
        long total = repository.count(filter);
        long lastPage = Math.max(0, (total - 1) / 9);
        int safePage = (int) Math.min(Math.max(0, page), lastPage);
        return repository.findAll(filter,
                PageRequest.of(safePage, 9, Sort.by(Sort.Direction.DESC, "createdAt", "id")))
                .map(PostView::from);
    }

    @Transactional(readOnly = true)
    public PostView detail(long id) { return PostView.from(find(id)); }

    @Transactional
    public long create(PostForm form) {
        Post post = new Post(form.getTitle().trim(), form.getAuthor().trim(),
                form.getContent().trim(), form.getCategory(), hash(form.getPassword()));
        attach(post, form.getImages());
        return repository.saveAndFlush(post).getId();
    }

    @Transactional
    public void update(long id, PostForm form) {
        Post post = find(id);
        authorize(post, form.getPassword(), form.getVersion());
        Set<String> removed = new HashSet<>(form.getRemoveImages());
        if (!post.getImages().containsAll(removed)) {
            throw new PostProblem("선택한 사진 정보가 바뀌었어요. 페이지를 다시 열어 주세요.");
        }
        post.getImages().removeAll(removed);
        attach(post, form.getImages());
        post.revise(form);
        repository.flush();
        afterCommit(() -> removed.forEach(storage::delete));
    }

    @Transactional
    public void delete(long id, String password, Long version) {
        Post post = find(id);
        authorize(post, password, version);
        List<String> images = List.copyOf(post.getImages());
        repository.delete(post);
        repository.flush();
        afterCommit(() -> images.forEach(storage::delete));
    }

    private Post find(long id) {
        return repository.findById(id).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "글을 찾을 수 없어요."));
    }

    private String hash(String password) {
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new PostProblem("비밀번호는 UTF-8 기준 72바이트 이하로 입력해 주세요.");
        }
        return passwords.encode(password);
    }

    private void authorize(Post post, String password, Long version) {
        if (password == null || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                || !passwords.matches(password, post.getPasswordHash())) {
            throw new PostProblem("글 비밀번호가 맞지 않아요.");
        }
        if (!Objects.equals(post.getVersion(), version)) {
            throw new PostProblem("다른 창에서 글이 변경됐어요. 새로고침 후 다시 시도해 주세요.");
        }
    }

    private void attach(Post post, List<MultipartFile> images) {
        List<MultipartFile> selected = images.stream().filter(file -> !file.isEmpty()).toList();
        if (post.getImages().size() + selected.size() > 4) {
            throw new PostProblem("사진은 한 글에 최대 4장까지 올릴 수 있어요.");
        }
        for (MultipartFile file : selected) {
            String filename = storage.save(file);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) { storage.delete(filename); }
                }
            });
            post.getImages().add(filename);
        }
    }

    private void afterCommit(Runnable operation) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() { operation.run(); }
        });
    }
}

