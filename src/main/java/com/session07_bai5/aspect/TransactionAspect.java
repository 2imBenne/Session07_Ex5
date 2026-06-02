package com.session07_bai5.aspect;

import com.session07_bai5.dto.TransactionRequest;
import com.session07_bai5.exception.HighRiskException;
import com.session07_bai5.exception.InvalidAddressException;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class TransactionAspect {

    private static final Logger log = LoggerFactory.getLogger(TransactionAspect.class);

    private static final double HIGH_RISK_THRESHOLD = 10_000.0;
    private static final int MIN_ADDRESS_LENGTH = 5;

    @Around("execution(* com.session07_bai5.service.TransactionService.performTransaction(..))")
    public Object validateAndLog(ProceedingJoinPoint joinPoint) throws Throwable {
        TransactionRequest request = (TransactionRequest) joinPoint.getArgs()[0];

        log.info("[AOP] Nhận yêu cầu giao dịch: sender={}, receiver={}, amount={}",
                request.getSenderWallet(), request.getReceiverWallet(), request.getAmount());

        if (request.getAmount() < 0) {
            log.warn("[AOP] Từ chối giao dịch: số tiền âm = {}", request.getAmount());
            throw new IllegalArgumentException("Số tiền giao dịch không được là số âm: " + request.getAmount());
        }

        if (request.getReceiverWallet() == null || request.getReceiverWallet().length() < MIN_ADDRESS_LENGTH) {
            log.warn("[AOP] Từ chối giao dịch: địa chỉ ví không hợp lệ = \"{}\"", request.getReceiverWallet());
            throw new InvalidAddressException(request.getReceiverWallet());
        }

        if (request.getAmount() > HIGH_RISK_THRESHOLD) {
            log.warn("[AOP] Chặn giao dịch rủi ro cao: amount={} vượt ngưỡng {}", request.getAmount(), HIGH_RISK_THRESHOLD);
            throw new HighRiskException(request.getAmount());
        }

        Object result = joinPoint.proceed();

        log.info("[AOP] Giao dịch hoàn tất thành công: amount={}", request.getAmount());

        return result;
    }
}
