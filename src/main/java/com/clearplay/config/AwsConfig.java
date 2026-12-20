package com.clearplay.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.sns.SnsClient;

/**
 * AWS clients exist only when clearplay.aws.enabled=true. Credentials come from the
 * standard AWS provider chain (IAM role, SSO, ~/.aws, environment). No keys in code.
 */
@Configuration
@ConditionalOnProperty(prefix = "clearplay.aws", name = "enabled", havingValue = "true")
public class AwsConfig {

    private static Region region(AppProperties props) {
        return Region.of(props.aws().region());
    }

    @Bean(destroyMethod = "close")
    public S3Client s3Client(AppProperties props) {
        return S3Client.builder().region(region(props)).build();
    }

    @Bean(destroyMethod = "close")
    public SnsClient snsClient(AppProperties props) {
        return SnsClient.builder().region(region(props)).build();
    }

    @Bean(destroyMethod = "close")
    public CloudWatchClient cloudWatchClient(AppProperties props) {
        return CloudWatchClient.builder().region(region(props)).build();
    }

    @Bean(destroyMethod = "close")
    public LambdaClient lambdaClient(AppProperties props) {
        return LambdaClient.builder().region(region(props)).build();
    }
}
