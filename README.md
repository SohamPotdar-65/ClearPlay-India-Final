# ClearPlay India (Java / Spring Boot)

A smog-aware cricket practice planner for India. Pick a ground, see the nearest PM2.5 reading and a short weather outlook, and get plain-language guidance for batting, bowling and timing.

Built with Java 21 and Spring Boot 3.4.4.

## What it does

- Pick a state, district and ground from a representative catalog, or enter your own latitude and longitude.
- Live PM2.5 from the nearest OpenAQ v3 stations, with distance (Haversine), last-reported time in IST and a Fresh / Aging / Stale label.
- A Synthetic demo mode that works without any API key. Its readings are generated and clearly labelled as fake.
- Open-Meteo hourly forecast summary for temperature, humidity, dew point and rain probability.
- A PM2.5 planning assessment, batting and bowling outlook, and a suggested two-hour window.
- Embedded OpenStreetMap view and a Google Maps link.
- Optional AWS actions: S3 archive, SNS alert, CloudWatch metrics and Lambda invoke (all off by default).

## Run locally

You need Java 21 and Maven 3.9+.

**Linux / macOS / Codespaces (Bash)**

```bash
cp .env.example .env        # then edit .env and add your OpenAQ key
chmod +x run.sh             # only needed once
./run.sh
```

`run.sh` loads `.env` automatically. You can also export the key yourself:

```bash
export OPENAQ_API_KEY="your_openaq_key"
./run.sh
```

**Windows (PowerShell)**

```powershell
$env:OPENAQ_API_KEY="your_openaq_key"
mvn spring-boot:run
```

Bash does not understand PowerShell's `$env:NAME="value"`, and PowerShell does not understand `export`. Use the commands for your terminal.

Then open **http://localhost:8081/**. The default port is 8081; set `SERVER_PORT` to change it.

Choose **Live OpenAQ** or **Synthetic demo**. With no `OPENAQ_API_KEY`, the page defaults to Synthetic demo and Live mode shows a clear message instead of failing.

Get a free OpenAQ key at https://explore.openaq.org (account settings). Never commit `.env` or real keys. If a key has ever been shared publicly, revoke and rotate it.

## Run the tests

```bash
mvn test
```

## Project layout

```
src/main/java/com/clearplay/
  ClearPlayApplication.java
  config/    AppProperties, AwsConfig
  data/      GroundCatalog
  model/     Models (records)
  service/   OpenAqClient, WeatherService, SyntheticService,
             AssessmentService, DashboardService, AwsIntegrationService
  util/      GeoUtils, TimeUtils
  web/       DashboardController, AwsApiController
src/main/resources/
  application.properties
  templates/index.html
  static/css/app.css, static/js/app.js
```

## Optional AWS integrations

Off by default, so the app runs without AWS credentials.

- **S3**: "Archive dashboard report to S3" saves the dashboard as JSON under `clearplay-reports/`.
- **SNS**: "Send SNS alert" publishes a text summary to your topic.
- **CloudWatch**: records `DashboardLoads`, `ReportsArchived` and `AlertsPublished` counters (best effort).
- **Lambda**: "Invoke Lambda task" asynchronously invokes your function with a small JSON payload. You create the function yourself; this project does not deploy code. Check the function's CloudWatch logs for results.

Setup:

1. Create an S3 bucket and an SNS topic (and confirm a subscription), and optionally a Lambda function.
2. Give the app's AWS identity `s3:PutObject` on the bucket, `sns:Publish` on the topic, `cloudwatch:PutMetricData`, and `lambda:InvokeFunction` on the function.
3. Set the variables and restart:

```bash
export AWS_ENABLED=true
export AWS_REGION=ap-south-1
export AWS_S3_BUCKET=your-clearplay-reports-bucket
export AWS_SNS_TOPIC_ARN=arn:aws:sns:ap-south-1:YOUR_ACCOUNT_ID:clearplay-alerts
export AWS_CLOUDWATCH_NAMESPACE=ClearPlayIndia
export AWS_LAMBDA_FUNCTION_NAME=your-real-lambda-function-name
./run.sh
```

The AWS SDK uses the standard credential chain (an IAM role when deployed on AWS, or your locally configured credentials). Do not put access keys in code or in Git. AWS usage may incur charges.

The buttons call `POST /api/aws/archive`, `/api/aws/alert` and `/api/aws/lambda`. They return a clear error message when AWS is disabled or a setting is missing.

## Troubleshooting

- **Port already in use**: `export SERVER_PORT=8082` and run again, then open that port.
- **`Permission denied` on `./run.sh`**: run `chmod +x run.sh`, or use `bash run.sh`.
- **"OpenAQ rejected the API key"**: check `OPENAQ_API_KEY` has no quotes or spaces around it.
- **"No OpenAQ PM2.5 stations were found"**: the location has no station within 25 km. Try a nearer ground or Synthetic demo.

## Notes and limitations

- The ground catalog is a representative subset, not every ground in India. Coordinates are approximate.
- OpenAQ latest readings can be delayed or missing. Station readings are not exact pitch measurements.
- The forecast is for planning only. PM2.5 bands follow CPCB breakpoints but this is not an AQI calculator or a certified exposure assessment.
- Confirm official CPCB / state pollution board advisories, visibility, and pitch and outfield conditions before any activity.
