package ru.practicum.moviehub.api;

public class ApiResult {
    int code;
    String response;

    public ApiResult(int code, String response) {
        this.code = code;
        this.response = response;
    }

    public int getCode() {
        return code;
    }

    public String getResponse() {
        return response;
    }
}
