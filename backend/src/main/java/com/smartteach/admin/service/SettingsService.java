package com.smartteach.admin.service;

import com.smartteach.admin.dto.AppSettings;
import com.smartteach.admin.entity.SystemSettings;
import com.smartteach.admin.repository.SystemSettingsRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SettingsService {

    private final SystemSettingsRepository settingsRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AppSettings settings() {
        return toResponse(row());
    }

    @Transactional
    public AppSettings setUserToolsEnabled(boolean value) {
        SystemSettings settings = row();
        settings.setUserToolsEnabled(value);
        settings.setUpdatedAt(clock.instant());
        return toResponse(settings);
    }

    private SystemSettings row() {
        return settingsRepository.findById(SystemSettings.ID)
                .orElseThrow(() -> new IllegalStateException("system_settings row is missing (V3 migration)"));
    }

    private static AppSettings toResponse(SystemSettings settings) {
        return new AppSettings(settings.isUserToolsEnabled());
    }
}
