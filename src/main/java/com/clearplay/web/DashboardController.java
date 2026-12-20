package com.clearplay.web;

import com.clearplay.data.GroundCatalog;
import com.clearplay.model.Models.Dashboard;
import com.clearplay.service.AwsIntegrationService;
import com.clearplay.service.DashboardService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class DashboardController {

    private final DashboardService dashboards;
    private final GroundCatalog catalog;
    private final AwsIntegrationService aws;

    public DashboardController(DashboardService dashboards, GroundCatalog catalog, AwsIntegrationService aws) {
        this.dashboards = dashboards;
        this.catalog = catalog;
        this.aws = aws;
    }

    @GetMapping("/")
    public String index(@RequestParam(required = false) String ground,
                        @RequestParam(required = false) String mode,
                        @RequestParam(required = false) Double lat,
                        @RequestParam(required = false) Double lon,
                        Model model) {
        model.addAttribute("catalog", catalog.all());
        model.addAttribute("awsEnabled", aws.isEnabled());
        model.addAttribute("latValue", lat);
        model.addAttribute("lonValue", lon);
        try {
            Dashboard d = dashboards.build(ground, mode, lat, lon);
            model.addAttribute("d", d);
            model.addAttribute("selectedGroundId", d.customGround() ? ground : d.ground().id());
            model.addAttribute("mode", d.synthetic() ? "synthetic" : "live");
            aws.recordMetric("DashboardLoads");
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("selectedGroundId", ground);
            model.addAttribute("mode", "synthetic".equalsIgnoreCase(mode) ? "synthetic" : "live");
        }
        return "index";
    }
}
