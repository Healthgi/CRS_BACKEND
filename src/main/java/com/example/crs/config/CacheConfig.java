package com.example.crs.config;

import java.util.concurrent.TimeUnit;

import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.github.benmanes.caffeine.cache.Caffeine;

@Configuration
public class CacheConfig {

    @Bean
    public Caffeine<Object, Object> caffeineConfig() {
        return Caffeine.newBuilder()
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .maximumSize(10_000);
    }

    @Bean
    public CacheManager cacheManager(Caffeine<Object, Object> caffeine) {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager(
                "claimsByOffice",
                "activitiesByOffice",
                "serviceMonthDashboard",
                "paymentDashboard",
                "serviceMonthDashboardByOffice",
                "paymentDashboardByOffice",
                "ipOpDashboard",
                "ipOpDashboardByOffice",
                "ipServiceMonthDashboard",
                "opServiceMonthDashboard",
                "ipPaymentDashboard",
                "opPaymentDashboard",
                "ipServiceMonthDashboardByOffice",
                "opServiceMonthDashboardByOffice",
                "ipPaymentDashboardByOffice",
                "opPaymentDashboardByOffice",
                "writeoffMonthSettlement",
                "writeoffMonthSettlementByOffice",
                "writeoffByCategory",
                "writeoffByCategoryByOffice",
                "unprocessedMonthSettlement",
                "unprocessedMonthSettlementByOffice",
                "financialRiskOverview"
        );
        cacheManager.setCaffeine(caffeine);
        return cacheManager;
    }
}


