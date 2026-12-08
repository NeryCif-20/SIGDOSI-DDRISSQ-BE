package com.ddrissq.sigdosi.common.file.configuration;

import com.ddrissq.sigdosi.common.file.storage.repository.FileTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.files.storage.type", havingValue = "local")
@Component
public class FileCleanupJob {

    private final FileTokenRepository repository;

    @Scheduled(cron = "${app.files.storage.local.file-token.cleanup}")
    public void cleanupFileTokens() {
        repository.deleteAllExpiredTokens();
    }

}
