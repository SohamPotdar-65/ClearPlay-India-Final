package com.clearplay.web;

import com.clearplay.model.Models.Dashboard;
import com.clearplay.service.AwsIntegrationService;
import com.clearplay.service.AwsIntegrationService.NotConfigured;
import com.clearplay.service.AwsIntegrationService.OperationFailed;
import com.clearplay.service.DashboardService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** The dashboard's AWS buttons call these. The query string is the same one the page was loaded with. */
@RestController
@RequestMapping("/api/aws")
public class AwsApiController {

    private final DashboardService dashboards;
    private final AwsIntegrationService aws;

    public AwsApiController(DashboardService dashboards, AwsIntegrationService aws) {
        this.dashboards = dashboards;
        this.aws = aws;
    }

    @PostMapping("/archive")
    public Map<String, Object> archive(@RequestParam(required = false) String ground,
                                       @RequestParam(required = false) String mode,
                                       @RequestParam(required = false) Double lat,
                                       @RequestParam(required = false) Double lon) {
        Dashboard d = dashboards.build(ground, mode, lat, lon);
        String uri = aws.archive(d);
        return Map.of("status", "ok", "message", "Report archived to " + uri);
    }

    @PostMapping("/alert")
    public Map<String, Object> alert(@RequestParam(required = false) String ground,
                                     @RequestParam(required = false) String mode,
                                     @RequestParam(required = false) Double lat,
                                     @RequestParam(required = false) Double lon) {
        Dashboard d = dashboards.build(ground, mode, lat, lon);
        String messageId = aws.alert(d);
        return Map.of("status", "ok", "message", "SNS alert published (message id " + messageId + ").");
    }

    @PostMapping("/lambda")
    public ResponseEntity<Map<String, Object>> lambda(@RequestParam(required = false) String ground,
                                                      @RequestParam(required = false) String mode,
                                                      @RequestParam(required = false) Double lat,
                                                      @RequestParam(required = false) Double lon) {
        Dashboard d = dashboards.build(ground, mode, lat, lon);
        int code = aws.invokeLambda(d);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("status", "accepted",
                "message", "Lambda accepted the asynchronous invocation (HTTP " + code
                        + "). Check the function's CloudWatch logs for results."));
    }

    @ExceptionHandler({NotConfigured.class, IllegalArgumentException.class})
    public ResponseEntity<Map<String, Object>> badRequest(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("status", "error", "message", e.getMessage()));
    }

    @ExceptionHandler(OperationFailed.class)
    public ResponseEntity<Map<String, Object>> badGateway(OperationFailed e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(Map.of("status", "error", "message", e.getMessage()));
    }
}
