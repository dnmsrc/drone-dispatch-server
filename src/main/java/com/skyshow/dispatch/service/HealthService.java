package com.skyshow.dispatch.service;

import com.skyshow.dispatch.repository.HealthRepository;
import org.springframework.stereotype.Service;

@Service
public class HealthService {

    private final HealthRepository healthRepository;

    public HealthService(HealthRepository healthRepository) {
        this.healthRepository = healthRepository;
    }

    public boolean databaseIsAlive() {
        return healthRepository.ping();
    }
}