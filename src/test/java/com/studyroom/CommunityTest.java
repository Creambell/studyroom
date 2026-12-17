package com.studyroom;

import com.studyroom.post.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CommunityTest {
    static final Path ROOT;
    static {
        try { ROOT = Files.createTempDirectory("studyroom-test-"); }
        catch (Exception exception) { throw new ExceptionInInitializerError(exception); }
    }

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:h2:mem:community;DB_CLOSE_DELAY=-1");
        registry.add("app.upload-directory", () -> ROOT.toString());
    }

    @Autowired MockMvc mvc;
    @Autowired PostRepository repository;
    @Autowired PostService service;

    @BeforeEach
    void clean() throws Exception {
        repository.deleteAll();
        try (var files = Files.list(ROOT)) {
            for (Path file : files.toList()) { Files.delete(file); }
        }
    }

    MockMultipartFile photo() throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return new MockMultipartFile("images", "photo.png", "image/png", bytes.toByteArray());
    }

    long create(String title) throws Exception {
        String redirect = mvc.perform(multipart("/posts").file(photo())
                .param("title", title).param("content", "함께 공부해요\n<script>alert(1)</script>")
                .param("author", "스터디원").param("category", "STUDY").param("password", "pass1234"))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        return Long.parseLong(redirect.substring(redirect.lastIndexOf('/') + 1));
    }

    @Test
    void renderCreateSearchDetailAndPhoto() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk()).andExpect(view().name("posts/list"));
        mvc.perform(get("/posts/new")).andExpect(status().isOk()).andExpect(view().name("posts/form"));
        long id = create("Spring 스터디");
        var post = service.detail(id);
        assertThat(repository.findById(id).orElseThrow().getPasswordHash()).doesNotContain("pass1234");
        mvc.perform(get("/").param("q", "Spring").param("category", "STUDY"))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Spring 스터디")));
        mvc.perform(get("/posts/" + id)).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("&lt;script&gt;")));
        mvc.perform(get("/media/" + post.images().get(0))).andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
        mvc.perform(get("/").param("q", "%")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("찾는 이야기가 아직 없어요")));
    }

    @Test
    void nicknameAvatarKeepsCompoundEmojiOnListAndDetail() throws Exception {
        var post = repository.save(new Post("스터디 글", "👩‍💻스터디원", "내용",
                Category.STUDY, "unused-test-hash"));
        String avatar = "aria-hidden=\"true\">👩‍💻</span>";
        for (String path : java.util.List.of("/", "/posts/" + post.getId())) {
            mvc.perform(get(path)).andExpect(status().isOk())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString(avatar)));
        }
    }

    @Test
    void wrongPasswordAndStaleVersionDoNotChangePost() throws Exception {
        long id = create("수정 전");
        var before = service.detail(id);
        mvc.perform(post("/posts/" + id + "/edit")
                .param("title", "수정 후").param("author", "스터디원").param("content", "내용")
                .param("category", "FREE").param("password", "wrong123").param("version", before.version().toString()))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("비밀번호가 맞지")));
        assertThat(service.detail(id).title()).isEqualTo("수정 전");
        mvc.perform(post("/posts/" + id + "/edit")
                .param("title", "수정 후").param("author", "다른 이름").param("content", "내용")
                .param("category", "FREE").param("password", "pass1234").param("version", before.version().toString()))
                .andExpect(status().is3xxRedirection());
        var revised = service.detail(id);
        assertThat(revised.author()).isEqualTo("스터디원");
        assertThat(revised.title()).isEqualTo("수정 후");
        assertThat(revised.createdAt()).isEqualTo(before.createdAt());
        mvc.perform(post("/posts/" + id + "/delete").param("password", "pass1234")
                .param("version", before.version().toString())).andExpect(redirectedUrl("/posts/" + id));
        assertThat(repository.existsById(id)).isTrue();
    }

    @Test
    void imageReplacementAndDeletionCleanFiles() throws Exception {
        long id = create("사진 글");
        var before = service.detail(id);
        mvc.perform(multipart("/posts/" + id + "/edit").file(photo())
                .param("title", "사진 교체").param("author", "스터디원").param("content", "내용")
                .param("category", "STUDY").param("password", "pass1234").param("version", before.version().toString())
                .param("removeImages", before.images().get(0))).andExpect(status().is3xxRedirection());
        assertThat(ROOT.resolve(before.images().get(0))).doesNotExist();
        var revised = service.detail(id);
        assertThat(revised.images()).hasSize(1);
        assertThat(ROOT.resolve(revised.images().get(0))).exists();
        mvc.perform(post("/posts/" + id + "/delete").param("password", "pass1234")
                .param("version", revised.version().toString())).andExpect(redirectedUrl("/"));
        assertThat(repository.existsById(id)).isFalse();
        assertThat(ROOT.resolve(revised.images().get(0))).doesNotExist();
    }

    @Test
    void invalidImageRollsBackAlreadySavedImages() throws Exception {
        mvc.perform(multipart("/posts").file(photo())
                .file(new MockMultipartFile("images", "bad.png", "image/png", "not an image".getBytes()))
                .param("title", "실패").param("content", "내용").param("author", "작성자")
                .param("category", "FREE").param("password", "pass1234"))
                .andExpect(status().isOk()).andExpect(view().name("posts/form"));
        assertThat(repository.count()).isZero();
        try (var files = Files.list(ROOT)) { assertThat(files.count()).isZero(); }
    }

    @Test
    void extremePageRequestsKeepSearchAndCategory() throws Exception {
        String keyword = "검색 & 100%";
        var posts = java.util.stream.IntStream.range(0, 10)
                .mapToObj(index -> new Post(keyword + " " + index, "작성자", "내용",
                        Category.STUDY, "unused-test-hash")).toList();
        repository.saveAll(posts);
        String encoded = java.net.URLEncoder.encode(keyword, java.nio.charset.StandardCharsets.UTF_8);
        mvc.perform(get("/").param("page", Integer.toString(Integer.MAX_VALUE))
                .param("q", keyword).param("category", "STUDY"))
                .andExpect(redirectedUrl("/?page=1&q=" + encoded + "&category=STUDY"));
        mvc.perform(get("/").param("page", "-1"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("posts", org.hamcrest.Matchers.hasProperty("number", org.hamcrest.Matchers.is(0))));
        mvc.perform(get("/").param("page", Integer.toString(Integer.MAX_VALUE)).param("category", "FREE"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("posts", org.hamcrest.Matchers.hasProperty("number", org.hamcrest.Matchers.is(0))));
        mvc.perform(get("/").param("page", "1").param("q", keyword).param("category", "STUDY"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("posts", org.hamcrest.Matchers.hasProperty("number", org.hamcrest.Matchers.is(1))));
    }

    @Test
    void keepImageRemovalSelectionWhenPasswordIsWrong() throws Exception {
        long id = create("사진을 지울 글");
        var before = service.detail(id);
        String filename = before.images().get(0);
        String html = mvc.perform(post("/posts/" + id + "/edit")
                .param("title", "다시 입력한 제목").param("author", "스터디원").param("content", "내용")
                .param("category", "STUDY").param("password", "wrong1234")
                .param("version", before.version().toString()).param("removeImages", filename))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String checkedImage = "(?s)<input(?=[^>]*name=\"removeImages\")"
                + "(?=[^>]*value=\"" + java.util.regex.Pattern.quote(filename) + "\")"
                + "(?=[^>]*checked=\"checked\")[^>]*>";
        assertThat(java.util.regex.Pattern.compile(checkedImage).matcher(html).find()).isTrue();
        assertThat(service.detail(id).images()).containsExactly(filename);
        assertThat(ROOT.resolve(filename)).exists();
        assertThat(html).doesNotContain("value=\"wrong1234\"");
    }

    @Test
    void validationAndPhotoLimitAreEnforced() throws Exception {
        mvc.perform(post("/posts").param("title", "").param("content", "내용")
                .param("author", "작성자").param("password", "pass1234").param("category", "FREE"))
                .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("form", "title"));
        mvc.perform(multipart("/posts").file(photo()).file(photo()).file(photo()).file(photo()).file(photo())
                .param("title", "사진 다섯 장").param("content", "내용").param("author", "작성자")
                .param("category", "FREE").param("password", "pass1234"))
                .andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("최대 4장")));
        assertThat(repository.count()).isZero();
        mvc.perform(get("/posts/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/media/not-a-valid-file.png")).andExpect(status().isNotFound());
    }
}

