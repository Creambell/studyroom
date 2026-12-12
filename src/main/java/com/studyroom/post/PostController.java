package com.studyroom.post;

import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PostController {
    private final PostService service;
    private final ImageStorage storage;

    public PostController(PostService service, ImageStorage storage) {
        this.service = service;
        this.storage = storage;
    }

    @ModelAttribute("categories")
    Category[] categories() { return Category.values(); }

    @GetMapping("/")
    String list(@RequestParam(required = false) Category category,
                @RequestParam(defaultValue = "") String q,
                @RequestParam(defaultValue = "0") int page, Model model) {
        q = q.trim();
        if (q.length() > 100) { q = q.substring(0, 100); }
        Page<PostView> posts = service.search(category, q, page);
        if (posts.getTotalPages() > 0 && page >= posts.getTotalPages()) {
            return "redirect:/?page=" + (posts.getTotalPages() - 1)
                    + "&q=" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8)
                    + (category == null ? "" : "&category=" + category.name());
        }
        model.addAttribute("posts", posts);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("q", q);
        return "posts/list";
    }

    @GetMapping("/posts/new")
    String newPost(@RequestParam(defaultValue = "FREE") Category category, Model model) {
        PostForm form = new PostForm();
        form.setCategory(category);
        model.addAttribute("form", form);
        model.addAttribute("editing", false);
        return "posts/form";
    }

    @PostMapping("/posts")
    String create(@Valid @ModelAttribute("form") PostForm form, BindingResult errors,
                  Model model, RedirectAttributes redirect) {
        if (errors.hasErrors()) {
            form.setPassword("");
            model.addAttribute("editing", false);
            return "posts/form";
        }
        try {
            long id = service.create(form);
            redirect.addFlashAttribute("notice", "새 이야기가 등록됐어요.");
            return "redirect:/posts/" + id;
        } catch (PostProblem exception) {
            errors.reject("post", exception.getMessage());
            form.setPassword("");
            model.addAttribute("editing", false);
            return "posts/form";
        }
    }

    @GetMapping("/posts/{id}")
    String detail(@PathVariable long id, Model model) {
        model.addAttribute("post", service.detail(id));
        return "posts/detail";
    }

    @GetMapping("/posts/{id}/edit")
    String edit(@PathVariable long id, Model model) {
        PostView post = service.detail(id);
        model.addAttribute("post", post);
        model.addAttribute("form", PostForm.from(post));
        model.addAttribute("editing", true);
        return "posts/form";
    }

    @PostMapping("/posts/{id}/edit")
    String update(@PathVariable long id, @Valid @ModelAttribute("form") PostForm form,
                  BindingResult errors, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                service.update(id, form);
                redirect.addFlashAttribute("notice", "글을 수정했어요.");
                return "redirect:/posts/" + id;
            } catch (PostProblem exception) {
                errors.reject("post", exception.getMessage());
            } catch (OptimisticLockingFailureException exception) {
                errors.reject("post", "글이 변경됐어요. 페이지를 다시 열고 수정해 주세요.");
            }
        }
        form.setPassword("");
        model.addAttribute("post", service.detail(id));
        model.addAttribute("editing", true);
        return "posts/form";
    }

    @PostMapping("/posts/{id}/delete")
    String delete(@PathVariable long id, @RequestParam String password, @RequestParam Long version,
                  RedirectAttributes redirect) {
        try {
            service.delete(id, password, version);
            redirect.addFlashAttribute("notice", "글을 삭제했어요.");
            return "redirect:/";
        } catch (PostProblem exception) {
            redirect.addFlashAttribute("problem", exception.getMessage());
        } catch (OptimisticLockingFailureException exception) {
            redirect.addFlashAttribute("problem", "글이 변경됐어요. 새로고침 후 다시 시도해 주세요.");
        }
        return "redirect:/posts/" + id;
    }

    @GetMapping("/media/{filename}")
    ResponseEntity<Resource> image(@PathVariable String filename) {
        return ResponseEntity.ok()
                .contentType(filename.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                .header("X-Content-Type-Options", "nosniff")
                .body(storage.load(filename));
    }

    @GetMapping("/health")
    @ResponseBody
    String health() { return "ok"; }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    String uploadTooLarge(RedirectAttributes redirect) {
        redirect.addFlashAttribute("problem", "사진은 한 장당 5MB, 한 글에 최대 4장까지 올려 주세요.");
        return "redirect:/";
    }
}

