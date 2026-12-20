package com.clearplay.service;

import com.clearplay.config.AppProperties;
import com.clearplay.model.Models.Dashboard;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.cloudwatch.model.MetricDatum;
import software.amazon.awssdk.services.cloudwatch.model.PutMetricDataRequest;
import software.amazon.awssdk.services.cloudwatch.model.StandardUnit;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.ServerSideEncryption;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Optional S3 archive, SNS alert, CloudWatch metrics and Lambda invoke. Off unless AWS_ENABLED=true. */
@Service
public class AwsIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(AwsIntegrationService.class);
    private static final DateTimeFormatter DATE_PATH = DateTimeFormatter.ofPattern("yyyy/MM/dd").withZone(ZoneOffset.UTC);

    private final AppProperties.Aws cfg;
    private final ObjectMapper mapper;
    private final ObjectProvider<S3Client> s3;
    private final ObjectProvider<SnsClient> sns;
    private final ObjectProvider<CloudWatchClient> cloudWatch;
    private final ObjectProvider<LambdaClient> lambda;

    public AwsIntegrationService(AppProperties props, ObjectMapper mapper,
                                 ObjectProvider<S3Client> s3, ObjectProvider<SnsClient> sns,
                                 ObjectProvider<CloudWatchClient> cloudWatch, ObjectProvider<LambdaClient> lambda) {
        this.cfg = props.aws();
        this.mapper = mapper;
        this.s3 = s3;
        this.sns = sns;
        this.cloudWatch = cloudWatch;
        this.lambda = lambda;
    }

    public boolean isEnabled() {
        return cfg.enabled();
    }

    /** Saves the dashboard as JSON under clearplay-reports/. Returns the s3:// URI. */
    public String archive(Dashboard d) {
        requireEnabled();
        String bucket = require(cfg.s3Bucket(), "AWS_S3_BUCKET");
        S3Client client = requireClient(s3.getIfAvailable(), "S3 client");
        String key = "clearplay-reports/" + DATE_PATH.format(Instant.now()) + "/"
                + d.ground().id() + "-" + Instant.now().getEpochSecond() + ".json";
        try {
            client.putObject(PutObjectRequest.builder()
                            .bucket(bucket).key(key)
                            .contentType("application/json")
                            .serverSideEncryption(ServerSideEncryption.AES256)
                            .build(),
                    RequestBody.fromString(toJson(d), StandardCharsets.UTF_8));
        } catch (SdkException e) {
            throw new OperationFailed("S3 upload failed: " + e.getMessage(), e);
        }
        recordMetric("ReportsArchived");
        return "s3://" + bucket + "/" + key;
    }

    /** Publishes a short text summary to the SNS topic. Returns the message id. */
    public String alert(Dashboard d) {
        requireEnabled();
        String topic = require(cfg.snsTopicArn(), "AWS_SNS_TOPIC_ARN");
        SnsClient client = requireClient(sns.getIfAvailable(), "SNS client");
        String pm = d.station() != null && d.station().pm25() != null
                ? String.format("%.1f ug/m3", d.station().pm25()) : "no reading";
        String message = "ClearPlay India\n"
                + "Ground: " + d.ground().name() + " (" + d.ground().district() + ", " + d.ground().state() + ")\n"
                + "Source: " + d.modeLabel() + "\n"
                + "PM2.5: " + pm + " - " + d.assessment().band() + "\n"
                + "Advice: " + d.assessment().headline() + ". " + d.assessment().advice() + "\n"
                + "Timing: " + d.assessment().timing() + "\n"
                + "Generated: " + d.generatedIst();
        String subject = ascii("ClearPlay: " + d.assessment().band() + " at " + d.ground().name());
        try {
            String id = client.publish(PublishRequest.builder()
                    .topicArn(topic)
                    .subject(subject.length() > 100 ? subject.substring(0, 100) : subject)
                    .message(message)
                    .build()).messageId();
            recordMetric("AlertsPublished");
            return id;
        } catch (SdkException e) {
            throw new OperationFailed("SNS publish failed: " + e.getMessage(), e);
        }
    }

    /** Asynchronously invokes the configured Lambda with a small task payload. */
    public int invokeLambda(Dashboard d) {
        requireEnabled();
        String function = require(cfg.lambdaFunctionName(), "AWS_LAMBDA_FUNCTION_NAME");
        LambdaClient client = requireClient(lambda.getIfAvailable(), "Lambda client");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("task", "clearplay-dashboard");
        payload.put("groundId", d.ground().id());
        payload.put("ground", d.ground().name());
        payload.put("pm25", d.station() == null ? null : d.station().pm25());
        payload.put("band", d.assessment().band());
        payload.put("synthetic", d.synthetic());
        payload.put("generatedAt", d.generatedAt().toString());
        try {
            InvokeResponse response = client.invoke(InvokeRequest.builder()
                    .functionName(function)
                    .invocationType(InvocationType.EVENT)
                    .payload(SdkBytes.fromUtf8String(mapper.writeValueAsString(payload)))
                    .build());
            return response.statusCode();
        } catch (SdkException | JsonProcessingException e) {
            throw new OperationFailed("Lambda invoke failed: " + e.getMessage(), e);
        }
    }

    /** Best-effort counter; never throws and never blocks the caller. */
    public void recordMetric(String name) {
        if (!cfg.enabled()) {
            return;
        }
        CloudWatchClient client = cloudWatch.getIfAvailable();
        if (client == null) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                client.putMetricData(PutMetricDataRequest.builder()
                        .namespace(cfg.cloudwatchNamespace())
                        .metricData(MetricDatum.builder()
                                .metricName(name)
                                .unit(StandardUnit.COUNT)
                                .value(1.0)
                                .timestamp(Instant.now())
                                .build())
                        .build());
            } catch (Exception e) {
                log.debug("CloudWatch metric {} not recorded: {}", name, e.toString());
            }
        });
    }

    private String toJson(Dashboard d) {
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(d);
        } catch (JsonProcessingException e) {
            throw new OperationFailed("Could not serialise the report: " + e.getMessage(), e);
        }
    }

    private void requireEnabled() {
        if (!cfg.enabled()) {
            throw new NotConfigured("AWS integrations are off. Set AWS_ENABLED=true and restart the app.");
        }
    }

    private static String require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new NotConfigured(name + " is not set.");
        }
        return value;
    }

    private static <T> T requireClient(T client, String name) {
        if (client == null) {
            throw new NotConfigured(name + " is not available. Check AWS_ENABLED and AWS_REGION.");
        }
        return client;
    }

    private static String ascii(String s) {
        return s.replaceAll("[^\\x20-\\x7E]", "");
    }

    /** AWS is disabled or a required setting is missing (maps to HTTP 400). */
    public static class NotConfigured extends RuntimeException {
        public NotConfigured(String message) {
            super(message);
        }
    }

    /** AWS rejected or failed the call (maps to HTTP 502). */
    public static class OperationFailed extends RuntimeException {
        public OperationFailed(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
