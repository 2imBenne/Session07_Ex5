# Thiết Kế Luồng - Cỗ Máy Giám Sát Giao Dịch Tập Trung

## 1. Sơ Đồ Phân Lớp Xử Lý

```
┌─────────────────────────────────────────────────────────────────────────┐
│                        CLIENT (HTTP Request)                            │
│         POST /api/transactions  { senderWallet, receiverWallet, amount} │
└────────────────────────────────┬────────────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                    TẦNG CONTROLLER                                      │
│                  TransactionController                                  │
│                                                                         │
│  - Nhận HTTP request, map JSON body vào TransactionRequest              │
│  - Gọi transactionService.performTransaction(request)                   │
│  - Trả về ResponseEntity<TransactionResponse> HTTP 200                  │
└────────────────────────────────┬────────────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                       TẦNG AOP (Aspect)                                 │
│                      TransactionAspect                                  │
│                     @Around Interceptor                                 │
│                                                                         │
│  Bước 1: Ghi log nhận yêu cầu (sender, receiver, amount)               │
│  Bước 2: Kiểm tra amount < 0  ──► ném IllegalArgumentException          │
│  Bước 3: Kiểm tra receiverWallet.length < 5 ──► ném InvalidAddressEx   │
│  Bước 4: Kiểm tra amount > 10.000 ──► ném HighRiskException            │
│  Bước 5: joinPoint.proceed() ──► cho phép vào Service                  │
│  Bước 6: Ghi log hoàn tất thành công                                   │
└────────────────────────────────┬────────────────────────────────────────┘
                                 │  (chỉ đến đây nếu vượt qua tất cả)
                                 ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                      TẦNG SERVICE                                       │
│                     TransactionService                                  │
│                                                                         │
│  - Tạo UUID transactionId mới                                           │
│  - Đóng gói dữ liệu thành TransactionResponse                          │
│  - Trả về kết quả (KHÔNG chứa bất kỳ validation hay log nào)           │
└─────────────────────────────────────────────────────────────────────────┘

             ║  Khi có ngoại lệ ném ra từ bất kỳ tầng nào
             ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                  GLOBAL EXCEPTION HANDLER                               │
│                   GlobalExceptionHandler                                │
│                    @RestControllerAdvice                                │
│                                                                         │
│  HighRiskException       ──► 400 { error: "HIGH_RISK_TRANSACTION" }    │
│  InvalidAddressException ──► 400 { error: "INVALID_WALLET_ADDRESS" }   │
│  IllegalArgumentException ─► 400 { error: "INVALID_TRANSACTION_DATA" } │
│  Exception (fallback)    ──► 400 { error: "INTERNAL_ERROR" }           │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 2. Trách Nhiệm Từng Tầng

### Tầng Controller (`TransactionController`)
| Nhiệm vụ | Chi tiết |
|---|---|
| Nhận HTTP request | Ánh xạ `@RequestBody` vào `TransactionRequest` |
| Điều phối | Gọi `TransactionService.performTransaction()` |
| Trả kết quả | Wrap kết quả vào `ResponseEntity<TransactionResponse>` HTTP 200 |
| **Không được làm** | Validation, logging, kiểm tra nghiệp vụ |

### Tầng AOP (`TransactionAspect`)
| Nhiệm vụ | Chi tiết |
|---|---|
| Logging đầu vào | Ghi log thông tin giao dịch trước khi xử lý |
| Kiểm tra tiền âm | `amount < 0` → ném `IllegalArgumentException` |
| Kiểm tra địa chỉ ví | `receiverWallet.length() < 5` → ném `InvalidAddressException` |
| Chặn giao dịch lớn | `amount > 10,000` → ném `HighRiskException` |
| Logging đầu ra | Ghi log kết quả sau khi Service hoàn tất |
| **Không được làm** | Logic nghiệp vụ cốt lõi, cập nhật dữ liệu |

### Tầng Service (`TransactionService`)
| Nhiệm vụ | Chi tiết |
|---|---|
| Logic cốt lõi | Tạo `transactionId` (UUID), build `TransactionResponse` |
| **Không được làm** | Logging, validation, kiểm tra rủi ro, xử lý ngoại lệ |

---

## 3. Luồng Dữ Liệu Chi Tiết

### Trường hợp 1: Giao dịch hợp lệ (amount = 500 USD)
```
Client ──► Controller ──► [AOP: log + pass all checks] ──► Service ──► HTTP 200
{
  "status": "SUCCESS",
  "transactionId": "uuid-xxx",
  "amount": 500.0,
  "message": "Giao dịch được thực hiện thành công."
}
```

### Trường hợp 2: Số tiền âm (amount = -100)
```
Client ──► Controller ──► [AOP: amount < 0 → throw IllegalArgumentException]
                ──► GlobalExceptionHandler ──► HTTP 400
{
  "statusCode": 400,
  "error": "INVALID_TRANSACTION_DATA",
  "message": "Số tiền giao dịch không được là số âm: -100.0",
  "timestamp": "..."
}
```

### Trường hợp 3: Địa chỉ ví ngắn (receiverWallet = "abc")
```
Client ──► Controller ──► [AOP: length < 5 → throw InvalidAddressException]
                ──► GlobalExceptionHandler ──► HTTP 400
{
  "statusCode": 400,
  "error": "INVALID_WALLET_ADDRESS",
  "message": "Địa chỉ ví không hợp lệ: \"abc\" phải có ít nhất 5 ký tự.",
  "timestamp": "..."
}
```

### Trường hợp 4: Giao dịch rủi ro cao (amount = 50,000 USD)
```
Client ──► Controller ──► [AOP: amount > 10000 → throw HighRiskException]
                ──► GlobalExceptionHandler ──► HTTP 400
{
  "statusCode": 400,
  "error": "HIGH_RISK_TRANSACTION",
  "message": "Giao dịch bị chặn: giá trị 50000.0 USD vượt ngưỡng 10,000 USD, yêu cầu duyệt thủ công.",
  "timestamp": "..."
}
```

---

## 4. Cấu Trúc Package

```
com.session07_bai5/
├── Session07Bai5Application.java       ← Entry point
├── controller/
│   └── TransactionController.java      ← Tầng Controller
├── service/
│   └── TransactionService.java         ← Tầng Service (logic cốt lõi)
├── aspect/
│   └── TransactionAspect.java          ← Tầng AOP (kiểm duyệt + logging)
├── exception/
│   ├── HighRiskException.java          ← Custom Exception: giao dịch lớn
│   ├── InvalidAddressException.java    ← Custom Exception: địa chỉ ví
│   └── GlobalExceptionHandler.java     ← Tập trung xử lý lỗi → JSON
└── dto/
    ├── TransactionRequest.java         ← DTO đầu vào
    ├── TransactionResponse.java        ← DTO đầu ra thành công
    └── ErrorResponse.java             ← DTO đầu ra lỗi
```

---

## 5. Dependencies

| Dependency | Mục đích |
|---|---|
| `spring-boot-starter-web` | REST Controller, HTTP request/response |
| `spring-boot-starter-aop` | AspectJ AOP, `@Aspect`, `@Around` |
| `spring-boot-starter-validation` | Jakarta Validation API |
