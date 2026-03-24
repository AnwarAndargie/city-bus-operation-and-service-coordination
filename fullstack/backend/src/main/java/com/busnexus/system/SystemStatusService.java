package com.busnexus.system;

import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class SystemStatusService {

    public Map<String, Object> status() {
        return Map.of(
                "service", "busnexus",
                "phase", "bootstrap",
                "database", "PostgreSQL 16",
                "queue", "RabbitMQ 3.13",
                "notes", "Initial skeleton only"
        );
    }
}
