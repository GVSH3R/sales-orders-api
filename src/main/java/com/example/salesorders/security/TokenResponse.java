package com.example.salesorders.security;

public record TokenResponse(String tokenType, String accessToken, long expiresInSeconds) {}
