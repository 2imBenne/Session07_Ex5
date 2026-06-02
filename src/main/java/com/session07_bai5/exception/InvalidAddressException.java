package com.session07_bai5.exception;

public class InvalidAddressException extends RuntimeException {

    private final String address;

    public InvalidAddressException(String address) {
        super("Địa chỉ ví không hợp lệ: \"" + address + "\" phải có ít nhất 5 ký tự.");
        this.address = address;
    }

    public String getAddress() {
        return address;
    }
}
