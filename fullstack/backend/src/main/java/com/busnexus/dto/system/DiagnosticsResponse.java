package com.busnexus.dto.system;

public record DiagnosticsResponse(
        int queueBacklog,
        double apiP95Ms,
        boolean alertTriggered,
        String recommendation
) {
}
