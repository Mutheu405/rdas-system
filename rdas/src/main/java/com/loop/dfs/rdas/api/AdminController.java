package com.loop.dfs.rdas.api;

import com.loop.dfs.rdas.application.ReferenceDataRefreshService;
import com.loop.dfs.rdas.application.RefreshResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Operational endpoints. The manual refresh is useful for forcing an
 * out-of-band reload (e.g. after a known upstream data correction) without
 * waiting for the next scheduled cycle.
 *
 * <p>In a real deployment this path is intended to sit behind authentication
 * and/or be exposed only on an internal management route (see the Kubernetes
 * NetworkPolicy and ingress notes).
 */
@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin", description = "Operational endpoints")
public class AdminController {

    private final ReferenceDataRefreshService refreshService;

    public AdminController(ReferenceDataRefreshService refreshService) {
        this.refreshService = refreshService;
    }

    @PostMapping("/refresh")
    @Operation(summary = "Trigger an out-of-band reference data refresh")
    public RefreshResult refresh() {
        return refreshService.refresh();
    }
}
