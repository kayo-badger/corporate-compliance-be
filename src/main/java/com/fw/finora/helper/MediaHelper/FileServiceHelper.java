package com.fw.finora.helper.MediaHelper;

import org.apache.commons.io.IOUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;

import java.io.IOException;


@Service
public class FileServiceHelper {
    private final ResourceLoader resourceLoader;

    @Value("${media.path}")
    private String mediaPath;

    public FileServiceHelper(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    public byte[] getImageWithMediaType(String imageName) throws IOException {
        Resource resource = resourceLoader.getResource("file:" + mediaPath + imageName);
        return IOUtils.toByteArray(resource.getInputStream());
    }

}
