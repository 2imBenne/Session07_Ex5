package com.session07_bai5.exception;

public class HighRiskException extends RuntimeException {

    private final double amount;

    public HighRiskException(double amount) {
        super("Giao dịch bị chặn: giá trị " + amount + " USD vượt ngưỡng 10,000 USD, yêu cầu duyệt thủ công.");
        this.amount = amount;
    }

    public double getAmount() {
        return amount;
    }
}
