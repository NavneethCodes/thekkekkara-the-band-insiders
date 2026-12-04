package com.thekkekkara.insiders.gateway.config;

interface LoginRateLimiter {
    boolean allow(String remoteAddress);
    long windowSeconds();
}
