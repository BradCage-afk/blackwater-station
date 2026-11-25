package com.blackwater.web;

class BadRequestException extends RuntimeException {
    BadRequestException(String message) {
        super(message);
    }
}
