package com.ddrissq.sigdosi.common.file.storage.configuration;

import com.ddrissq.sigdosi.common.file.storage.repository.FileTokenRepository;
import com.ddrissq.sigdosi.common.file.storage.service.StorageServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.files.storage.type", havingValue = "local")
@Component
public class LocalStorageCleanupJob {

    private final FileTokenRepository repository;
    private final StorageServiceImpl service;

    @Scheduled(cron = "${app.files.storage.local.file-token.cleanup}")
    public void cleanupFileTokens() {
        service.deleteAllExpiredTokens();
    }

}
