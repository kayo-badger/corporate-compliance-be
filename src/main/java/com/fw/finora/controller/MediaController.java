package com.fw.finora.controller;

import com.fw.finora.helper.MediaHelper.FileServiceHelper;
import com.fw.finora.helper.constant.PathConstant;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Objects;

@RestController
@RequiredArgsConstructor
@RequestMapping(PathConstant.V1_BASE_PATH + PathConstant.CORE_APP)
public class MediaController {
    private final FileServiceHelper fileServiceHelper;

    // todo : add the permission
    @GetMapping(value = PathConstant.IMAGE_URL, produces = {MediaType.IMAGE_JPEG_VALUE, MediaType.IMAGE_GIF_VALUE, MediaType.IMAGE_PNG_VALUE})
    public ResponseEntity<byte[]> getImage(@PathVariable(name = "imageName") String imageName) throws IOException {
        var imageBytes = fileServiceHelper.getImageWithMediaType(imageName);
        String fileExtension = determineFileExtension(imageName);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(getMediaType(fileExtension));
        return new ResponseEntity<>(imageBytes, headers, HttpStatus.OK);
    }

    private MediaType getMediaType(String fileExtension) {
        if (Objects.equals(fileExtension, "png")) return MediaType.IMAGE_PNG;
        if (Objects.equals(fileExtension, "pdf")) return MediaType.APPLICATION_PDF;
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    private String determineFileExtension(String fileName) {
        int lastDotIndex = fileName.lastIndexOf(".");
        if (lastDotIndex == -1) {
            return "txt";
        }
        return fileName.substring(lastDotIndex + 1).toLowerCase();
    }
}
