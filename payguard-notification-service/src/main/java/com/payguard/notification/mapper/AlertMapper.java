package com.payguard.notification.mapper;

import com.payguard.notification.domain.Alert;
import com.payguard.notification.dto.AlertResponse;
import org.mapstruct.Mapper;

// All field names match between Alert entity and AlertResponse record.
@Mapper(componentModel = "spring")
public interface AlertMapper {
    AlertResponse toResponse(Alert alert);
}
