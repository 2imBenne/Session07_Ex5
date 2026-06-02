package com.session07_bai5.service;

import com.session07_bai5.dto.TransactionRequest;
import com.session07_bai5.dto.TransactionResponse;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TransactionService {

    public TransactionResponse performTransaction(TransactionRequest request) {
        String transactionId = UUID.randomUUID().toString();
        return new TransactionResponse(
                "SUCCESS",
                transactionId,
                request.getSenderWallet(),
                request.getReceiverWallet(),
                request.getAmount(),
                "Giao dịch được thực hiện thành công."
        );
    }
}
