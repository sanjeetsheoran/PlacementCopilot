package com.placementcopilot.common.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "app.storage")
public class FileStorageProperties {

    private String root = "./data/resumes";
    private long maxResumeBytes = 5L * 1024L * 1024L;

    public String getRoot() {
        return root;
    }

    public void setRoot(String root) {
        this.root = root;
    }

    public long getMaxResumeBytes() {
        return maxResumeBytes;
    }

    public void setMaxResumeBytes(long maxResumeBytes) {
        this.maxResumeBytes = maxResumeBytes;
    }
}
