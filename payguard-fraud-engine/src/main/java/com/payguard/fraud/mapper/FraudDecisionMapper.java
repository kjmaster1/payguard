package com.payguard.fraud.mapper;

import com.payguard.fraud.domain.FraudDecisionRecord;
import com.payguard.fraud.dto.FraudDecisionResponse;
import org.mapstruct.Mapper;

// All field names match between entity and DTO, so no @Mapping annotations needed.
@Mapper(componentModel = "spring")
public interface FraudDecisionMapper {
    FraudDecisionResponse toResponse(FraudDecisionRecord record);
}
