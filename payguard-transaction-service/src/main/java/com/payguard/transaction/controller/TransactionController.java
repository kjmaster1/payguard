package com.payguard.transaction.controller;

import com.payguard.transaction.dto.CreateTransactionRequest;
import com.payguard.transaction.dto.TransactionResponse;
import com.payguard.transaction.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Transactions", description = "Payment transaction submission and retrieval")
public class TransactionController {

    private final TransactionService transactionService;

    // @Valid activates Bean Validation on the request body.
    // If any @NotNull / @Positive / @Size constraint fails, Spring throws
    // MethodArgumentNotValidException BEFORE this method body runs.
    // GlobalExceptionHandler catches that and returns a 400 with field details.
    @PostMapping("/transactions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Submit a new payment transaction for fraud analysis")
    public TransactionResponse createTransaction(@Valid @RequestBody CreateTransactionRequest request) {
        return transactionService.createTransaction(request);
    }

    @GetMapping("/transactions/{id}")
    @Operation(summary = "Get a transaction by ID including its current fraud status")
    public TransactionResponse getTransaction(@PathVariable UUID id) {
        return transactionService.getTransaction(id);
    }

    // @PageableDefault sets sensible defaults when the caller provides no paging params.
    // The caller can override with: ?page=0&size=10&sort=createdAt,desc
    @GetMapping("/accounts/{accountId}/transactions")
    @Operation(summary = "Get paginated transaction history for an account")
    public Page<TransactionResponse> getAccountTransactions(
            @PathVariable UUID accountId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return transactionService.getTransactionsBySender(accountId, pageable);
    }
}
