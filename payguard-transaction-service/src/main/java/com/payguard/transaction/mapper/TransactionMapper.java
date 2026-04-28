package com.payguard.transaction.mapper;

import com.payguard.transaction.domain.Transaction;
import com.payguard.transaction.dto.TransactionResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

// componentModel = "spring": MapStruct generates a Spring @Component so
// it can be injected with @Autowired / constructor injection like any other bean.
// Without this, MapStruct generates a plain class with no Spring awareness.
@Mapper(componentModel = "spring")
public interface TransactionMapper {

    // MapStruct navigates the object graph automatically.
    // "sender.id" means: call getSender(), then getId() on the result.
    // This works even though sender is LAZY — MapStruct generates the getter call
    // directly, so it triggers the lazy load only when this method is called
    // (which is always inside an open Hibernate session in a @Transactional method).
    @Mapping(source = "sender.id", target = "senderId")
    TransactionResponse toResponse(Transaction transaction);
}
