package com.studyroom.post;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.*;
import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Component
public class ImageStorage {
    private static final Logger log = LoggerFactory.getLogger(ImageStorage.class);
    private final Path directory;

    public ImageStorage(@Value("${app.upload-directory}") String directory) throws IOException {
        this.directory = Path.of(directory).toAbsolutePath().normalize();
        Files.createDirectories(this.directory);
    }

    public String save(MultipartFile file) {
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new PostProblem("사진은 한 장당 5MB까지 올릴 수 있어요.");
        }
        Path target = null;
        try (InputStream input = file.getInputStream();
             ImageInputStream stream = ImageIO.createImageInputStream(input)) {
            if (stream == null) { throw new PostProblem("사진 파일을 확인해 주세요."); }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) { throw new PostProblem("JPG 또는 PNG 사진만 올려 주세요."); }
            ImageReader reader = readers.next();
            BufferedImage image;
            String format;
            try {
                reader.setInput(stream);
                format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!Set.of("jpeg", "jpg", "png").contains(format)) {
                    throw new PostProblem("JPG 또는 PNG 사진만 올려 주세요.");
                }
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 24_000_000) {
                    throw new PostProblem("사진 해상도가 너무 커요. 2,400만 화소 이하로 줄여 주세요.");
                }
                image = reader.read(0);
            } finally {
                reader.dispose();
            }
            String extension = format.equals("png") ? "png" : "jpg";
            String filename = UUID.randomUUID() + "." + extension;
            target = directory.resolve(filename);
            // 이미지를 다시 인코딩해 원래 파일명과 메타데이터를 저장하지 않습니다.
            if (!ImageIO.write(image, extension, target.toFile())) {
                throw new IOException("Image encoder unavailable");
            }
            return filename;
        } catch (IOException | IllegalArgumentException exception) {
            if (target != null) { delete(target.getFileName().toString()); }
            throw new PostProblem("사진을 저장하지 못했어요. JPG 또는 PNG 파일을 확인해 주세요.");
        }
    }

    public Resource load(String filename) {
        if (!filename.matches("[0-9a-f-]{36}\\.(png|jpg)")) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND);
        }
        Resource resource = new FileSystemResource(directory.resolve(filename));
        if (!resource.exists()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND);
        }
        return resource;
    }

    public void delete(String filename) {
        if (!filename.matches("[0-9a-f-]{36}\\.(png|jpg)")) { return; }
        try {
            Files.deleteIfExists(directory.resolve(filename));
        } catch (IOException exception) {
            log.warn("Could not remove unused image {}", filename, exception);
        }
    }
}

