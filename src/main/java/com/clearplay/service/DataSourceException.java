package com.clearplay.service;

/** An upstream data source (OpenAQ, Open-Meteo) failed or is not configured. */
public class DataSourceException extends RuntimeException {

    public DataSourceException(String message) {
        super(message);
    }

    public DataSourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
