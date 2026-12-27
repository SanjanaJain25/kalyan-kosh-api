package com.example.kalyan_kosh_api.controller;

import com.example.kalyan_kosh_api.service.SystemSettingService;
import com.example.kalyan_kosh_api.config.CacheConfig;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicSettingsController {

    private final SystemSettingService settingService;

    public PublicSettingsController(SystemSettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping("/sahyog-payment-settings")
    public Map<String, Object> getSahyogPaymentSettings() {
        return settingService.getSahyogPaymentSettings();
    }

    @GetMapping("/home-display-content")
public Map<String, String> getHomeDisplayContent() {
    return settingService.getHomeDisplayContentSettings();
}

    @GetMapping("/self-donation-settings")
    public Map<String, Object> getSelfDonationSettings() {
        return Map.of(
                "selfDonationVisible", settingService.isSelfDonationVisible(),
                "qrUrl", settingService.getSelfDonationQrUrl()
        );
    }
    @GetMapping("/home-stats")
    @Cacheable(cacheNames = CacheConfig.PUBLIC_HOME_STATS,
            key = "T(com.example.kalyan_kosh_api.portal.PortalContext).get().name()", sync = true)
public Map<String, Object> getHomeStats() {
    return settingService.getHomeStatsSettings();
}
}