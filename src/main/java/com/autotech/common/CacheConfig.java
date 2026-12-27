package com.autotech.common;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * Turns on {@code @Cacheable}. Size and expiry are set under spring.cache in
 * application.yml.
 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
public class CacheConfig {

}
