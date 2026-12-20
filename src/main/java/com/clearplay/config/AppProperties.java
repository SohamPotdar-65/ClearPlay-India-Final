package com.clearplay.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "clearplay")
public record AppProperties(OpenAq openaq, Weather weather, Aws aws) {

    public record OpenAq(String apiKey, String baseUrl, int radiusMeters, int maxStations) {
    }

    public record Weather(String baseUrl) {
    }

    public record Aws(boolean enabled, String region, String s3Bucket, String snsTopicArn,
                      String cloudwatchNamespace, String lambdaFunctionName) {
    }
}
