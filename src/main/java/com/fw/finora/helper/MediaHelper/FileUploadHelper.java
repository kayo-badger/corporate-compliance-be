package com.fw.finora.helper.MediaHelper;


import com.fw.finora.exception.CustomApiException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.FileCopyUtils;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Objects;
import java.util.UUID;

@Slf4j
@Component
public class FileUploadHelper {
    String imageUploadPath = "static/image/";
    @Value("${media.file.path}")
    private String mediaFilePath;
    @Value("${media.path}")
    private String mediaPath;


    public String uploadFile(BufferedImage img) throws IOException {

        var name = imageUploadPath + UUID.randomUUID() + ".png";
        File outputFile = new File(name);
        outputFile.getParentFile().mkdirs();
        ImageIO.write(img, "png", outputFile);
        return "/api/v1/core-app/" + name;
    }


    public String uploadPhoto(MultipartFile file) {
        String fileExtension = getFileExtension(Objects.requireNonNull(file.getOriginalFilename()));
        String fileName = UUID.randomUUID() + "." + fileExtension;
        File destinationFile = new File(mediaPath, fileName);
        FileOutputStream fileOutputStream = null;
        try {
            fileOutputStream = new FileOutputStream(destinationFile);
        } catch (FileNotFoundException e) {
            throw new CustomApiException(e.getMessage());
        }
        try {
            FileCopyUtils.copy(file.getInputStream(), fileOutputStream);
        } catch (IOException e) {
            throw new CustomApiException(e.getMessage());
        }
        return "/api/v1/core-app" + "/static/image/" + fileName;
    }

    public void deleteFile(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            log.warn("No file path provided, skipping delete");
            return;
        }

        File fileToDelete = new File(filePath);
        if (!fileToDelete.exists()) {
            log.warn("File not found, nothing to delete: {}", filePath);
            return;
        }

        try {
            if (Files.deleteIfExists(fileToDelete.toPath())) {
                log.info("File deleted: {}", filePath);
            } else {
                log.warn("File was not deleted (already removed?): {}", filePath);
            }
        } catch (IOException e) {
            log.error("I/O error while deleting file: {}", filePath, e);
        } catch (SecurityException e) {
            log.error("Security exception while deleting file: {}", filePath, e);
        }
    }

    public void deletePhoto(String photoUrl) {
        if (photoUrl == null || photoUrl.isBlank()) {
            return;
        }
        String fileName = photoUrl.substring(photoUrl.lastIndexOf('/') + 1);
        if (!fileName.isEmpty()) {
            deleteFile(new File(mediaPath, fileName).getAbsolutePath());
        }
    }


    private String getFileExtension(String filename) {
        int dotIndex = filename.lastIndexOf(".");
        return (dotIndex == -1) ? "" : filename.substring(dotIndex + 1);
    }
}
