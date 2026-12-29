package com.ddrissq.sigdosi.iam.permission.mapper;

import com.ddrissq.sigdosi.iam.permission.dto.PermissionResponse;
import com.ddrissq.sigdosi.iam.permission.model.Permission;
import org.mapstruct.Mapper;

@Mapper
public interface PermissionMapper {

    PermissionResponse toResponse(Permission permission);

}
