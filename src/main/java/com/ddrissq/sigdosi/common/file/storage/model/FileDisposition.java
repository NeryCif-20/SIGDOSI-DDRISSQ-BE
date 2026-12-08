package com.ddrissq.sigdosi.common.file.storage.model;

public enum FileDisposition {
    INLINE,
    ATTACHMENT;

    public String value() {
        return name().toLowerCase();
    }
}
