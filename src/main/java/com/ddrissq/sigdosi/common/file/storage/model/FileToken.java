package com.ddrissq.sigdosi.common.file.storage.model;

import com.ddrissq.sigdosi.common.persistence.model.BaseEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.*;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder
public class FileToken extends BaseEntity {

    private String tokenHash;
    private String path;
    @Enumerated(value = EnumType.STRING)
    private FileDisposition disposition;
    private Instant expiresAt;

}
